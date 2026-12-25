package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Evento;
import com.test.alboradaproject.domain.entities.Evento.Tipo;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.dto.EventoFila;
import com.test.alboradaproject.dto.EventoRequest;
import com.test.alboradaproject.dto.EventoResponse;
import com.test.alboradaproject.repositories.CobroRepository;
import com.test.alboradaproject.repositories.EventoRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class EventoService {

    // Crean y cambian los eventos de todo el grupo
    private static final Set<String> DEL_GRUPO = Set.of(
            "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO", "ROLE_TESORERO", "ROLE_COMITE");

    @Autowired
    private Clock reloj;

    @Autowired
    private AlcanceUnidad alcance;

    @Autowired
    private EventoRepository eventoRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    // Sin fechas, los que vienen y los sin fecha
    @Transactional(readOnly = true)
    public List<EventoResponse> listar(LocalDate desde, LocalDate hasta, Long operadorId, String rol) {
        exigirComite(operadorId, rol);
        boolean apoderado = rol.equals("ROLE_APODERADO");
        Long apoderadoId = apoderado ? operadorId : null;
        if ((desde == null) != (hasta == null)) {
            throw error(HttpStatus.BAD_REQUEST, "Indica las dos fechas o ninguna");
        }
        if (desde != null && (hasta.isBefore(desde) || hasta.isAfter(desde.plusMonths(12)))) {
            throw error(HttpStatus.BAD_REQUEST, "El período es de hasta 12 meses");
        }
        List<EventoFila> filas = desde == null
                ? eventoRepo.proximos(!apoderado, apoderadoId, LocalDate.now(reloj))
                : eventoRepo.entre(!apoderado, apoderadoId, desde, hasta);
        return respuestas(filas, operadorId, rol);
    }

    @Transactional
    public EventoResponse crear(EventoRequest datos, Long operadorId, String rol) {
        exigirComite(operadorId, rol);
        Evento evento = new Evento();
        copiar(datos, evento, operadorId, rol);
        eventoRepo.save(evento);
        registrar(operadorId, rol, "CREAR_EVENTO", detalle(evento));
        return respuesta(evento, operadorId, rol);
    }

    @Transactional
    public EventoResponse corregir(Long id, EventoRequest datos, Long operadorId, String rol) {
        Evento evento = editable(id, operadorId, rol);
        copiar(datos, evento, operadorId, rol);
        registrar(operadorId, rol, "EDITAR_EVENTO", detalle(evento));
        return respuesta(evento, operadorId, rol);
    }

    // Se borra: su nombre queda en el registro de cambios
    @Transactional
    public void quitar(Long id, Long operadorId, String rol) {
        Evento evento = editable(id, operadorId, rol);
        // Con el evento ya bloqueado: nadie lo liga a un campamento mientras se borra
        if (cobroRepo.existsByEventoId(id)) {
            throw error(HttpStatus.CONFLICT,
                    "Ese evento es la fecha de un campamento: primero quítalo del campamento o anúlalo");
        }
        eventoRepo.delete(evento);
        registrar(operadorId, rol, "QUITAR_EVENTO", detalle(evento));
    }

    private Evento editable(Long id, Long operadorId, String rol) {
        exigirComite(operadorId, rol);
        Evento evento = eventoRepo.findConBloqueoById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El evento no existe"));
        if (!puede(rol, propia(operadorId, rol), unidadDe(evento))) {
            throw sinPermiso();
        }
        return evento;
    }

    // El permiso se revisa sobre el destino que se pide, y recién después los datos
    private void copiar(EventoRequest datos, Evento evento, Long operadorId, String rol) {
        Long propia = propia(operadorId, rol);
        boolean delGrupo = datos.tipo() == Tipo.GRUPO;
        Long destino = datos.unidadId() == null && !delGrupo ? propia : datos.unidadId();
        if (!puede(rol, propia, destino)) {
            throw sinPermiso();
        }
        if (delGrupo != (destino == null)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Un evento de grupo no lleva unidad y uno de unidad o distrito sí");
        }
        String nombre = limpiar(datos.nombre());
        String encargado = limpiar(datos.encargado());
        if (nombre == null || nombre.length() > 200) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre es obligatorio, de hasta 200 caracteres");
        }
        if (encargado != null && encargado.length() > 100) {
            throw error(HttpStatus.BAD_REQUEST, "El encargado puede tener hasta 100 caracteres");
        }
        if (datos.fechaFin() != null && (datos.fecha() == null || datos.fechaFin().isBefore(datos.fecha()))) {
            throw error(HttpStatus.BAD_REQUEST, "El término va después de la fecha de inicio");
        }
        if (datos.valor() != null && datos.valor() <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "El valor debe ser mayor que 0");
        }
        evento.setUnidad(destino == null ? null : unidadRepo.findById(destino)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La unidad no existe")));
        evento.setNombre(nombre);
        evento.setTipo(datos.tipo());
        evento.setFecha(datos.fecha());
        evento.setFechaFin(datos.fechaFin());
        evento.setEncargado(encargado);
        evento.setValor(datos.valor());
    }

    private boolean puede(String rol, Long propia, Long destino) {
        if (rol.equals("ROLE_ADMIN")) {
            return true;
        }
        if (alcance.deUnidad(rol)) {
            return propia != null && propia.equals(destino);
        }
        return DEL_GRUPO.contains(rol) && destino == null;
    }

    private EventoResponse respuesta(Evento e, Long operadorId, String rol) {
        Unidad unidad = e.getUnidad();
        EventoFila fila = new EventoFila(e.getId(), e.getNombre(), e.getTipo(), e.getFecha(), e.getFechaFin(),
                e.getEncargado(), e.getValor(), unidad == null ? null : unidad.getId(),
                unidad == null ? null : unidad.getNombre());
        return respuestas(List.of(fila), operadorId, rol).getFirst();
    }

    // Con qué otros coincide cada uno; al apoderado no se le dice
    private List<EventoResponse> respuestas(List<EventoFila> filas, Long operadorId, String rol) {
        Long propia = propia(operadorId, rol);
        List<EventoFila> otros = rol.equals("ROLE_APODERADO") ? List.of() : enLasMismasFechas(filas);
        return filas.stream().map(f -> new EventoResponse(f.id(), f.nombre(), f.tipo(), f.fecha(), f.fechaFin(),
                f.encargado(), f.valor(), f.unidadId(), f.unidad(), puede(rol, propia, f.unidadId()),
                otros.stream()
                        .filter(o -> f.fecha() != null && !o.id().equals(f.id())
                                && !o.fecha().isAfter(f.hasta()) && !o.hasta().isBefore(f.fecha()))
                        .map(o -> new EventoResponse.Coincidencia(o.id(), o.nombre(), o.unidad()))
                        .toList()))
                .toList();
    }

    // Una sola consulta para todo el tramo que ocupan
    private List<EventoFila> enLasMismasFechas(List<EventoFila> filas) {
        List<EventoFila> conFecha = filas.stream().filter(f -> f.fecha() != null).toList();
        if (conFecha.isEmpty()) {
            return List.of();
        }
        LocalDate desde = conFecha.stream().map(EventoFila::fecha).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate hasta = conFecha.stream().map(EventoFila::hasta).max(Comparator.naturalOrder()).orElseThrow();
        return eventoRepo.entre(true, null, desde, hasta);
    }

    // La sesión guarda el rol: si se lo quitaron, deja de valer en el acto
    private void exigirComite(Long operadorId, String rol) {
        if (rol.equals("ROLE_COMITE") && usuarioRepo.findById(operadorId).orElseThrow().getRoles().stream()
                .noneMatch(r -> r.getNombre().equals(rol))) {
            throw sinPermiso();
        }
    }

    private Long propia(Long operadorId, String rol) {
        return alcance.deUnidad(rol) ? alcance.de(operadorId) : null;
    }

    private Long unidadDe(Evento evento) {
        return evento.getUnidad() == null ? null : evento.getUnidad().getId();
    }

    private String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private String detalle(Evento e) {
        Long unidad = unidadDe(e);
        return "evento " + e.getId() + ": " + e.getNombre() + ", " + e.getFecha() + ", "
                + (unidad == null ? "todo el grupo" : "unidad " + unidad);
    }

    private void registrar(Long operadorId, String rol, String accion, String detalle) {
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, accion, detalle);
    }

    private ResponseStatusException sinPermiso() {
        return error(HttpStatus.FORBIDDEN, "No tienes permiso sobre este evento");
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
