package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.dto.SesionResponse;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class SesionService {

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private EnlaceService enlaceService;

    @Autowired
    private SessionRegistry sesiones;

    private final PasswordEncoder encoder;

    // Se compara contra este hash cuando no hay cuenta, para tardar lo mismo
    private final String hashFalso;

    public SesionService(PasswordEncoder encoder) {
        this.encoder = encoder;
        this.hashFalso = encoder.encode(UUID.randomUUID().toString());
    }

    // noRollbackFor: el contador de intentos se guarda aunque se responda con error
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public SesionResponse entrar(String usuario, String contrasena) {
        Usuario u = buscar(usuario);
        if (u == null || u.getContrasena() == null || !u.isActivo() || u.getRoles().isEmpty()) {
            encoder.matches(contrasena, hashFalso);
            throw datosIncorrectos();
        }
        if (!contrasenaCorrecta(u, contrasena)) {
            throw datosIncorrectos();
        }

        List<String> roles = u.getRoles().stream().map(Role::getNombre).sorted().toList();
        String rol = roles.contains(u.getUltimoRol()) ? u.getUltimoRol() : roles.getFirst();
        registroService.registrar(u, rol, "ENTRAR", null);
        return respuesta(u, rol);
    }

    // Cuenta los intentos y bloquea. No lanza error, para que el intento quede guardado.
    // La cuenta llega bloqueada en la base, para que dos intentos a la vez cuenten dos
    @Transactional
    public boolean contrasenaCorrecta(Usuario u, String contrasena) {
        if (u.getBloqueadoHasta() != null && u.getBloqueadoHasta().isAfter(LocalDateTime.now())) {
            // Sin esto, responder más rápido delata que la cuenta existe
            encoder.matches(contrasena, hashFalso);
            return false;
        }
        if (!encoder.matches(contrasena, u.getContrasena())) {
            sumarIntento(u);
            return false;
        }
        u.setIntentosFallidos(0);
        u.setBloqueadoHasta(null);
        return true;
    }

    @Transactional(readOnly = true)
    public boolean sigueVigente(Long usuarioId, String contrasena, String rol) {
        Usuario u = usuarioRepo.findById(usuarioId).orElseThrow();
        return u.isActivo() && u.getRoles().stream().anyMatch(r -> r.getNombre().equals(rol))
                && encoder.matches(contrasena, u.getContrasena());
    }

    @Transactional(readOnly = true)
    public SesionResponse ver(Long usuarioId, String rol) {
        return respuesta(usuarioRepo.findById(usuarioId).orElseThrow(), rol);
    }

    @Transactional
    public SesionResponse cambiarRol(Long usuarioId, String rolActual, String rolNuevo) {
        Usuario u = usuarioRepo.findById(usuarioId).orElseThrow();
        if (u.getRoles().stream().noneMatch(r -> r.getNombre().equals(rolNuevo))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes ese rol");
        }
        u.setUltimoRol(rolNuevo);
        registroService.registrar(u, rolActual, "CAMBIAR_ROL", "a " + rolNuevo);
        return respuesta(u, rolNuevo);
    }

    @Transactional
    public void salir(Long usuarioId, String rol) {
        registroService.registrar(usuarioRepo.getReferenceById(usuarioId), rol, "SALIR", null);
    }

    @Transactional
    public Long crearContrasena(String codigo, String contrasena) {
        // BCrypt solo admite 72 bytes; ñ y tildes ocupan 2
        if (contrasena.codePointCount(0, contrasena.length()) < 8
                || contrasena.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos 8 caracteres y no ser demasiado larga (máximo 72 bytes)");
        }
        Usuario u = enlaceService.usar(codigo);
        u.setContrasena(encoder.encode(contrasena));
        u.setIntentosFallidos(0);
        u.setBloqueadoHasta(null);
        registroService.registrar(u, null, "CREAR_CONTRASENA", null);
        return u.getId();
    }

    // Se llama cuando el cambio ya quedó guardado
    public void cerrarSesiones(Long usuarioId) {
        for (Object principal : sesiones.getAllPrincipals()) {
            if (principal instanceof Sesion sesion && sesion.id().equals(usuarioId)) {
                sesiones.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
            }
        }
    }

    private SesionResponse respuesta(Usuario u, String rol) {
        return SesionResponse.de(u, rol, rol.equals("ROLE_APODERADO") && usuarioRepo.faltanDatos(u.getId()));
    }

    private Usuario buscar(String usuario) {
        if (usuario.contains("@")) {
            return usuarioRepo.findConBloqueoByEmail(usuario.trim().toLowerCase(Locale.ROOT)).orElse(null);
        }
        String telefono = UsuarioService.normalizarTelefono(usuario);
        return telefono == null ? null : usuarioRepo.findConBloqueoByTelefono(telefono).orElse(null);
    }

    private void sumarIntento(Usuario u) {
        u.setIntentosFallidos(u.getIntentosFallidos() + 1);
        if (u.getIntentosFallidos() >= 5) {
            u.setIntentosFallidos(0);
            u.setBloqueadoHasta(LocalDateTime.now().plusMinutes(15));
            registroService.registrar(u, null, "BLOQUEAR_CUENTA", "5 intentos fallidos");
        }
    }

    private ResponseStatusException datosIncorrectos() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Datos incorrectos o cuenta bloqueada. Si fallaste 5 veces, espera 15 minutos.");
    }
}
