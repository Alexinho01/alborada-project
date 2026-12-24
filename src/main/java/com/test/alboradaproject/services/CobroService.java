package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Cobro;
import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.CobroEdicionRequest;
import com.test.alboradaproject.dto.CobroRequest;
import com.test.alboradaproject.dto.CobroResponse;
import com.test.alboradaproject.dto.CobroResumenResponse;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.CobroRepository;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.repositories.ValorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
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
import java.util.Set;

@Service
public class CobroService {

    private static final Set<String> DIRIGENTES = Set.of("ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
            "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD");

    @Autowired
    private CobroRepository cobroRepo;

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
    private ValorRepository valorRepo;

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
        valorRepo.bloquearValores();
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
        valorRepo.bloquearValores();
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

    // Solo la que se agregó a mano: la de un dirigente la exige su cargo
    @Transactional
    public void anularCredencial(Long deudaId, String motivo, Long operadorId, String rol) {
        Long usuarioId = deudaRepo.usuarioDeLaCredencial(deudaId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La credencial no existe"));
        Usuario usuario = usuarioRepo.findConBloqueoById(usuarioId).orElseThrow();
        if (usuario.getRoles().stream().anyMatch(r -> DIRIGENTES.contains(r.getNombre()))) {
            throw error(HttpStatus.CONFLICT, "La credencial de un dirigente no se anula");
        }
        Deuda deuda = deudaRepo.findById(deudaId).orElseThrow();
        if (!deuda.getEstado().equals("PENDIENTE")) {
            throw error(HttpStatus.CONFLICT, deuda.getEstado().equals("PAGADO")
                    ? "La credencial está pagada: primero anula el pago" : "La credencial ya está anulada");
        }
        if (Deuda.credencialVencida(deuda.getTipo(), deuda.getEstado(), deuda.getVence(), LocalDate.now(reloj))) {
            throw error(HttpStatus.CONFLICT, Deuda.CREDENCIAL_VENCIDA);
        }
        deuda.setEstado("ANULADA");
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "ANULAR_CREDENCIAL",
                "deuda " + deudaId + ", usuario " + usuarioId + ": " + motivo);
    }

    public List<CobroResumenResponse> listar(int pagina) {
        return cobroRepo.listar(PageRequest.of(pagina, 50));
    }

    // Un cobro extraordinario para los beneficiarios activos de una unidad o de todo el grupo
    @Transactional
    public CobroResponse cobrar(CobroRequest datos, Long operadorId, String rol) {
        boolean todo = Boolean.TRUE.equals(datos.todoElGrupo());
        if (todo == (datos.unidadId() != null)) {
            throw error(HttpStatus.BAD_REQUEST, "Indica una unidad o todo el grupo, solo uno de los dos");
        }
        String motivo = limpiar(datos.motivo());
        ValorService.validarMonto(datos.monto());
        exigirPlazoVigente(datos.vence());

        bloquearDestino(datos.unidadId());
        List<Long> ids = beneficiarioRepo.idsActivosDe(todo, datos.unidadId());
        if (ids.isEmpty()) {
            throw error(HttpStatus.CONFLICT, "No hay beneficiarios activos a quienes cobrar");
        }
        if (deudaRepo.hayCobroIgual(ids, datos.vence(), motivo, 0)) {
            throw repetido();
        }

        Cobro cobro = new Cobro();
        cobro.setMotivo(motivo);
        cobro.setMonto(datos.monto());
        cobro.setVence(datos.vence());
        cobro.setUnidad(todo ? null : unidadRepo.getReferenceById(datos.unidadId()));
        cobroRepo.save(cobro);
        for (Long id : ids) {
            Deuda deuda = new Deuda();
            deuda.setTipo(TipoDeuda.BENEFICIOS);
            deuda.setMonto(datos.monto());
            deuda.setEstado("PENDIENTE");
            deuda.setMotivo(motivo);
            deuda.setVence(datos.vence());
            deuda.setBeneficiario(beneficiarioRepo.getReferenceById(id));
            deuda.setCobro(cobro);
            deudaRepo.save(deuda);
        }

        String destino = todo ? "todo el grupo" : "unidad " + datos.unidadId();
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "CREAR_COBRO",
                "cobro " + cobro.getId() + ": " + motivo + ", " + sinDecimales(datos.monto()) + ", " + destino
                        + ", " + ids.size() + " deudas");
        return new CobroResponse(cobro.getId(), ids.size(),
                datos.monto().multiply(BigDecimal.valueOf(ids.size())));
    }

    @Transactional
    public void editar(Long cobroId, CobroEdicionRequest datos, Long operadorId, String rol) {
        String motivo = limpiar(datos.motivo());
        ValorService.validarMonto(datos.monto());

        List<Deuda> deudas = bloquearDeudas(cobroId);
        Cobro cobro = cobroRepo.findById(cobroId).orElseThrow();
        // Un plazo ya vencido se puede conservar al corregir lo demás
        if (!datos.vence().equals(cobro.getVence())) {
            exigirPlazoVigente(datos.vence());
        }
        boolean cambiaMonto = datos.monto().compareTo(cobro.getMonto()) != 0;
        if (cambiaMonto && hayPagadas(deudas)) {
            throw error(HttpStatus.CONFLICT, "Primero anula los pagos de este cobro");
        }
        List<Long> ids = deudas.stream().map(d -> d.getBeneficiario().getId()).toList();
        if (deudaRepo.hayCobroIgual(ids, datos.vence(), motivo, cobroId)) {
            throw repetido();
        }

        String antes = cobro.getMotivo() + ", " + sinDecimales(cobro.getMonto()) + ", " + cobro.getVence();
        cobro.setMotivo(motivo);
        cobro.setMonto(datos.monto());
        cobro.setVence(datos.vence());
        for (Deuda deuda : deudas) {
            deuda.setMotivo(motivo);
            deuda.setVence(datos.vence());
            if (cambiaMonto) {
                deuda.setMonto(datos.monto());
            }
        }
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "EDITAR_COBRO",
                "cobro " + cobroId + ": " + antes + " -> " + motivo + ", " + sinDecimales(datos.monto()) + ", "
                        + datos.vence());
    }

    @Transactional
    public void anular(Long cobroId, String motivo, Long operadorId, String rol) {
        List<Deuda> deudas = bloquearDeudas(cobroId);
        if (hayPagadas(deudas)) {
            throw error(HttpStatus.CONFLICT, "Primero anula los pagos de este cobro");
        }
        deudas.forEach(d -> d.setEstado("ANULADA"));
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "ANULAR_COBRO",
                "cobro " + cobroId + ": " + motivo);
    }

    // Unidades y después beneficiarios: con ellos bloqueados nadie paga estas deudas mientras se cambian
    private List<Deuda> bloquearDeudas(Long cobroId) {
        bloquearDestino(cobroRepo.unidadDe(cobroId).orElse(null));
        List<Long> ids = deudaRepo.beneficiariosDelCobro(cobroId);
        if (ids.isEmpty()) {
            throw error(HttpStatus.NOT_FOUND, "El cobro no existe");
        }
        beneficiarioRepo.findConBloqueoByIdInOrderById(ids);
        List<Deuda> deudas = deudaRepo.findByCobroId(cobroId);
        if (deudas.stream().allMatch(d -> d.getEstado().equals("ANULADA"))) {
            throw error(HttpStatus.CONFLICT, "El cobro está anulado");
        }
        return deudas.stream().filter(d -> !d.getEstado().equals("ANULADA")).toList();
    }

    // Antes de revisar repetidos, para que dos envíos simultáneos no cobren dos veces
    private void bloquearDestino(Long unidadId) {
        if (unidadId == null) {
            unidadRepo.findConBloqueoByOrderById();
        } else {
            unidadRepo.findConBloqueoById(unidadId)
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La unidad no existe"));
        }
    }

    private boolean hayPagadas(List<Deuda> deudas) {
        return deudas.stream().anyMatch(d -> d.getEstado().equals("PAGADO"));
    }

    private String limpiar(String texto) {
        String motivo = texto.strip().replaceAll("\\s+", " ");
        if (motivo.isEmpty() || motivo.length() > 200) {
            throw error(HttpStatus.BAD_REQUEST, "El motivo es obligatorio, de hasta 200 caracteres");
        }
        return motivo;
    }

    private void exigirPlazoVigente(LocalDate vence) {
        if (vence.isBefore(LocalDate.now(reloj))) {
            throw error(HttpStatus.BAD_REQUEST, "El plazo no puede ser una fecha pasada");
        }
    }

    private String sinDecimales(BigDecimal monto) {
        return monto.stripTrailingZeros().toPlainString();
    }

    private ResponseStatusException repetido() {
        return error(HttpStatus.CONFLICT, "Ese cobro ya existe, con el mismo motivo y plazo");
    }

    // La temporada va de abril a enero y se nombra por su abril; en febrero y marzo no hay
    static YearMonth temporada(LocalDate hoy) {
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

    // Si estaba anulada, la misma deuda vuelve a quedar pendiente con el valor vigente
    private int crearCredencialDeUsuario(Long usuarioId, YearMonth temporada) {
        BigDecimal monto = valorService.vigente(TipoDeuda.REGISTRO, temporada);
        int creadas = deudaRepo.crearDeUsuario(usuarioId, TipoDeuda.REGISTRO.name(), monto,
                temporada.toString(), plazo(temporada));
        return creadas > 0 ? creadas : deudaRepo.reactivarCredencial(usuarioId, temporada.toString(), monto);
    }

    private LocalDate plazo(YearMonth temporada) {
        return LocalDate.of(temporada.getYear() + 1, Month.JANUARY, 31);
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
