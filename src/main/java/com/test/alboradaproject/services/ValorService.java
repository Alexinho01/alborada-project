package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Valor;
import com.test.alboradaproject.dto.ValorRequest;
import com.test.alboradaproject.dto.ValorResponse;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.repositories.ValorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.List;

@Service
public class ValorService {

    // Lo que cabe en la columna, sin decimales
    private static final BigDecimal MAXIMO = new BigDecimal("99999999");

    @Autowired
    private Clock reloj;

    @Autowired
    private ValorRepository valorRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private RegistroService registroService;

    public List<ValorResponse> listar() {
        return valorRepo.findAllByOrderByDesdeDescTipoAsc().stream().map(ValorResponse::de).toList();
    }

    public BigDecimal vigente(TipoDeuda tipo, YearMonth mes) {
        // La credencial se pide por su abril y vale lo último que rige antes del abril siguiente
        LocalDate hasta = tipo == TipoDeuda.REGISTRO ? mes.plusYears(1).atDay(1).minusDays(1) : mes.atDay(1);
        return valorRepo.findByTipoAndDesdeLessThanEqualOrderByDesdeDesc(tipo, hasta, Limit.of(1)).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("No hay valor de " + tipo + " para " + mes))
                .getMonto();
    }

    // Cambia la credencial de la temporada actual, desde hoy: lo que ya se pagó no se toca
    @Transactional
    public ValorResponse cambiarCredencial(BigDecimal monto, String motivo, Long operadorId, String rol) {
        valorRepo.bloquearValores();
        validarMonto(monto);
        LocalDate hoy = LocalDate.now(reloj);
        YearMonth temporada = CobroService.temporada(hoy);
        if (temporada == null) {
            throw error(HttpStatus.CONFLICT, "En febrero y marzo no se cobra la credencial");
        }
        BigDecimal anterior = vigente(TipoDeuda.REGISTRO, temporada);
        if (monto.compareTo(anterior) == 0) {
            throw error(HttpStatus.CONFLICT, "La credencial ya tiene ese valor");
        }

        Valor valor = valorRepo.findByTipoAndDesde(TipoDeuda.REGISTRO, hoy).orElseGet(Valor::new);
        valor.setTipo(TipoDeuda.REGISTRO);
        valor.setDesde(hoy);
        valor.setMonto(monto);
        valorRepo.save(valor);

        int cambiadas = deudaRepo.cambiarCredencialesPendientes(temporada.toString(), monto);
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "CAMBIAR_VALOR",
                "credencial " + temporada.getYear() + ": " + sinDecimales(anterior) + " a " + sinDecimales(monto)
                        + ", " + cambiadas + " credenciales cambiadas: " + motivo);
        return ValorResponse.de(valor);
    }

    @Transactional
    public ValorResponse guardar(ValorRequest datos, Long operadorId, String rol) {
        valorRepo.bloquearValores();
        if (datos.tipo() == TipoDeuda.BENEFICIOS) {
            throw error(HttpStatus.BAD_REQUEST, "Solo la cuota y la credencial tienen valor");
        }
        BigDecimal monto = datos.monto();
        validarMonto(monto);
        YearMonth mes = leerMes(datos.mes());
        if (!mes.isAfter(YearMonth.now(reloj))) {
            throw error(HttpStatus.BAD_REQUEST, "El mes debe ser posterior al actual, que ya se cobró");
        }

        // Cada temporada toma el valor de su abril: otro mes no se usaría hasta el año siguiente
        if (datos.tipo() == TipoDeuda.REGISTRO && mes.getMonth() != Month.APRIL) {
            throw error(HttpStatus.BAD_REQUEST, "La credencial cambia de valor en abril");
        }

        BigDecimal anterior = vigente(datos.tipo(), mes);
        Valor valor = valorRepo.findByTipoAndDesde(datos.tipo(), mes.atDay(1)).orElseGet(Valor::new);
        valor.setTipo(datos.tipo());
        valor.setDesde(mes.atDay(1));
        valor.setMonto(monto);
        try {
            valorRepo.saveAndFlush(valor);
        } catch (DataIntegrityViolationException e) {
            throw error(HttpStatus.CONFLICT, "Alguien guardó ese valor al mismo tiempo, vuelve a intentar");
        }

        String detalle = datos.tipo() + " desde " + mes + ": " + sinDecimales(anterior) + " a " + sinDecimales(monto);
        if (datos.tipo() == TipoDeuda.CUOTA_MENSUAL) {
            // Las ya creadas de meses que aún no comienzan toman el valor nuevo, hasta donde rige
            String hasta = valorRepo.findFirstByTipoAndDesdeGreaterThanOrderByDesde(datos.tipo(), mes.atDay(1))
                    .map(siguiente -> YearMonth.from(siguiente.getDesde()).toString())
                    .orElse("9999-99");
            detalle += ", " + deudaRepo.cambiarCuotasPendientes(mes.toString(), hasta, monto)
                    + " cuotas pendientes cambiadas";
        }
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "CAMBIAR_VALOR", detalle);
        return ValorResponse.de(valor);
    }

    static void validarMonto(BigDecimal monto) {
        if (monto.signum() <= 0 || monto.stripTrailingZeros().scale() > 0 || monto.compareTo(MAXIMO) > 0) {
            throw error(HttpStatus.BAD_REQUEST, "El monto debe ser un número entero mayor que 0");
        }
    }

    static YearMonth leerMes(String mes) {
        try {
            if (mes.matches("[0-9]{4}-[0-9]{2}")) {
                return YearMonth.parse(mes);
            }
        } catch (DateTimeException e) {
            // Un mes 13 responde igual que cualquier otro texto mal escrito
        }
        throw error(HttpStatus.BAD_REQUEST, "El mes se escribe aaaa-MM, por ejemplo 2027-04");
    }

    private String sinDecimales(BigDecimal monto) {
        return monto.stripTrailingZeros().toPlainString();
    }

    private static ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
