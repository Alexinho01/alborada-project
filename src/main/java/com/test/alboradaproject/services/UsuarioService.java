package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.EnlaceResponse;
import com.test.alboradaproject.dto.UsuarioRequest;
import com.test.alboradaproject.dto.UsuarioResponse;
import com.test.alboradaproject.repositories.RoleRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Service
public class UsuarioService {

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private EnlaceService enlaceService;

    @Autowired
    private RegistroService registroService;

    // Devuelve +569XXXXXXXX, o null si no es un celular chileno
    public static String normalizarTelefono(String telefono) {
        String digitos = telefono.replaceAll("[^0-9]", "");
        if (digitos.length() == 9 && digitos.startsWith("9")) {
            digitos = "56" + digitos;
        }
        return digitos.matches("569[0-9]{8}") ? "+" + digitos : null;
    }

    @Transactional
    public List<UsuarioResponse> listar(Long adminId, String rol) {
        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "VER_USUARIOS", null);
        return usuarioRepo.findAll().stream().map(UsuarioResponse::de).toList();
    }

    @Transactional
    public UsuarioResponse crear(UsuarioRequest datos, Long adminId, String rol) {
        String correo = vacio(datos.correo()) ? null : datos.correo().toLowerCase(Locale.ROOT);
        if (datos.nombre().length() > 255 || (correo != null && correo.length() > 255)) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre y el correo no pueden pasar de 255 caracteres");
        }
        String telefono = null;
        if (!vacio(datos.telefono())) {
            telefono = normalizarTelefono(datos.telefono());
            if (telefono == null) {
                throw error(HttpStatus.BAD_REQUEST, "El teléfono no es un celular válido");
            }
        }
        if (correo == null && telefono == null) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresa un correo o un teléfono");
        }
        if (correo != null && usuarioRepo.findByEmail(correo).isPresent()) {
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo");
        }
        if (telefono != null && usuarioRepo.findByTelefono(telefono).isPresent()) {
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese teléfono");
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(datos.nombre().trim());
        usuario.setEmail(correo);
        usuario.setTelefono(telefono);
        for (String nombre : datos.roles()) {
            usuario.getRoles().add(roleRepo.findByNombre(nombre)
                    .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "Hay un rol que no existe")));
        }
        if (datos.unidadId() != null) {
            usuario.setUnidad(unidadRepo.findById(datos.unidadId())
                    .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "La unidad no existe")));
        } else if (datos.roles().stream().anyMatch(r -> r.endsWith("_UNIDAD"))) {
            throw error(HttpStatus.BAD_REQUEST, "Los roles de unidad necesitan una unidad");
        }
        try {
            usuarioRepo.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            // Otra creación simultánea ganó con el mismo correo o teléfono
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo o teléfono");
        }

        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "CREAR_USUARIO",
                "usuario " + usuario.getId() + " con roles " + datos.roles());
        return UsuarioResponse.de(usuario);
    }

    @Transactional
    public EnlaceResponse crearEnlace(Long usuarioId, Long adminId, String rol) {
        Usuario usuario = usuarioRepo.findById(usuarioId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El usuario no existe"));
        String enlace = enlaceService.crear(usuario);
        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "GENERAR_ENLACE",
                "usuario " + usuarioId);
        return new EnlaceResponse(enlace, whatsapp(usuario, enlace));
    }

    private String whatsapp(Usuario usuario, String enlace) {
        if (usuario.getTelefono() == null) {
            return null;
        }
        String mensaje = "Hola " + usuario.getNombre() + ", crea tu contraseña de Alborada con este enlace "
                + "(dura 48 horas y sirve una sola vez): " + enlace;
        // URLEncoder escribe los espacios como "+", que WhatsApp puede mostrar tal cual
        return "https://wa.me/" + usuario.getTelefono().replace("+", "") + "?text="
                + URLEncoder.encode(mensaje, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
