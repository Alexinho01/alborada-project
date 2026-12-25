package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Unidad;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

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

    public record CuentaEditada(UsuarioResponse cuenta, boolean cerrarSesiones) {
    }

    public record CuentaApoderado(Usuario usuario, boolean nueva) {
    }

    record Contacto(String nombre, String correo, String telefono) {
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
        return usuarioRepo.todas().stream().map(UsuarioResponse::de).toList();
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
        datos.roles().forEach(nombre -> usuario.getRoles().add(buscarRol(nombre)));
        if (datos.unidadId() != null) {
            usuario.setUnidad(buscarUnidad(datos.unidadId()));
        } else if (conRolDeUnidad(datos.roles())) {
            throw error(HttpStatus.BAD_REQUEST, "Los roles de unidad necesitan una unidad");
        }
        guardar(usuario);

        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "CREAR_USUARIO",
                "usuario " + usuario.getId() + " con roles " + datos.roles());
        return UsuarioResponse.de(usuario);
    }

    @Transactional
    public EnlaceResponse crearEnlace(Long usuarioId, Long adminId, String rol) {
        Usuario usuario = usuarioRepo.findConBloqueoById(usuarioId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El usuario no existe"));
        if (!usuario.isActivo()) {
            throw error(HttpStatus.CONFLICT, "La cuenta está desactivada");
        }
        return enlazar(usuario, adminId, rol);
    }

    @Transactional
    public CuentaEditada editar(Long usuarioId, UsuarioRequest datos, Long adminId, String rol) {
        bloquearAdministradores();
        Usuario cuenta = cuentaBloqueada(usuarioId);
        Contacto contacto = validarContacto(datos.nombre(), datos.correo(), datos.telefono());
        if (contacto.correo() != null && usuarioRepo.findByEmail(contacto.correo())
                .filter(otra -> !otra.getId().equals(usuarioId)).isPresent()) {
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo");
        }
        if (contacto.telefono() != null && usuarioRepo.findByTelefono(contacto.telefono())
                .filter(otra -> !otra.getId().equals(usuarioId)).isPresent()) {
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese teléfono");
        }

        Set<String> antes = cuenta.getRoles().stream().map(Role::getNombre).collect(Collectors.toSet());
        Set<String> despues = datos.roles();
        List<Role> nuevos = despues.stream().filter(r -> !antes.contains(r)).sorted().map(this::buscarRol).toList();
        List<String> perdidos = antes.stream().filter(r -> !despues.contains(r)).sorted().toList();
        if (antes.contains("ROLE_APODERADO") != despues.contains("ROLE_APODERADO")) {
            throw error(HttpStatus.BAD_REQUEST, "El rol de apoderado no se da ni se quita aquí");
        }
        Unidad unidad = null;
        if (conRolDeUnidad(despues)) {
            if (datos.unidadId() == null) {
                throw error(HttpStatus.BAD_REQUEST, "Los roles de unidad necesitan una unidad");
            }
            unidad = buscarUnidad(datos.unidadId());
        }
        if (perdidos.contains("ROLE_ADMIN")) {
            exigirOtroAdministrador(cuenta);
        }

        boolean otroNombre = !contacto.nombre().equals(cuenta.getNombre());
        boolean otroCorreo = distintos(contacto.correo(), cuenta.getEmail());
        boolean otroTelefono = !Objects.equals(contacto.telefono(), cuenta.getTelefono());
        boolean otraUnidad = !Objects.equals(unidad, cuenta.getUnidad());

        if (!nuevos.isEmpty()) {
            fijarUltimoRol(cuenta);
        }
        cuenta.getRoles().removeIf(r -> perdidos.contains(r.getNombre()));
        cuenta.getRoles().addAll(nuevos);
        if (!despues.contains(cuenta.getUltimoRol())) {
            cuenta.setUltimoRol(null);
        }
        cuenta.setNombre(contacto.nombre());
        cuenta.setEmail(contacto.correo());
        cuenta.setTelefono(contacto.telefono());
        cuenta.setUnidad(unidad);
        // Pudieron llegarle a otra persona
        if (otroCorreo || otroTelefono) {
            enlaceService.anular(cuenta);
        }
        guardar(cuenta);

        List<String> cambios = new ArrayList<>();
        if (otroNombre) {
            cambios.add("cambia nombre");
        }
        if (otroCorreo) {
            cambios.add("cambia correo");
        }
        if (otroTelefono) {
            cambios.add("cambia teléfono");
        }
        if (otraUnidad) {
            cambios.add(unidad == null ? "queda sin unidad" : "pasa a la unidad " + unidad.getId());
        }
        nuevos.forEach(r -> cambios.add("agrega " + r.getNombre()));
        perdidos.forEach(r -> cambios.add("quita " + r));
        if (!cambios.isEmpty()) {
            registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "EDITAR_USUARIO",
                    "usuario " + usuarioId + ": " + String.join(", ", cambios));
        }
        return new CuentaEditada(UsuarioResponse.de(cuenta), otraUnidad || !perdidos.isEmpty());
    }

    // Devuelve si estaba activa
    @Transactional
    public boolean desactivar(Long usuarioId, Long adminId, String rol) {
        bloquearAdministradores();
        Usuario cuenta = cuentaBloqueada(usuarioId);
        if (!cuenta.isActivo()) {
            return false;
        }
        if (cuenta.getRoles().stream().anyMatch(r -> r.getNombre().equals("ROLE_ADMIN"))) {
            exigirOtroAdministrador(cuenta);
        }
        cuenta.setActivo(false);
        enlaceService.anular(cuenta);
        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "DESACTIVAR_CUENTA",
                "usuario " + usuarioId);
        return true;
    }

    @Transactional
    public void activar(Long usuarioId, Long adminId, String rol) {
        Usuario cuenta = cuentaBloqueada(usuarioId);
        if (cuenta.isActivo()) {
            return;
        }
        cuenta.setActivo(true);
        registroService.registrar(usuarioRepo.getReferenceById(adminId), rol, "ACTIVAR_CUENTA",
                "usuario " + usuarioId);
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
        fijarUltimoRol(cuenta);
        cuenta.getRoles().add(nuevo);
        registroService.registrar(operador, rol, "AGREGAR_ROL",
                "usuario " + cuenta.getId() + ", rol " + nuevo.getNombre());
    }

    // Sin último rol se entra con el primero por orden alfabético, y uno nuevo podría pasar adelante
    private void fijarUltimoRol(Usuario cuenta) {
        if (cuenta.getUltimoRol() == null) {
            cuenta.setUltimoRol(cuenta.getRoles().stream().map(Role::getNombre).sorted().findFirst().orElse(null));
        }
    }

    private void bloquearAdministradores() {
        roleRepo.findConBloqueoByNombre("ROLE_ADMIN").orElseThrow();
    }

    // Se llama con los administradores bloqueados
    private void exigirOtroAdministrador(Usuario cuenta) {
        if (cuenta.isActivo()
                && !usuarioRepo.existsByRolesNombreAndActivoTrueAndIdNot("ROLE_ADMIN", cuenta.getId())) {
            throw error(HttpStatus.CONFLICT, "Es el único administrador activo");
        }
    }

    private Role buscarRol(String nombre) {
        return roleRepo.findByNombre(nombre)
                .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "Hay un rol que no existe"));
    }

    private Unidad buscarUnidad(Long id) {
        return unidadRepo.findById(id).orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "La unidad no existe"));
    }

    private static boolean conRolDeUnidad(Set<String> roles) {
        return roles.stream().anyMatch(r -> r.endsWith("_UNIDAD"));
    }

    static boolean distintos(String uno, String otro) {
        return uno == null ? otro != null : !uno.equalsIgnoreCase(otro);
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
            guardar(nueva);
            registroService.registrar(operador, rol, "CREAR_USUARIO",
                    "usuario " + nueva.getId() + " con roles [ROLE_APODERADO]");
            return new CuentaApoderado(nueva, true);
        }

        // La familia cambia su propio celular o correo: podría haber puesto el de otra persona
        if (!mismaPersona(contacto.nombre(), cuenta.getNombre())) {
            throw error(HttpStatus.CONFLICT, "Ese celular o correo ya lo usa otra persona. "
                    + "Revísalo con la familia o pídele ayuda al administrador");
        }
        if (!cuenta.isActivo()) {
            throw error(HttpStatus.BAD_REQUEST, "La cuenta del apoderado está inactiva");
        }
        if (cuenta.getRoles().stream().noneMatch(r -> r.getNombre().equals("ROLE_APODERADO"))) {
            agregarRol(cuenta, apoderado, operador, rol);
        }
        return new CuentaApoderado(cuenta, false);
    }

    // Dos palabras iguales bastan: una misma persona puede escribir uno o dos nombres y apellidos
    private static boolean mismaPersona(String uno, String otro) {
        Set<String> palabras = palabras(uno);
        palabras.retainAll(palabras(otro));
        return palabras.size() >= 2;
    }

    // "de la" se repite en apellidos de personas distintas
    private static Set<String> palabras(String nombre) {
        return Arrays.stream(BeneficiarioService.comparable(nombre).split(" "))
                .filter(p -> !Set.of("de", "del", "la", "las", "los", "y").contains(p))
                .collect(Collectors.toSet());
    }

    @Transactional
    public EnlaceResponse enlazar(Usuario usuario, Long operadorId, String rol) {
        String enlace = enlaceService.crear(usuario);
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "GENERAR_ENLACE",
                "usuario " + usuario.getId());
        return new EnlaceResponse(enlace, whatsapp(usuario, "Hola " + usuario.getNombre()
                + ", crea tu contraseña de Alborada con este enlace (dura 48 horas y sirve una sola vez): " + enlace));
    }

    // El primer enlace de un apoderado: el mensaje de WhatsApp dice además a quién se inscribió
    @Transactional
    public EnlaceResponse enlazarInscripcion(Usuario apoderado, String beneficiario, String unidad,
                                             Long operadorId, String rol) {
        String enlace = enlazar(apoderado, operadorId, rol).enlace();
        String primerNombre = apoderado.getNombre().strip().split("(?U)\\s+")[0];
        return new EnlaceResponse(enlace, whatsapp(apoderado, "Hola " + primerNombre + ". Inscribimos a "
                + beneficiario + " en " + unidad + " del grupo Alborada. Entra aquí para crear tu contraseña y "
                + "completar sus datos (el enlace dura 48 horas y sirve una sola vez): " + enlace));
    }

    Contacto validarContacto(String nombre, String correo, String telefono) {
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

    private void guardar(Usuario usuario) {
        try {
            usuarioRepo.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            // Otra cuenta ganó el mismo correo o teléfono al mismo tiempo
            throw error(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo o teléfono");
        }
    }

    private String whatsapp(Usuario usuario, String mensaje) {
        if (usuario.getTelefono() == null) {
            return null;
        }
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
