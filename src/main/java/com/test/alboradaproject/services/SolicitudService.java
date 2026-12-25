package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Solicitud;
import com.test.alboradaproject.domain.entities.Solicitud.Estado;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Pedir más dinero al grupo. Lo que falta sale de lo del grupo
@Service
public class SolicitudService {

    @Autowired
    private Clock reloj;

    @Autowired
    private AlcanceUnidad alcance;

    @Autowired
    private SolicitudRepository solicitudRepo;

    @Autowired
    private GastoRepository gastoRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private DineroService dineroService;

    @Autowired
    private RegistroService registroService;

    @Transactional(readOnly = true)
    public List<SolicitudResponse> deMiUnidad(Long operadorId) {
        return solicitudRepo.listar(false, alcance.propia(operadorId));
    }

    @Transactional(readOnly = true)
    public List<SolicitudResponse> todas() {
        DineroResponse dinero = dineroService.calcular();
        Map<Long, Long> comprado = comprado();
        return solicitudRepo.listar(true, null).stream()
                .map(s -> s.estado() == Estado.POR_REVISAR ? conCuentas(s, dinero, comprado) : s)
                .toList();
    }

    @Transactional
    public SolicitudResponse pedir(SolicitudRequest datos, Long operadorId, String rol) {
        Long unidadId = alcance.propia(operadorId);
        long monto = Montos.entero(datos.monto());
        String motivo = Montos.texto(datos.motivo(), 300, "para qué lo necesitan");
        // Con bloqueo: el mismo pedido enviado dos veces queda una
        Unidad unidad = unidadRepo.findConBloqueoById(unidadId).orElseThrow();
        if (solicitudRepo.existsByUnidadIdAndEstadoAndMontoAndMotivo(unidadId, Estado.POR_REVISAR, monto, motivo)) {
            throw conflicto("Ya hay una solicitud igual por revisar");
        }

        Usuario autor = usuarioRepo.findById(operadorId).orElseThrow();
        Solicitud solicitud = new Solicitud();
        solicitud.setUnidad(unidad);
        solicitud.setMonto(monto);
        solicitud.setMotivo(motivo);
        solicitud.setEstado(Estado.POR_REVISAR);
        solicitud.setUsuario(autor);
        solicitud.setFecha(LocalDate.now(reloj));
        solicitudRepo.save(solicitud);
        registroService.registrar(autor, rol, "PEDIR_DINERO", "unidad " + unidadId + ", " + monto + ": " + motivo);
        return respuesta(solicitud);
    }

    // Bloquea todas las unidades: dos respuestas a la vez no pasan lo que queda del grupo
    @Transactional
    public SolicitudResponse responder(Long id, RevisionRequest datos, Long operadorId, String rol) {
        unidadRepo.findConBloqueoByOrderById();
        Solicitud solicitud = solicitudRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud no existe"));
        if (solicitud.getEstado() != Estado.POR_REVISAR) {
            throw conflicto("La solicitud ya fue respondida");
        }
        Long unidadId = solicitud.getUnidad().getId();
        String detalle = "unidad " + unidadId + ", " + solicitud.getMonto();

        if (datos.aceptar()) {
            DineroResponse dinero = dineroService.calcular();
            long aporte = conCuentas(respuesta(solicitud), dinero, comprado()).falta();
            // Si no falta nada se acepta aunque el grupo no tenga
            if (aporte > 0 && aporte > dinero.grupo().queda()) {
                throw conflicto("El grupo no tiene lo que falta: " + aporte);
            }
            solicitud.setEstado(Estado.ACEPTADA);
            solicitud.setAporte(aporte);
            detalle += ", pone el grupo " + aporte;
        } else {
            String motivo = Montos.texto(datos.motivo(), 300, "el motivo del rechazo");
            detalle += ": " + motivo;
            solicitud.setEstado(Estado.RECHAZADA);
            solicitud.setRespuesta(motivo);
        }
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol,
                datos.aceptar() ? "ACEPTAR_SOLICITUD" : "RECHAZAR_SOLICITUD", detalle);
        return respuesta(solicitud);
    }

    // Por unidad, lo comprado que todavía no se transfiere, sin lo rechazado
    private Map<Long, Long> comprado() {
        return gastoRepo.pendientes().stream().collect(Collectors.toMap(
                PendienteFila::unidadId, PendienteFila::total, Long::sum));
    }

    private SolicitudResponse conCuentas(SolicitudResponse s, DineroResponse dinero, Map<Long, Long> comprado) {
        long tiene = dinero.unidades().stream().filter(u -> u.unidadId().equals(s.unidadId()))
                .findFirst().orElseThrow().queda();
        long usado = comprado.getOrDefault(s.unidadId(), 0L);
        return new SolicitudResponse(s.id(), s.unidadId(), s.unidad(), s.fecha(), s.monto(), s.motivo(), s.estado(),
                s.aporte(), s.respuesta(), s.pedidaPor(), tiene, usado, Math.max(0, s.monto() - (tiene - usado)));
    }

    private SolicitudResponse respuesta(Solicitud s) {
        return new SolicitudResponse(s.getId(), s.getUnidad().getId(), s.getUnidad().getNombre(), s.getFecha(),
                s.getMonto(), s.getMotivo(), s.getEstado(), s.getAporte(), s.getRespuesta(),
                s.getUsuario().getNombre());
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}
