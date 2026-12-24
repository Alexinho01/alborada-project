package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.ApoderadoResponse;
import com.test.alboradaproject.dto.EnlaceResponse;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.services.UsuarioService.CuentaApoderado;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

// Orden de bloqueo en todos los métodos: primero el beneficiario, después el usuario
@Service
public class ApoderadoService {

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private RegistroService registroService;

    @Transactional
    public ApoderadoResponse agregar(Long beneficiarioId, ApoderadoRequest datos, Long operadorId, String rol) {
        Beneficiario beneficiario = beneficiario(beneficiarioId, operadorId, rol);
        if (beneficiario.getApoderados().size() >= 2) {
            throw error(HttpStatus.CONFLICT, "El beneficiario ya tiene dos apoderados");
        }
        CuentaApoderado cuenta = usuarioService.cuentaApoderado(datos, operadorId, rol);
        Usuario apoderado = cuenta.usuario();
        if (ligado(beneficiario, apoderado.getId())) {
            throw error(HttpStatus.CONFLICT, "Esa persona ya es apoderado del beneficiario");
        }
        beneficiario.getApoderados().add(apoderado);
        registrar(operadorId, rol, "AGREGAR_APODERADO", beneficiarioId, apoderado.getId());

        EnlaceResponse enlace = cuenta.nueva()
                ? usuarioService.enlazar(apoderado, operadorId, rol)
                : new EnlaceResponse(null, null);
        return ApoderadoResponse.de(apoderado, cuenta.nueva(), enlace);
    }

    @Transactional
    public void quitar(Long beneficiarioId, Long apoderadoId, Long operadorId, String rol) {
        Beneficiario beneficiario = beneficiario(beneficiarioId, operadorId, rol);
        if (!ligado(beneficiario, apoderadoId)) {
            throw error(HttpStatus.NOT_FOUND, "Esa persona no es apoderado del beneficiario");
        }
        if (beneficiario.getApoderados().size() == 1) {
            throw error(HttpStatus.CONFLICT, "Debe quedar al menos un apoderado");
        }
        beneficiario.getApoderados().removeIf(a -> a.getId().equals(apoderadoId));
        registrar(operadorId, rol, "QUITAR_APODERADO", beneficiarioId, apoderadoId);
    }

    // A un dirigente se le responde igual si el beneficiario no existe o es de otra unidad
    private Beneficiario beneficiario(Long id, Long operadorId, String rol) {
        boolean admin = rol.equals("ROLE_ADMIN");
        if (!admin && !rol.equals("ROLE_RESPONSABLE_UNIDAD") && !rol.equals("ROLE_ASISTENTE_UNIDAD")) {
            throw sinPermiso();
        }
        Beneficiario beneficiario = beneficiarioRepo.findConBloqueoById(id).orElse(null);
        if (admin) {
            if (beneficiario == null) {
                throw error(HttpStatus.NOT_FOUND, "El beneficiario no existe");
            }
            return beneficiario;
        }
        var unidad = usuarioRepo.findById(operadorId).orElseThrow().getUnidad();
        if (beneficiario == null || unidad == null || !unidad.getId().equals(beneficiario.getUnidad().getId())) {
            throw sinPermiso();
        }
        return beneficiario;
    }

    private boolean ligado(Beneficiario beneficiario, Long apoderadoId) {
        return beneficiario.getApoderados().stream().anyMatch(a -> a.getId().equals(apoderadoId));
    }

    private void registrar(Long operadorId, String rol, String accion, Long beneficiarioId, Long apoderadoId) {
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, accion,
                "beneficiario " + beneficiarioId + ", apoderado " + apoderadoId);
    }

    private ResponseStatusException sinPermiso() {
        return error(HttpStatus.FORBIDDEN, "No tienes permiso sobre este beneficiario");
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
