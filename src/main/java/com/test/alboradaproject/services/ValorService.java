package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Usuario;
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
        return valorRepo.rigen(tipo, hasta, Limit.of(1)).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("No hay valor de " + tipo + " para " + mes))
                .getMonto();
    }

    // Corrige la credencial de la temporada actual; no rige hasta que la confirmen dos personas
    @Transactional
    public ValorResponse proponerCredencial(BigDecimal monto, Long operadorId, String rol) {
        validarMonto(monto);
        LocalDate hoy = LocalDate.now(reloj);
        YearMonth temporada = CobroService.temporada(hoy);
        if (temporada == null) {
            throw error(HttpStatus.CONFLICT, "En febrero y marzo no se cobra la credencial");
        }
        Valor valor = valorRepo.propuestaPendiente().orElseGet(Valor::new);
        BigDecimal anterior = vigente(TipoDeuda.REGISTRO, temporada);
        if (monto.compareTo(anterior) == 0) {
            throw error(HttpStatus.CONFLICT, "La credencial ya tiene ese valor");
        }
        String mismoDia = "Ya hay un valor de la credencial con la fecha de hoy, propón mañana";
        if (valorRepo.findByTipoAndDesde(TipoDeuda.REGISTRO, hoy)
                .filter(otro -> !otro.getId().equals(valor.getId())).isPresent()) {
            throw error(HttpStatus.CONFLICT, mismoDia);
        }

        valor.setTipo(TipoDeuda.REGISTRO);
        valor.setDesde(hoy);
        valor.setMonto(monto);
        valor.setPropuestoPor(usuarioRepo.getReferenceById(operadorId));
        valor.setConfirmadoTesorero(null);
        valor.setConfirmadoResponsable(null);
        try {
            valorRepo.saveAndFlush(valor);
        } catch (DataIntegrityViolationException e) {
            throw error(HttpStatus.CONFLICT, mismoDia);
        }
        registroService.registrar(valor.getPropuestoPor(), rol, "PROPONER_CREDENCIAL",
                detalleCredencial(temporada, anterior, monto));
        return ValorResponse.de(valor);
    }

    // El monto se repite para no confirmar una propuesta que cambió mientras tanto
    @Transactional
    public ValorResponse confirmarCredencial(Long valorId, BigDecimal monto, Long operadorId, String rol) {
        valorRepo.bloquearValores();
        Valor valor = valorRepo.findConBloqueoById(valorId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El valor no existe"));
        if (!valor.pendiente()) {
            throw error(HttpStatus.CONFLICT, "Ese valor ya rige");
        }
        YearMonth temporada = CobroService.temporada(valor.getDesde());
        if (!temporada.equals(CobroService.temporada(LocalDate.now(reloj)))) {
            throw error(HttpStatus.CONFLICT, "La temporada de esa propuesta ya terminó");
        }
        if (monto.compareTo(valor.getMonto()) != 0) {
            throw error(HttpStatus.CONFLICT, "La propuesta tiene otro monto, revísala de nuevo");
        }
        boolean tesorero = rol.equals("ROLE_TESORERO");
        Usuario mismoRol = tesorero ? valor.getConfirmadoTesorero() : valor.getConfirmadoResponsable();
        Usuario otroRol = tesorero ? valor.getConfirmadoResponsable() : valor.getConfirmadoTesorero();
        if (valor.getPropuestoPor().getId().equals(operadorId)) {
            throw error(HttpStatus.CONFLICT, "Quien propone no puede confirmar");
        }
        if (mismoRol != null) {
            throw error(HttpStatus.CONFLICT, "Ya está confirmada por ese rol");
        }
        if (otroRol != null && otroRol.getId().equals(operadorId)) {
            throw error(HttpStatus.CONFLICT, "Una persona no puede dar las dos confirmaciones");
        }

        BigDecimal anterior = vigente(TipoDeuda.REGISTRO, temporada);
        Usuario operador = usuarioRepo.getReferenceById(operadorId);
        if (tesorero) {
            valor.setConfirmadoTesorero(operador);
        } else {
            valor.setConfirmadoResponsable(operador);
        }
        String detalle = detalleCredencial(temporada, anterior, valor.getMonto());
        if (!valor.pendiente()) {
            detalle += ", " + deudaRepo.cambiarCredencialesPendientes(temporada.toString(), valor.getMonto())
                    + " credenciales cambiadas";
        }
        registroService.registrar(operador, rol, "CONFIRMAR_CREDENCIAL", detalle);
        return ValorResponse.de(valor);
    }

    private String detalleCredencial(YearMonth temporada, BigDecimal anterior, BigDecimal nuevo) {
        return "credencial " + temporada.getYear() + ": " + sinDecimales(anterior) + " a " + sinDecimales(nuevo);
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
