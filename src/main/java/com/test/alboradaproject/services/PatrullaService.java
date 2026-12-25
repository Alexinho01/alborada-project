package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Patrulla;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.dto.PatrullaRequest;
import com.test.alboradaproject.dto.PatrullaResponse;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

// Todo cambio bloquea primero la unidad: así no se repite un nombre ni se asigna una que se está quitando
@Service
public class PatrullaService {

    private static final Set<String> CON_PATRULLAS = Set.of("Scouts", "Guías");

    @Autowired
    private AlcanceUnidad alcance;

    @Autowired
    private PatrullaRepository patrullaRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    @Transactional(readOnly = true)
    public List<PatrullaResponse> listar(Long pedida, Long operadorId, String rol) {
        Long unidadId = alcance.consultar(pedida, operadorId, rol);
        return patrullaRepo.listar(unidadId == null, unidadId);
    }

    @Transactional
    public PatrullaResponse crear(PatrullaRequest datos, Long operadorId, String rol) {
        Long unidadId = datos.unidadId() == null && alcance.deUnidad(rol)
                ? alcance.propia(operadorId) : datos.unidadId();
        alcance.exigirCambio(unidadId, operadorId, rol);
        if (unidadId == null) {
            throw error(HttpStatus.BAD_REQUEST, "Indica la unidad");
        }
        Unidad unidad = unidadRepo.findConBloqueoById(unidadId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La unidad no existe"));
        if (!CON_PATRULLAS.contains(unidad.getNombre())) {
            throw error(HttpStatus.CONFLICT, "Solo Scouts y Guías usan patrullas");
        }

        Patrulla patrulla = new Patrulla();
        patrulla.setUnidad(unidad);
        patrulla.setNombre(nombre(datos.nombre(), unidadId, 0));
        patrulla.setColor(datos.color());
        patrullaRepo.save(patrulla);
        registrar(operadorId, rol, "CREAR_PATRULLA", detalle(patrulla));
        return new PatrullaResponse(patrulla.getId(), patrulla.getNombre(), patrulla.getColor(), unidadId,
                unidad.getNombre(), 0);
    }

    @Transactional
    public void corregir(Long id, PatrullaRequest datos, Long operadorId, String rol) {
        Patrulla patrulla = editable(id, operadorId, rol);
        patrulla.setNombre(nombre(datos.nombre(), patrulla.getUnidad().getId(), id));
        patrulla.setColor(datos.color());
        registrar(operadorId, rol, "EDITAR_PATRULLA", detalle(patrulla));
    }

    @Transactional
    public void quitar(Long id, Long operadorId, String rol) {
        Patrulla patrulla = editable(id, operadorId, rol);
        List<Beneficiario> integrantes = beneficiarioRepo.findByPatrullaId(id);
        if (integrantes.stream().anyMatch(Beneficiario::isActivo)) {
            throw error(HttpStatus.CONFLICT, "La patrulla tiene integrantes");
        }
        // Los inactivos no salen en la lista, así que nadie podría sacarlos a mano
        integrantes.forEach(b -> b.setPatrulla(null));
        patrullaRepo.delete(patrulla);
        registrar(operadorId, rol, "QUITAR_PATRULLA", detalle(patrulla));
    }

    private Patrulla editable(Long id, Long operadorId, String rol) {
        Long unidadId = patrullaRepo.unidadDe(id).orElse(null);
        alcance.exigirCambio(unidadId, operadorId, rol);
        if (unidadId != null) {
            unidadRepo.findConBloqueoById(unidadId);
        }
        // Se carga con el bloqueo: otra persona pudo quitarla mientras se esperaba
        return patrullaRepo.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La patrulla no existe"));
    }

    private String nombre(String valor, Long unidadId, long id) {
        String nombre = valor == null ? "" : valor.strip();
        if (nombre.isEmpty() || nombre.length() > 40) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre es obligatorio, de hasta 40 caracteres");
        }
        if (patrullaRepo.repetida(unidadId, nombre, id)) {
            throw error(HttpStatus.CONFLICT, "Ya hay una patrulla con ese nombre");
        }
        return nombre;
    }

    private String detalle(Patrulla p) {
        return "patrulla " + p.getId() + " (" + p.getNombre() + ", " + p.getColor() + "), unidad "
                + p.getUnidad().getId();
    }

    private void registrar(Long operadorId, String rol, String accion, String detalle) {
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, accion, detalle);
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
