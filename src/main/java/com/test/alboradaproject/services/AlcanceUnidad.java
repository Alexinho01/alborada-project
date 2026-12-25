package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

// Qué unidad puede consultar o cambiar cada rol. Vale el rol elegido en la sesión
@Service
public class AlcanceUnidad {

    private static final Set<String> DE_GRUPO = Set.of("ROLE_ADMIN", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO");
    private static final Set<String> DE_UNIDAD = Set.of("ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD");

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    public boolean deUnidad(String rol) {
        return DE_UNIDAD.contains(rol);
    }

    // La unidad del dirigente, o null si no tiene
    public Long de(Long operadorId) {
        Unidad unidad = usuarioRepo.findById(operadorId).orElseThrow().getUnidad();
        return unidad == null ? null : unidad.getId();
    }

    // Para mirar: la propia, la pedida o, con null, todas
    public Long consultar(Long pedida, Long operadorId, String rol) {
        if (deUnidad(rol)) {
            return propia(operadorId);
        }
        if (!DE_GRUPO.contains(rol)) {
            throw sinPermiso();
        }
        if (pedida != null && !unidadRepo.existsById(pedida)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La unidad no existe");
        }
        return pedida;
    }

    // Para cambiar: el administrador cualquiera y un dirigente solo la suya
    public void exigirCambio(Long unidadId, Long operadorId, String rol) {
        if (!rol.equals("ROLE_ADMIN") && !(deUnidad(rol) && propia(operadorId).equals(unidadId))) {
            throw sinPermiso();
        }
    }

    public Long propia(Long operadorId) {
        Long unidadId = de(operadorId);
        if (unidadId == null) {
            throw sinPermiso();
        }
        return unidadId;
    }

    public ResponseStatusException sinPermiso() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso sobre esta unidad");
    }
}
