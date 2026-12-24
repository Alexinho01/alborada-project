package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.CobroRequest;
import com.test.alboradaproject.dto.CobroResponse;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.List;

@Service
public class CobroService {

    @Autowired
    private Clock reloj;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private ValorService valorService;

    @Autowired
    private RegistroService registroService;

    // Hasta el día 15 se cobra el mes en curso; desde el 16, el siguiente
    @Transactional
    public void cobrarInscripcion(Long beneficiarioId) {
        LocalDate hoy = LocalDate.now(reloj);
        YearMonth mes = YearMonth.from(hoy);
        crearCuota(beneficiarioId, hoy.getDayOfMonth() > 15 ? mes.plusMonths(1) : mes);
        YearMonth temporada = temporada(hoy);
        if (temporada != null) {
            crearCredencial(beneficiarioId, temporada);
        }
    }

    // Se puede repetir: solo crea lo que falta
    @Transactional
    public void crearPendientes() {
        LocalDate hoy = LocalDate.now(reloj);
        YearMonth actual = YearMonth.from(hoy);
        YearMonth temporada = temporada(hoy);
        int cuotas = 0;
        int credenciales = 0;

        for (Long id : beneficiarioRepo.idsActivos()) {
            String ultima = deudaRepo.ultimaCuota(id);
            YearMonth mes = ultima == null ? actual : YearMonth.parse(ultima).plusMonths(1);
            for (; !mes.isAfter(actual); mes = mes.plusMonths(1)) {
                cuotas += crearCuota(id, mes);
            }
            if (temporada != null) {
                credenciales += crearCredencial(id, temporada);
            }
        }
        if (temporada != null) {
            for (Long id : usuarioRepo.idsDirigentesActivos()) {
                credenciales += crearCredencialDeUsuario(id, temporada);
            }
        }

        if (cuotas + credenciales > 0) {
            registroService.registrar(null, null, "CREAR_COBROS",
                    cuotas + " cuotas, " + credenciales + " credenciales");
        }
    }

    // Para adelantar: crea las cuotas que falten hasta ese mes y devuelve el primero que faltaba
    @Transactional
    public YearMonth crearCuotasHasta(Long beneficiarioId, YearMonth hasta) {
        String ultima = deudaRepo.ultimaCuota(beneficiarioId);
        YearMonth primera = ultima == null ? YearMonth.now(reloj) : YearMonth.parse(ultima).plusMonths(1);
        for (YearMonth mes = primera; !mes.isAfter(hasta); mes = mes.plusMonths(1)) {
            crearCuota(beneficiarioId, mes);
        }
        return primera;
    }

    @Transactional
    public void agregarCredencial(Long usuarioId, Long operadorId, String rol) {
        Usuario usuario = usuarioRepo.findById(usuarioId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El usuario no existe"));
        if (!usuario.isActivo()) {
            throw error(HttpStatus.CONFLICT, "La cuenta está inactiva");
        }
        YearMonth temporada = temporada(LocalDate.now(reloj));
        if (temporada == null) {
            throw error(HttpStatus.CONFLICT, "En febrero y marzo no se cobra la credencial");
        }
        if (crearCredencialDeUsuario(usuarioId, temporada) == 0) {
            throw error(HttpStatus.CONFLICT, "Ya tiene la credencial de esta temporada");
        }
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "AGREGAR_CREDENCIAL",
                "usuario " + usuarioId + ", temporada " + temporada.getYear());
    }

    // Un cobro extraordinario para los beneficiarios activos de una unidad o de todo el grupo
    @Transactional
    public CobroResponse cobrar(CobroRequest datos, Long operadorId, String rol) {
        boolean todo = Boolean.TRUE.equals(datos.todoElGrupo());
        if (todo == (datos.unidadId() != null)) {
            throw error(HttpStatus.BAD_REQUEST, "Indica una unidad o todo el grupo, solo uno de los dos");
        }
        String motivo = datos.motivo().strip().replaceAll("\\s+", " ");
        if (motivo.isEmpty() || motivo.length() > 200) {
            throw error(HttpStatus.BAD_REQUEST, "El motivo es obligatorio, de hasta 200 caracteres");
        }
        ValorService.validarMonto(datos.monto());
        if (datos.vence().isBefore(LocalDate.now(reloj))) {
            throw error(HttpStatus.BAD_REQUEST, "El plazo no puede ser una fecha pasada");
        }

        // Antes de revisar repetidos, para que dos envíos simultáneos no cobren dos veces
        if (todo) {
            unidadRepo.findConBloqueoByOrderById();
        } else {
            unidadRepo.findConBloqueoById(datos.unidadId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La unidad no existe"));
        }
        List<Long> ids = beneficiarioRepo.idsActivosDe(todo, datos.unidadId());
        if (ids.isEmpty()) {
            throw error(HttpStatus.CONFLICT, "No hay beneficiarios activos a quienes cobrar");
        }
        if (deudaRepo.existsByBeneficiarioIdInAndTipoAndVenceAndMotivoIgnoreCase(
                ids, TipoDeuda.BENEFICIOS, datos.vence(), motivo)) {
            throw error(HttpStatus.CONFLICT, "Ese cobro ya existe, con el mismo motivo y plazo");
        }

        for (Long id : ids) {
            Deuda deuda = new Deuda();
            deuda.setTipo(TipoDeuda.BENEFICIOS);
            deuda.setMonto(datos.monto());
            deuda.setEstado("PENDIENTE");
            deuda.setMotivo(motivo);
            deuda.setVence(datos.vence());
            deuda.setBeneficiario(beneficiarioRepo.getReferenceById(id));
            deudaRepo.save(deuda);
        }

        String destino = todo ? "todo el grupo" : "unidad " + datos.unidadId();
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "CREAR_COBRO",
                motivo + ", " + datos.monto().stripTrailingZeros().toPlainString() + ", " + destino
                        + ", " + ids.size() + " deudas");
        return new CobroResponse(ids.size(), datos.monto().multiply(BigDecimal.valueOf(ids.size())));
    }

    // La temporada va de abril a enero y se nombra por su abril; en febrero y marzo no hay
    private YearMonth temporada(LocalDate hoy) {
        if (hoy.getMonth() == Month.FEBRUARY || hoy.getMonth() == Month.MARCH) {
            return null;
        }
        int anio = hoy.getMonth() == Month.JANUARY ? hoy.getYear() - 1 : hoy.getYear();
        return YearMonth.of(anio, Month.APRIL);
    }

    private int crearCuota(Long beneficiarioId, YearMonth mes) {
        return deudaRepo.crearDeBeneficiario(beneficiarioId, TipoDeuda.CUOTA_MENSUAL.name(),
                valorService.vigente(TipoDeuda.CUOTA_MENSUAL, mes), mes.toString(), mes.atDay(15));
    }

    private int crearCredencial(Long beneficiarioId, YearMonth temporada) {
        return deudaRepo.crearDeBeneficiario(beneficiarioId, TipoDeuda.REGISTRO.name(),
                valorService.vigente(TipoDeuda.REGISTRO, temporada), temporada.toString(), plazo(temporada));
    }

    private int crearCredencialDeUsuario(Long usuarioId, YearMonth temporada) {
        return deudaRepo.crearDeUsuario(usuarioId, TipoDeuda.REGISTRO.name(),
                valorService.vigente(TipoDeuda.REGISTRO, temporada), temporada.toString(), plazo(temporada));
    }

    private LocalDate plazo(YearMonth temporada) {
        return LocalDate.of(temporada.getYear() + 1, Month.JANUARY, 31);
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
