package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.*;
import com.test.alboradaproject.domain.entities.Costo.Pagan;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Un campamento es un cobro con dirigentes; quiénes van son sus deudas
@Service
@Transactional(readOnly = true)
public class CampamentoService {

    // Lo más que cabe en el monto de un cobro
    private static final long MAXIMO = 99_999_999;

    private static final String ANULADA = "ANULADA";

    private record Datos(String nombre, int dirigentes, List<Costo> costos, Set<Long> beneficiarios,
                         Set<Long> usuarios) {
    }

    private record Precio(BigDecimal beneficiario, BigDecimal apoderado) {
    }

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private CostoRepository costoRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private AbonoRepository abonoRepo;

    @Autowired
    private GastoRepository gastoRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private EventoRepository eventoRepo;

    @Autowired
    private Clock reloj;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private CobroService cobroService;

    @Autowired
    private DineroService dineroService;

    @Autowired
    private RegistroService registroService;

    public List<CampamentoResumen> listar() {
        List<Cobro> campamentos = cobroRepo.findByDirigentesNotNullOrderByIdDesc();
        Map<Long, List<PersonaCampamentoFila>> personas = deudaRepo
                .delCampamento(campamentos.stream().map(Cobro::getId).toList()).stream()
                .collect(Collectors.groupingBy(PersonaCampamentoFila::cobroId));
        Map<Long, Long> juntado = dineroService.juntadoPorCobro();
        Map<Long, Long> gastado = dineroService.gastadoPorCobro();
        return campamentos.stream().map(c -> {
            List<PersonaCampamentoFila> van = personas.getOrDefault(c.getId(), List.of());
            long beneficiarios = van.stream().filter(p -> p.beneficiarioId() != null).count();
            return new CampamentoResumen(c.getId(), c.getMotivo(), c.getVence(), c.getMonto(), c.getMontoApoderado(),
                    beneficiarios, van.size() - beneficiarios, c.getDirigentes(),
                    juntado.getOrDefault(c.getId(), 0L), gastado.getOrDefault(c.getId(), 0L), van.isEmpty(),
                    desde(c), hasta(c));
        }).toList();
    }

    public PosiblesResponse posibles() {
        List<PosiblesResponse.Unidad> unidades = unidadRepo.findAll(Sort.by("id")).stream()
                .map(u -> new PosiblesResponse.Unidad(u.getId(), u.getNombre(),
                        beneficiarioRepo.activosDe(u.getId())))
                .toList();
        // Los que no han terminado y tienen fecha
        List<PosiblesResponse.Evento> eventos = eventoRepo.proximos(true, null, LocalDate.now(reloj)).stream()
                .filter(e -> e.fecha() != null)
                .map(e -> new PosiblesResponse.Evento(e.id(), e.nombre(), e.unidad(), e.fecha(), e.fechaFin()))
                .toList();
        return new PosiblesResponse(unidades, usuarioRepo.apoderadosActivos(), eventos);
    }

    public CampamentoResponse ver(Long id) {
        Cobro cobro = buscar(id);
        List<PersonaCampamentoFila> van = deudaRepo.delCampamento(List.of(id));
        List<CampamentoResponse.Gasto> gastos = gastoRepo.delCampamento(id);
        Map<Long, Long> porCosto = gastos.stream().filter(g -> g.estado() != Gasto.Estado.ANULADO)
                .collect(Collectors.toMap(CampamentoResponse.Gasto::costoId, CampamentoResponse.Gasto::monto,
                        Long::sum));
        long juntado = dineroService.juntadoPorCobro().getOrDefault(id, 0L);
        long gastado = porCosto.values().stream().mapToLong(Long::longValue).sum();
        return new CampamentoResponse(id, cobro.getMotivo(), cobro.getVence(), cobro.getMonto(),
                cobro.getMontoApoderado(), cobro.getDirigentes(), van.isEmpty(),
                costoRepo.findByCobroIdOrderById(id).stream()
                        .map(c -> new CampamentoResponse.Costo(c.getId(), c.getNombre(), c.getValor(),
                                c.getCantidad(), c.getDias(), c.getPagan(), c.total(),
                                porCosto.getOrDefault(c.getId(), 0L)))
                        .toList(),
                van.stream()
                        .map(p -> new CampamentoResponse.Persona(p.deudaId(), p.beneficiarioId(), p.usuarioId(),
                                p.beneficiarioId() != null ? p.beneficiario() : p.usuario(), p.unidad(), p.monto(),
                                p.abonado(), p.monto().subtract(p.abonado())))
                        .toList(),
                gastos, juntado, gastado, juntado - gastado, desde(cobro), hasta(cobro),
                cobro.getEvento() == null ? null : cobro.getEvento().getId());
    }

    // Para quien lo paga, solo lo suyo; a un apoderado sin relación le responde como si no existiera
    public DesgloseResponse desglose(Long id, Long operadorId, String rol) {
        Cobro cobro = buscar(id);
        List<PersonaCampamentoFila> van = deudaRepo.delCampamento(List.of(id));
        List<PersonaCampamentoFila> mios = List.of();
        if (rol.equals("ROLE_APODERADO")) {
            Set<Long> hijos = new HashSet<>(beneficiarioRepo.idsDeApoderado(operadorId));
            mios = van.stream()
                    .filter(p -> hijos.contains(p.beneficiarioId()) || operadorId.equals(p.usuarioId()))
                    .toList();
            if (mios.isEmpty()) {
                throw noExiste();
            }
        }
        long beneficiarios = van.stream().filter(p -> p.beneficiarioId() != null).count();
        Map<Long, List<DesgloseResponse.Abono>> abonos = abonoRepo
                .vigentesDe(mios.stream().map(PersonaCampamentoFila::deudaId).toList()).stream()
                .collect(Collectors.groupingBy(DesgloseResponse.Abono::deudaId));
        return new DesgloseResponse(cobro.getMotivo(), cobro.getVence(), cobro.getMonto(), cobro.getMontoApoderado(),
                costoRepo.findByCobroIdOrderById(id).stream()
                        .map(c -> new DesgloseResponse.Costo(c.getNombre(), c.getValor(), c.getCantidad(),
                                c.getDias(), c.total(), c.getPagan() == Pagan.TODOS ? van.size() : beneficiarios))
                        .toList(),
                mios.stream()
                        .map(p -> new DesgloseResponse.Propio(p.beneficiarioId(), p.usuarioId(), p.monto(),
                                p.abonado(), p.monto().subtract(p.abonado()),
                                abonos.getOrDefault(p.deudaId(), List.of())))
                        .toList(),
                desde(cobro), hasta(cobro));
    }

    @Transactional
    public CampamentoResponse crear(CampamentoRequest datos, Long operadorId, String rol) {
        Datos d = revisar(datos);
        cobroService.exigirPlazoVigente(datos.vence());

        // El evento antes que las unidades, en el mismo orden que al corregirlo
        Evento evento = eventoLibre(datos.eventoId(), 0);
        unidadRepo.findConBloqueoByOrderById();
        bloquearPersonas(d.beneficiarios(), d.usuarios(), Set.of(), Set.of());
        exigirSinRepetir(d, datos, 0);

        Precio precio = calcular(d.costos(), d.beneficiarios().size(), d.usuarios().size(), d.dirigentes());
        Cobro cobro = new Cobro();
        cobro.setMotivo(d.nombre());
        cobro.setVence(datos.vence());
        cobro.setMonto(precio.beneficiario());
        cobro.setMontoApoderado(precio.apoderado());
        cobro.setDirigentes(d.dirigentes());
        cobro.setEvento(evento);
        cobroRepo.save(cobro);
        d.costos().forEach(c -> {
            c.setCobro(cobro);
            costoRepo.save(c);
        });
        d.beneficiarios().forEach(id -> agregar(cobro, beneficiarioRepo.getReferenceById(id), null));
        d.usuarios().forEach(id -> agregar(cobro, null, usuarioRepo.getReferenceById(id)));

        registrar(operadorId, rol, "CREAR_CAMPAMENTO",
                idsDe(cobro) + ": " + d.nombre() + ", " + resumen(cobro, d));
        return ver(cobro.getId());
    }

    // Con pagos el precio ya no cambia (*): solo el nombre, el plazo y quiénes van
    @Transactional
    public CampamentoResponse editar(Long id, CampamentoRequest datos, Long operadorId, String rol) {
        Datos d = revisar(datos);

        Evento evento = eventoLibre(datos.eventoId(), id);
        unidadRepo.findConBloqueoByOrderById();
        Cobro cobro = bloquear(id);
        List<PersonaCampamentoFila> antes = exigirVigente(id);
        if (!datos.vence().equals(cobro.getVence())) {
            cobroService.exigirPlazoVigente(datos.vence());
        }
        Set<Long> beneficiarios = ids(antes, PersonaCampamentoFila::beneficiarioId);
        Set<Long> usuarios = ids(antes, PersonaCampamentoFila::usuarioId);
        bloquearPersonas(d.beneficiarios(), d.usuarios(), beneficiarios, usuarios);
        exigirSinRepetir(d, datos, id);

        List<Deuda> deudas = deudaRepo.findByCobroId(id).stream()
                .filter(x -> !x.getEstado().equals(ANULADA))
                .toList();
        boolean conPagos = deudas.stream().anyMatch(this::tienePagos);
        List<Costo> actuales = costoRepo.findByCobroIdOrderById(id);
        if (conPagos && (d.dirigentes() != cobro.getDirigentes() || !iguales(actuales, d.costos()))) {
            throw error(HttpStatus.CONFLICT, "Con pagos no se cambian los costos ni los dirigentes");
        }
        List<Deuda> salen = deudas.stream()
                .filter(x -> x.getBeneficiario() != null
                        ? !d.beneficiarios().contains(x.getBeneficiario().getId())
                        : !d.usuarios().contains(x.getUsuario().getId()))
                .toList();
        if (salen.stream().anyMatch(this::tienePagos)) {
            throw error(HttpStatus.CONFLICT, "A quien ya pagó algo no se le quita: primero anula sus pagos");
        }
        Precio nuevo = calcular(d.costos(), d.beneficiarios().size(), d.usuarios().size(), d.dirigentes());

        String antesDe = cobro.getMotivo() + ", " + cobro.getVence();
        guardarCostos(cobro, actuales, d.costos());
        cobro.setMotivo(d.nombre());
        cobro.setVence(datos.vence());
        cobro.setDirigentes(d.dirigentes());
        cobro.setEvento(evento);
        if (!conPagos) {
            cobro.setMonto(nuevo.beneficiario());
            cobro.setMontoApoderado(nuevo.apoderado());
        }
        for (Deuda deuda : deudas) {
            if (salen.contains(deuda)) {
                deuda.setEstado(ANULADA);
                continue;
            }
            deuda.setMotivo(d.nombre());
            deuda.setVence(datos.vence());
            if (!conPagos) {
                poner(deuda, deuda.getBeneficiario() != null ? cobro.getMonto() : cobro.getMontoApoderado());
            }
        }
        d.beneficiarios().stream().filter(x -> !beneficiarios.contains(x))
                .forEach(x -> agregar(cobro, beneficiarioRepo.getReferenceById(x), null));
        d.usuarios().stream().filter(x -> !usuarios.contains(x))
                .forEach(x -> agregar(cobro, null, usuarioRepo.getReferenceById(x)));

        registrar(operadorId, rol, "EDITAR_CAMPAMENTO",
                idsDe(cobro) + ": " + antesDe + " -> " + d.nombre() + ", " + datos.vence() + ", "
                        + resumen(cobro, d));
        return ver(id);
    }

    @Transactional
    public void anular(Long id, String motivo, Long operadorId, String rol) {
        unidadRepo.findConBloqueoByOrderById();
        Cobro cobro = bloquear(id);
        List<PersonaCampamentoFila> van = exigirVigente(id);
        bloquearPersonas(Set.of(), Set.of(), ids(van, PersonaCampamentoFila::beneficiarioId),
                ids(van, PersonaCampamentoFila::usuarioId));
        List<Deuda> deudas = deudaRepo.findByCobroId(id);
        if (deudas.stream().anyMatch(this::tienePagos)) {
            throw error(HttpStatus.CONFLICT, "Primero anula los pagos de este campamento");
        }
        if (dineroService.gastadoPorCobro().containsKey(id)) {
            throw error(HttpStatus.CONFLICT, "Primero anula los gastos de este campamento");
        }
        deudas.forEach(d -> d.setEstado(ANULADA));
        // El evento queda libre para otro campamento
        cobro.setEvento(null);
        registrar(operadorId, rol, "ANULAR_CAMPAMENTO", "cobro " + id + ": " + motivo.strip());
    }

    private Datos revisar(CampamentoRequest datos) {
        String nombre = cobroService.limpiar(datos.nombre(), "El nombre");
        int dirigentes = datos.dirigentes() == null ? 0 : datos.dirigentes();
        if (dirigentes < 0 || dirigentes > 1000) {
            throw Montos.malo("Los dirigentes van de 0 a 1000");
        }
        List<Costo> costos = new ArrayList<>();
        Set<String> nombres = new HashSet<>();
        for (CampamentoRequest.Costo c : datos.costos()) {
            Costo costo = new Costo();
            costo.setNombre(Montos.texto(c.nombre(), 200, "el nombre del costo"));
            if (!nombres.add(costo.getNombre().toLowerCase())) {
                throw Montos.malo("Hay dos costos con el mismo nombre");
            }
            costo.setValor(Montos.entero(c.valor()));
            costo.setDias(c.dias());
            costo.setPagan(c.pagan());
            if (c.dias() != null && (c.dias() < 1 || c.dias() > 365)) {
                throw Montos.malo("Los días van de 1 a 365");
            }
            // La de un costo por día la pone calcular()
            if (c.dias() == null) {
                if (c.cantidad() == null || c.cantidad() < 1 || c.cantidad() > 100_000) {
                    throw Montos.malo("La cantidad va de 1 a 100000");
                }
                costo.setCantidad(c.cantidad());
            }
            costos.add(costo);
        }
        return new Datos(nombre, dirigentes, costos, new TreeSet<>(datos.beneficiarioIds()),
                datos.usuarioIds() == null ? Set.of() : new TreeSet<>(datos.usuarioIds()));
    }

    // El precio de cada grupo es la suma de sus partes subida a la centena. Se divide una sola vez,
    // al final, para no perder pesos en cada costo
    private Precio calcular(List<Costo> costos, int beneficiarios, int apoderados, int dirigentes) {
        int todos = beneficiarios + apoderados;
        long deBeneficiarios = 0;
        long deTodos = 0;
        for (Costo c : costos) {
            if (c.getDias() != null) {
                c.setCantidad(todos + dirigentes);
            }
            // Con valor, cantidad y días ya acotados, el producto cabe en un long
            long total = c.total();
            if (total > MAXIMO || deBeneficiarios + deTodos + total > MAXIMO) {
                throw Montos.malo("El total del campamento es demasiado grande");
            }
            if (c.getPagan() == Pagan.TODOS) {
                deTodos += total;
            } else {
                deBeneficiarios += total;
            }
        }
        return new Precio(centena(deBeneficiarios * todos + deTodos * beneficiarios, (long) beneficiarios * todos),
                centena(deTodos, todos));
    }

    private BigDecimal centena(long total, long entre) {
        long precio = Math.ceilDiv(total, entre * 100) * 100;
        if (precio > MAXIMO) {
            throw Montos.malo("El precio por persona es demasiado grande");
        }
        return BigDecimal.valueOf(precio);
    }

    // Los costos se reconocen por su nombre, para que sus gastos sigan con ellos
    private void guardarCostos(Cobro cobro, List<Costo> actuales, List<Costo> nuevos) {
        Map<String, Costo> porNombre = actuales.stream()
                .collect(Collectors.toMap(c -> c.getNombre().toLowerCase(), Function.identity()));
        Set<String> quedan = nuevos.stream().map(c -> c.getNombre().toLowerCase()).collect(Collectors.toSet());
        List<Costo> salen = actuales.stream().filter(c -> !quedan.contains(c.getNombre().toLowerCase())).toList();
        if (salen.stream().anyMatch(c -> gastoRepo.existsByCostoId(c.getId()))) {
            throw error(HttpStatus.CONFLICT, "Un costo con gastos no se puede quitar ni cambiar de nombre");
        }
        costoRepo.deleteAll(salen);
        for (Costo nuevo : nuevos) {
            Costo actual = porNombre.get(nuevo.getNombre().toLowerCase());
            if (actual == null) {
                nuevo.setCobro(cobro);
                costoRepo.save(nuevo);
                continue;
            }
            actual.setNombre(nuevo.getNombre());
            actual.setValor(nuevo.getValor());
            actual.setCantidad(nuevo.getCantidad());
            actual.setDias(nuevo.getDias());
            actual.setPagan(nuevo.getPagan());
        }
    }

    // Sin contar la cantidad de los costos por día, que sigue a quiénes van
    private boolean iguales(List<Costo> actuales, List<Costo> nuevos) {
        Function<Costo, String> clave = c -> c.getNombre().toLowerCase() + "|" + c.getValor() + "|"
                + (c.getDias() == null ? c.getCantidad() : null) + "|" + c.getDias() + "|" + c.getPagan();
        return actuales.stream().map(clave).collect(Collectors.toSet())
                .equals(nuevos.stream().map(clave).collect(Collectors.toSet()));
    }

    // Todos los que van o dejan de ir, en orden de id. Quien se agrega tiene que estar activo
    private void bloquearPersonas(Set<Long> beneficiarios, Set<Long> usuarios, Set<Long> yaIban,
                                  Set<Long> yaIbanUsuarios) {
        Map<Long, Beneficiario> bloqueados = beneficiarioRepo
                .findConBloqueoByIdInOrderById(union(beneficiarios, yaIban)).stream()
                .collect(Collectors.toMap(Beneficiario::getId, Function.identity()));
        if (beneficiarios.stream().anyMatch(id -> !yaIban.contains(id)
                && (!bloqueados.containsKey(id) || !bloqueados.get(id).isActivo()))) {
            throw Montos.malo("Solo van beneficiarios activos");
        }
        for (Long id : union(usuarios, yaIbanUsuarios)) {
            Usuario usuario = usuarioRepo.findConBloqueoById(id).orElse(null);
            if (!yaIbanUsuarios.contains(id) && (usuario == null || !usuario.isActivo()
                    || usuario.getRoles().stream().noneMatch(r -> r.getNombre().equals("ROLE_APODERADO")))) {
                throw Montos.malo("Solo van apoderados activos");
            }
        }
    }

    private void exigirSinRepetir(Datos d, CampamentoRequest datos, long cobroId) {
        if (deudaRepo.hayCobroIgual(d.beneficiarios(), datos.vence(), d.nombre(), cobroId)
                || cobroRepo.hayBeneficioSinDeudas(true, null, datos.vence(), d.nombre(), cobroId)) {
            throw cobroService.repetido();
        }
    }

    // Con bloqueo: así no lo borran ni lo toman dos campamentos a la vez
    private Evento eventoLibre(Long eventoId, long cobroId) {
        if (eventoId == null) {
            return null;
        }
        // El que ya tenía se acepta aunque después le quitaran la fecha
        Evento evento = eventoRepo.findConBloqueoById(eventoId)
                .filter(e -> e.getFecha() != null || cobroRepo.existsByIdAndEventoId(cobroId, eventoId))
                .orElseThrow(() -> Montos.malo("Elige un evento que exista y tenga fecha"));
        if (cobroRepo.existsByEventoIdAndIdNot(eventoId, cobroId)) {
            throw error(HttpStatus.CONFLICT, "Ese evento ya tiene un campamento");
        }
        return evento;
    }

    private LocalDate desde(Cobro cobro) {
        return cobro.getEvento() == null ? null : cobro.getEvento().getFecha();
    }

    private LocalDate hasta(Cobro cobro) {
        Evento evento = cobro.getEvento();
        if (evento == null) {
            return null;
        }
        return evento.getFechaFin() == null ? evento.getFecha() : evento.getFechaFin();
    }

    private void agregar(Cobro cobro, Beneficiario beneficiario, Usuario usuario) {
        Deuda deuda = new Deuda();
        deuda.setTipo(TipoDeuda.BENEFICIOS);
        deuda.setMotivo(cobro.getMotivo());
        deuda.setVence(cobro.getVence());
        deuda.setCobro(cobro);
        deuda.setBeneficiario(beneficiario);
        deuda.setUsuario(usuario);
        poner(deuda, beneficiario != null ? cobro.getMonto() : cobro.getMontoApoderado());
        deudaRepo.save(deuda);
    }

    // Si no le toca pagar nada no queda debiendo
    private void poner(Deuda deuda, BigDecimal monto) {
        deuda.setMonto(monto);
        deuda.setEstado(monto.signum() == 0 ? "PAGADO" : "PENDIENTE");
    }

    private boolean tienePagos(Deuda deuda) {
        return deuda.getPago() != null || deuda.getAbonado().signum() > 0;
    }

    private Cobro buscar(Long id) {
        return cobroRepo.findById(id).filter(c -> c.getDirigentes() != null).orElseThrow(this::noExiste);
    }

    private Cobro bloquear(Long id) {
        return cobroRepo.findConBloqueoById(id).filter(c -> c.getDirigentes() != null).orElseThrow(this::noExiste);
    }

    private List<PersonaCampamentoFila> exigirVigente(Long id) {
        List<PersonaCampamentoFila> van = deudaRepo.delCampamento(List.of(id));
        if (van.isEmpty()) {
            throw error(HttpStatus.CONFLICT, "El campamento está anulado");
        }
        return van;
    }

    private Set<Long> ids(List<PersonaCampamentoFila> filas, Function<PersonaCampamentoFila, Long> id) {
        return filas.stream().map(id).filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
    }

    private Set<Long> union(Set<Long> uno, Set<Long> otro) {
        return Stream.concat(uno.stream(), otro.stream()).collect(Collectors.toCollection(TreeSet::new));
    }

    private String resumen(Cobro cobro, Datos d) {
        return cobro.getMonto().stripTrailingZeros().toPlainString() + " por beneficiario, "
                + cobro.getMontoApoderado().stripTrailingZeros().toPlainString() + " por apoderado, "
                + d.beneficiarios().size() + " beneficiarios, " + d.usuarios().size() + " apoderados, "
                + d.dirigentes() + " dirigentes";
    }

    // Antes de ": ", donde el registro cambia los ids por nombres
    private String idsDe(Cobro cobro) {
        return "cobro " + cobro.getId()
                + (cobro.getEvento() == null ? "" : ", evento " + cobro.getEvento().getId());
    }

    private void registrar(Long operadorId, String rol, String accion, String detalle) {
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, accion, detalle);
    }

    private ResponseStatusException noExiste() {
        return error(HttpStatus.NOT_FOUND, "El campamento no existe");
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
