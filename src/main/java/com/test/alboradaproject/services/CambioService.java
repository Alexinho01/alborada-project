package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.*;
import com.test.alboradaproject.domain.entities.Cambio.Estado;
import com.test.alboradaproject.domain.entities.Cambio.Tipo;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.dto.CambiosResponse.Estancia;
import com.test.alboradaproject.dto.CambiosResponse.Situacion;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

// Receso, retiro, vuelta y cambio de unidad. Se bloquea en orden: valores, unidades y la persona
@Service
@Transactional(readOnly = true)
public class CambioService {

    private static final String PENDIENTE = "PENDIENTE";

    public static final Estancia PARTICIPA = new Estancia(Situacion.PARTICIPA, null);

    private static final Map<String, String> SIGUIENTE = Map.of(
            "Golondrinas", "Guías", "Lobatos", "Scouts", "Guías", "Pioneros", "Scouts", "Pioneros",
            "Pioneros", "Caminantes");

    @Autowired
    private Clock reloj;

    @Autowired
    private CambioRepository cambioRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

    @Autowired
    private ValorRepository valorRepo;

    @Autowired
    private AlcanceUnidad alcance;

    @Autowired
    private CobroService cobroService;

    @Autowired
    private SaldoService saldoService;

    @Autowired
    private RegistroService registroService;

    // Lo que espera respuesta, según quien pregunta
    public List<CambioPendiente> pendientes(Long operadorId, String rol) {
        Long propia = propia(operadorId, rol);
        boolean conMontos = tesoreria(rol);
        return cambioRepo.findByEstadoOrderById(Estado.PENDIENTE).stream()
                .filter(c -> switch (rol) {
                    case "ROLE_ADMIN" -> true;
                    case "ROLE_TESORERO" -> c.getTipo() != Tipo.UNIDAD;
                    case "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO" -> c.getTipo() == Tipo.UNIDAD;
                    default -> propia != null && (propia.equals(c.getBeneficiario().getUnidad().getId())
                            || c.getUnidadNueva() != null && propia.equals(c.getUnidadNueva().getId()));
                })
                .map(c -> {
                    Beneficiario b = c.getBeneficiario();
                    // A la unidad que lo recibe no se le da nada más que quién es y de dónde viene
                    boolean recibe = propia != null && !propia.equals(b.getUnidad().getId());
                    boolean pierde = conMontos && (c.getTipo() == Tipo.RECESO || c.getTipo() == Tipo.RETIRO);
                    List<Deuda> cuotas = pierde ? cuotasPendientes(b.getId()) : List.of();
                    return new CambioPendiente(c.getId(), c.getTipo(), c.getDesde(), b.getNombre(),
                            b.getFechaNacimiento() == null ? null
                                    : Period.between(b.getFechaNacimiento(), hoy()).getYears(),
                            b.getUnidad().getNombre(), nombre(c.getUnidadNueva()),
                            recibe ? null : c.getUsuario().getNombre(),
                            pierde ? cuotas.size() : null, pierde ? sumar(cuotas) : null,
                            pierde ? movimientoRepo.saldo(b.getId()) : null,
                            puedeResponder(c, rol, propia), puedeCancelar(c, rol, propia));
                })
                .toList();
    }

    public CambiosResponse ver(Long beneficiarioId, Long operadorId, String rol) {
        Long propia = propia(operadorId, rol);
        Long unidadId = beneficiarioRepo.unidadDe(beneficiarioId).orElse(null);
        if (alcance.deUnidad(rol) && (propia == null || !propia.equals(unidadId))) {
            throw sinPermiso();
        }
        Beneficiario b = beneficiarioRepo.findById(beneficiarioId).orElseThrow(this::noExisteLaPersona);

        List<Cambio> todos = cambioRepo.findByBeneficiarioIdOrderById(beneficiarioId);
        Cambio ultimo = vigentes(List.of(beneficiarioId)).get(beneficiarioId);
        Estancia estancia = b.isActivo() ? PARTICIPA : estancia(ultimo);
        CambiosResponse.Pedido pedido = todos.stream().filter(this::enCurso).findFirst()
                .map(c -> pedido(c, rol, propia)).orElse(null);
        CambiosResponse.Rechazo rechazo = todos.isEmpty() || todos.getLast().getEstado() != Estado.RECHAZADO
                ? null : new CambiosResponse.Rechazo(todos.getLast().getTipo(), todos.getLast().getRespuesta());
        List<CambiosResponse.Hecho> historial = todos.reversed().stream()
                .filter(c -> c.getEstado() == Estado.ACEPTADO && !c.getDesde().isAfter(hoy()))
                .map(c -> new CambiosResponse.Hecho(c.getTipo(), c.getDesde(), c.getUnidad().getNombre(),
                        nombre(c.getUnidadNueva())))
                .toList();
        return new CambiosResponse(estancia.situacion(), estancia.desde(),
                SIGUIENTE.get(b.getUnidad().getNombre()), pedido, rechazo, efectos(beneficiarioId), historial);
    }

    // En qué está cada inactivo y desde cuándo, con una sola consulta para todos
    public Map<Long, Estancia> estancias(List<Long> inactivos) {
        Map<Long, Cambio> ultimos = vigentes(inactivos);
        return inactivos.stream().collect(Collectors.toMap(Function.identity(), id -> estancia(ultimos.get(id))));
    }

    // El último receso, retiro o vuelta que rige para cada uno
    private Map<Long, Cambio> vigentes(List<Long> beneficiarioIds) {
        return cambioRepo.vigentes(beneficiarioIds, hoy()).stream()
                .collect(Collectors.toMap(c -> c.getBeneficiario().getId(), Function.identity()));
    }

    // Lo que dice el último cambio de alguien que no está participando
    private Estancia estancia(Cambio ultimo) {
        if (ultimo == null || ultimo.getTipo() == Tipo.VUELTA) {
            return new Estancia(Situacion.INACTIVO, null);
        }
        return new Estancia(ultimo.getTipo() == Tipo.RECESO ? Situacion.RECESO : Situacion.RETIRO, ultimo.getDesde());
    }

    // Tesorero y administrador lo marcan directo; lo de los demás queda esperando respuesta
    @Transactional
    public CambiosResponse.Pedido pedir(Long beneficiarioId, CambioRequest datos, Long operadorId, String rol) {
        Long propia = propia(operadorId, rol);
        Tipo tipo = datos.tipo();
        // Antes de bloquear: un ajeno y uno que no existe reciben lo mismo
        if (!puedePedir(tipo, rol, propia, beneficiarioRepo.unidadDe(beneficiarioId).orElse(null))) {
            throw sinPermiso();
        }
        Beneficiario b = bloquear(beneficiarioId);
        if (!puedePedir(tipo, rol, propia, b.getUnidad().getId())) {
            throw sinPermiso();
        }
        if (cambioRepo.findByBeneficiarioIdOrderById(beneficiarioId).stream().anyMatch(this::enCurso)) {
            throw conflicto("Ya tiene un pedido en curso");
        }
        LocalDate desde = tipo == Tipo.UNIDAD ? hoy() : datos.desde();
        validar(b, tipo, desde);

        Cambio cambio = new Cambio();
        cambio.setBeneficiario(b);
        cambio.setTipo(tipo);
        cambio.setDesde(desde);
        cambio.setUnidad(b.getUnidad());
        if (tipo == Tipo.UNIDAD) {
            cambio.setUnidadNueva(unidadRepo.findByNombre(SIGUIENTE.get(b.getUnidad().getNombre())).orElseThrow());
        }
        cambio.setUsuario(usuarioRepo.findById(operadorId).orElseThrow());
        boolean directo = tipo != Tipo.UNIDAD && tesoreria(rol);
        cambio.setEstado(directo ? Estado.ACEPTADO : Estado.PENDIENTE);
        cambioRepo.save(cambio);
        registrar(cambio.getUsuario(), rol, directo ? "ACEPTAR_CAMBIO" : "PEDIR_CAMBIO", cambio);
        if (directo && !desde.isAfter(hoy())) {
            aplicar(cambio, b, cambio.getUsuario());
        }
        return pedido(cambio, rol, propia);
    }

    @Transactional
    public void responder(Long id, RespuestaCambioRequest datos, Long operadorId, String rol) {
        Long propia = propia(operadorId, rol);
        Beneficiario b = bloquear(beneficiarioDe(id, rol));
        Cambio cambio = cambioRepo.findById(id).orElseThrow();
        if (!puedeResponder(cambio, rol, propia)) {
            throw sinPermiso();
        }
        if (cambio.getEstado() != Estado.PENDIENTE) {
            throw conflicto("Ese pedido ya no espera respuesta");
        }
        Usuario quien = usuarioRepo.getReferenceById(operadorId);
        if (!datos.aceptar()) {
            cambio.setRespuesta(Montos.texto(datos.respuesta(), 500, "por qué se rechaza"));
            cambio.setEstado(Estado.RECHAZADO);
            registrar(quien, rol, "RECHAZAR_CAMBIO", cambio);
            return;
        }
        validar(b, cambio.getTipo(), cambio.getTipo() == Tipo.UNIDAD ? hoy() : cambio.getDesde());
        cambio.setEstado(Estado.ACEPTADO);
        if (cambio.getTipo() == Tipo.UNIDAD) {
            cambio.setDesde(hoy());
            b.setUnidad(cambio.getUnidadNueva());
            b.setPatrulla(null);
            b.setEtapa(null);
        }
        registrar(quien, rol, "ACEPTAR_CAMBIO", cambio);
        if (cambio.getTipo() != Tipo.UNIDAD && !cambio.getDesde().isAfter(hoy())) {
            aplicar(cambio, b, quien);
        }
    }

    @Transactional
    public void cancelar(Long id, Long operadorId, String rol) {
        Long propia = propia(operadorId, rol);
        bloquear(beneficiarioDe(id, rol));
        Cambio cambio = cambioRepo.findById(id).orElseThrow();
        // El permiso es el mismo aunque ya no se pueda cancelar
        boolean suyo = cambio.getEstado() == Estado.ACEPTADO ? tesoreria(rol)
                : puedePedir(cambio.getTipo(), rol, propia, cambio.getBeneficiario().getUnidad().getId());
        if (!suyo) {
            throw sinPermiso();
        }
        if (!enCurso(cambio)) {
            throw conflicto("Ese pedido ya no se puede cancelar");
        }
        cambio.setEstado(Estado.CANCELADO);
        registrar(usuarioRepo.getReferenceById(operadorId), rol, "CANCELAR_CAMBIO", cambio);
    }

    // La tarea diaria. Se puede repetir: cada uno actúa solo si la persona todavía no está como dice
    @Transactional
    public void aplicarFechados() {
        valorRepo.bloquearValores();
        unidadRepo.findConBloqueoByOrderById();
        for (Cambio cambio : cambioRepo.porAplicar(hoy())) {
            Beneficiario b = beneficiarioRepo.findConBloqueoById(cambio.getBeneficiario().getId()).orElseThrow();
            if (aplicar(cambio, b, cambio.getUsuario())) {
                registrar(null, null, "APLICAR_CAMBIO", cambio);
            }
        }
    }

    // Devuelve si cambió algo
    private boolean aplicar(Cambio cambio, Beneficiario b, Usuario quien) {
        if (cambio.getTipo() == Tipo.VUELTA) {
            if (b.isActivo()) {
                return false;
            }
            b.setActivo(true);
            // (*) Hasta el día 15 se cobra ese mes; desde el 16, el siguiente
            YearMonth mes = YearMonth.from(cambio.getDesde());
            cobroService.cobrarVuelta(b.getId(), cambio.getDesde().getDayOfMonth() > 15 ? mes.plusMonths(1) : mes);
            return true;
        }
        boolean activo = b.isActivo();
        if (activo) {
            b.setActivo(false);
            // (*) Se perdonan todas las cuotas sin pagar
            cuotasPendientes(b.getId()).forEach(d -> d.setEstado("PERDONADA"));
        }
        BigDecimal saldo = movimientoRepo.saldo(b.getId());
        if (cambio.getTipo() == Tipo.RETIRO && saldo.signum() > 0) {
            saldoService.agregar(b.getId(), saldo.negate(), SaldoService.RETIRO, null, null, quien);
            return true;
        }
        return activo;
    }

    private void validar(Beneficiario b, Tipo tipo, LocalDate desde) {
        if (tipo != Tipo.UNIDAD) {
            if (desde == null || desde.isBefore(hoy().minusYears(1)) || desde.isAfter(hoy().plusYears(1))) {
                throw Montos.malo("Elige una fecha, hasta un año atrás o adelante");
            }
            boolean antes = cambioRepo.findByBeneficiarioIdOrderById(b.getId()).stream()
                    .anyMatch(c -> c.getEstado() == Estado.ACEPTADO && !c.getDesde().isAfter(hoy())
                            && desde.isBefore(c.getDesde()));
            if (antes) {
                throw Montos.malo("La fecha no puede ser anterior a su último cambio");
            }
        }
        if ((tipo == Tipo.RECESO || tipo == Tipo.UNIDAD) && !b.isActivo()) {
            throw conflicto("No está participando");
        }
        if (tipo == Tipo.RETIRO && !b.isActivo()
                && estancia(vigentes(List.of(b.getId())).get(b.getId())).situacion() == Situacion.RETIRO) {
            throw conflicto("Ya está retirado");
        }
        if (tipo == Tipo.VUELTA && b.isActivo()) {
            throw conflicto("Ya está participando");
        }
        if (tipo == Tipo.UNIDAD && !SIGUIENTE.containsKey(b.getUnidad().getNombre())) {
            throw conflicto("Caminantes no tiene una unidad siguiente");
        }
    }

    private CambiosResponse.Efectos efectos(Long beneficiarioId) {
        YearMonth temporada = CobroService.temporada(hoy());
        List<Deuda> deudas = deudaRepo.findByBeneficiarioId(beneficiarioId);
        List<Deuda> cuotas = cuotasPendientes(beneficiarioId);
        BigDecimal credencial = temporada == null ? null : deudas.stream()
                .filter(d -> d.getTipo() == TipoDeuda.REGISTRO && d.getEstado().equals(PENDIENTE)
                        && d.getMesRef().equals(temporada.toString()))
                .map(Deuda::getMonto).findFirst().orElse(null);
        List<String> campamentos = deudas.stream()
                .filter(d -> d.deCampamento() && !d.getEstado().equals("ANULADA")
                        && (d.getPago() != null || d.getAbonado().signum() > 0))
                .map(Deuda::getMotivo).toList();
        return new CambiosResponse.Efectos(cuotas.stream().map(Deuda::getMesRef).sorted().toList(), sumar(cuotas),
                credencial, campamentos, movimientoRepo.saldo(beneficiarioId).signum() > 0);
    }

    private List<Deuda> cuotasPendientes(Long beneficiarioId) {
        return deudaRepo.findByBeneficiarioIdAndEstado(beneficiarioId, PENDIENTE).stream()
                .filter(d -> d.getTipo() == TipoDeuda.CUOTA_MENSUAL).toList();
    }

    private BigDecimal sumar(List<Deuda> deudas) {
        return deudas.stream().map(Deuda::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Solo quien ve todo puede saber que un pedido no existe
    private Long beneficiarioDe(Long id, String rol) {
        return cambioRepo.beneficiarioDe(id).orElseThrow(() -> tesoreria(rol)
                ? new ResponseStatusException(HttpStatus.NOT_FOUND, "El pedido no existe") : sinPermiso());
    }

    private Beneficiario bloquear(Long beneficiarioId) {
        valorRepo.bloquearValores();
        unidadRepo.findConBloqueoByOrderById();
        return beneficiarioRepo.findConBloqueoById(beneficiarioId).orElseThrow(this::noExisteLaPersona);
    }

    // Uno a la vez: el que espera respuesta o el aceptado que todavía no rige
    private boolean enCurso(Cambio c) {
        return c.getEstado() == Estado.PENDIENTE
                || c.getEstado() == Estado.ACEPTADO && c.getDesde().isAfter(hoy());
    }

    private boolean puedePedir(Tipo tipo, String rol, Long propia, Long unidadId) {
        if (alcance.deUnidad(rol)) {
            return propia != null && propia.equals(unidadId);
        }
        return tipo == Tipo.UNIDAD ? deGrupo(rol) : tesoreria(rol);
    }

    private boolean puedeResponder(Cambio c, String rol, Long propia) {
        if (c.getTipo() != Tipo.UNIDAD) {
            return tesoreria(rol);
        }
        return deGrupo(rol) || propia != null && propia.equals(c.getUnidadNueva().getId());
    }

    private boolean puedeCancelar(Cambio c, String rol, Long propia) {
        if (c.getEstado() == Estado.PENDIENTE) {
            return puedePedir(c.getTipo(), rol, propia, c.getBeneficiario().getUnidad().getId());
        }
        return enCurso(c) && tesoreria(rol);
    }

    private boolean tesoreria(String rol) {
        return rol.equals("ROLE_TESORERO") || rol.equals("ROLE_ADMIN");
    }

    private boolean deGrupo(String rol) {
        return rol.equals("ROLE_ADMIN") || rol.equals("ROLE_RESPONSABLE_GRUPO")
                || rol.equals("ROLE_ASISTENTE_GRUPO");
    }

    // La unidad de un Responsable de Unidad; los demás roles no tienen
    private Long propia(Long operadorId, String rol) {
        return alcance.deUnidad(rol) ? alcance.de(operadorId) : null;
    }

    private CambiosResponse.Pedido pedido(Cambio c, String rol, Long propia) {
        return new CambiosResponse.Pedido(c.getId(), c.getTipo(), c.getDesde(), c.getEstado(),
                nombre(c.getUnidadNueva()), puedeCancelar(c, rol, propia));
    }

    private String nombre(Unidad unidad) {
        return unidad == null ? null : unidad.getNombre();
    }

    // Sin ": ": todo el detalle lo escribe el sistema. El texto de la respuesta nunca va
    private void registrar(Usuario quien, String rol, String accion, Cambio c) {
        String tipo = c.getTipo() == Tipo.UNIDAD ? "cambio de unidad" : c.getTipo().name().toLowerCase();
        registroService.registrar(quien, rol, accion, "beneficiario " + c.getBeneficiario().getId() + ", " + tipo
                + " desde " + c.getDesde() + (c.getUnidadNueva() == null ? ""
                : ", unidad " + c.getUnidad().getId() + " a unidad " + c.getUnidadNueva().getId()));
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    private ResponseStatusException noExisteLaPersona() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "El beneficiario no existe");
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }

    private ResponseStatusException sinPermiso() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso sobre este cambio");
    }
}
