package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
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

    public record CuentaApoderado(Usuario usuario, boolean nueva) {
    }

    private record Contacto(String nombre, String correo, String telefono) {
    }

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
        Contacto contacto = validarContacto(datos.nombre(), datos.correo(), datos.telefono());
        String correo = contacto.correo();
        String telefono = contacto.telefono();
        if (correo != null && usuarioRepo.findByEmail(correo).isPresent()) {
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo");
        }
        if (telefono != null && usuarioRepo.findByTelefono(telefono).isPresent()) {
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese teléfono");
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(contacto.nombre());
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
        guardarNuevo(usuario);

        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "CREAR_USUARIO",
                "usuario " + usuario.getId() + " con roles " + datos.roles());
        return UsuarioResponse.de(usuario);
    }

    @Transactional
    public EnlaceResponse crearEnlace(Long usuarioId, Long adminId, String rol) {
        Usuario usuario = usuarioRepo.findConBloqueoById(usuarioId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El usuario no existe"));
        return enlazar(usuario, adminId, rol);
    }

    // Presidencia y secretaría del comité de apoderados. Repetirlo no cambia nada
    @Transactional
    public void darComite(Long usuarioId, Long adminId, String rol) {
        Usuario usuario = cuentaBloqueada(usuarioId);
        if (usuario.getRoles().stream().anyMatch(r -> r.getNombre().equals("ROLE_COMITE"))) {
            return;
        }
        agregarRol(usuario, roleRepo.findByNombre("ROLE_COMITE").orElseThrow(),
                usuarioRepo.getReferenceById(adminId), rol);
    }

    // Devuelve si lo tenía
    @Transactional
    public boolean quitarComite(Long usuarioId, Long adminId, String rol) {
        Usuario usuario = cuentaBloqueada(usuarioId);
        if (usuario.getRoles().stream().noneMatch(r -> r.getNombre().equals("ROLE_COMITE"))) {
            return false;
        }
        if (usuario.getRoles().size() == 1) {
            throw error(HttpStatus.CONFLICT, "La cuenta quedaría sin ningún rol");
        }
        usuario.getRoles().removeIf(r -> r.getNombre().equals("ROLE_COMITE"));
        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "QUITAR_ROL",
                "usuario " + usuarioId + ", rol ROLE_COMITE");
        return true;
    }

    private Usuario cuentaBloqueada(Long usuarioId) {
        return usuarioRepo.findConBloqueoById(usuarioId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El usuario no existe"));
    }

    private void agregarRol(Usuario cuenta, Role nuevo, Usuario operador, String rol) {
        // Sin último rol se entra con el primero por orden alfabético, y el nuevo podría pasar adelante
        if (cuenta.getUltimoRol() == null) {
            cuenta.setUltimoRol(cuenta.getRoles().stream().map(Role::getNombre).sorted().findFirst().orElse(null));
        }
        cuenta.getRoles().add(nuevo);
        registroService.registrar(operador, rol, "AGREGAR_ROL",
                "usuario " + cuenta.getId() + ", rol " + nuevo.getNombre());
    }

    // Liga la cuenta del correo o teléfono, o crea una nueva solo con el rol de apoderado
    @Transactional
    public CuentaApoderado cuentaApoderado(ApoderadoRequest datos, Long operadorId, String rol) {
        if (datos == null) {
            throw error(HttpStatus.BAD_REQUEST, "Faltan los datos del apoderado");
        }
        Contacto contacto = validarContacto(datos.nombre(), datos.correo(), datos.telefono());
        Usuario cuenta = buscarCuenta(contacto);
        Role apoderado = roleRepo.findByNombre("ROLE_APODERADO").orElseThrow();
        Usuario operador = usuarioRepo.getReferenceById(operadorId);

        if (cuenta == null) {
            Usuario nueva = new Usuario();
            nueva.setNombre(contacto.nombre());
            nueva.setEmail(contacto.correo());
            nueva.setTelefono(contacto.telefono());
            nueva.getRoles().add(apoderado);
            guardarNuevo(nueva);
            registroService.registrar(operador, rol, "CREAR_USUARIO",
                    "usuario " + nueva.getId() + " con roles [ROLE_APODERADO]");
            return new CuentaApoderado(nueva, true);
        }

        if (!cuenta.isActivo()) {
            throw error(HttpStatus.BAD_REQUEST, "La cuenta del apoderado está inactiva");
        }
        if (cuenta.getRoles().stream().noneMatch(r -> r.getNombre().equals("ROLE_APODERADO"))) {
            agregarRol(cuenta, apoderado, operador, rol);
        }
        return new CuentaApoderado(cuenta, false);
    }

    @Transactional
    public EnlaceResponse enlazar(Usuario usuario, Long operadorId, String rol) {
        String enlace = enlaceService.crear(usuario);
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "GENERAR_ENLACE",
                "usuario " + usuario.getId());
        return new EnlaceResponse(enlace, whatsapp(usuario, enlace));
    }

    private Contacto validarContacto(String nombre, String correo, String telefono) {
        if (vacio(nombre)) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre es obligatorio");
        }
        String correoLimpio = vacio(correo) ? null : correo.trim().toLowerCase(Locale.ROOT);
        if (nombre.length() > 255 || (correoLimpio != null && correoLimpio.length() > 255)) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre y el correo no pueden pasar de 255 caracteres");
        }
        String telefonoLimpio = null;
        if (!vacio(telefono)) {
            telefonoLimpio = normalizarTelefono(telefono);
            if (telefonoLimpio == null) {
                throw error(HttpStatus.BAD_REQUEST, "El teléfono no es un celular válido");
            }
        }
        if (correoLimpio == null && telefonoLimpio == null) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresa un correo o un teléfono");
        }
        return new Contacto(nombre.trim(), correoLimpio, telefonoLimpio);
    }

    private Usuario buscarCuenta(Contacto contacto) {
        Usuario porCorreo = contacto.correo() == null ? null
                : usuarioRepo.findConBloqueoByEmail(contacto.correo()).orElse(null);
        Usuario porTelefono = contacto.telefono() == null ? null
                : usuarioRepo.findConBloqueoByTelefono(contacto.telefono()).orElse(null);
        Usuario cuenta = porCorreo != null ? porCorreo : porTelefono;
        boolean dosCuentas = porCorreo != null && porTelefono != null
                && !porCorreo.getId().equals(porTelefono.getId());
        // Un solo mensaje: distinguir los casos revelaría si un dato ajeno tiene cuenta
        if (dosCuentas || cuenta != null && (distinto(contacto.correo(), cuenta.getEmail())
                || distinto(contacto.telefono(), cuenta.getTelefono()))) {
            throw error(HttpStatus.CONFLICT, "El correo y el teléfono no corresponden a una misma cuenta");
        }
        return cuenta;
    }

    private static boolean distinto(String ingresado, String guardado) {
        return ingresado != null && guardado != null && !ingresado.equalsIgnoreCase(guardado);
    }

    private void guardarNuevo(Usuario usuario) {
        try {
            usuarioRepo.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            // Otra creación simultánea ganó con el mismo correo o teléfono
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo o teléfono");
        }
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
