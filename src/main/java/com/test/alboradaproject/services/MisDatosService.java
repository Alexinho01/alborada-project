package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.CorreccionRequest;
import com.test.alboradaproject.dto.MisDatosRequest;
import com.test.alboradaproject.dto.MisDatosResponse;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// Los datos que escribe la propia familia (HU051). El apoderado es siempre el de la sesión
@Service
@Transactional(readOnly = true)
public class MisDatosService {

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private SesionService sesionService;

    @Autowired
    private EnlaceService enlaceService;

    @Autowired
    private RegistroService registroService;

    // Lo obligatorio de un beneficiario; UsuarioRepository.faltanDatos pide lo mismo
    public static boolean completo(String nombre, String rut, LocalDate nacimiento, String nacionalidad,
                                   String genero) {
        return nombre.strip().contains(" ") && rut != null && nacimiento != null && nacionalidad != null
                && genero != null;
    }

    public MisDatosResponse ver(Long usuarioId) {
        Usuario u = usuarioRepo.findById(usuarioId).orElseThrow();
        return new MisDatosResponse(u.getNombre(), u.getRut(), u.getEmail(), u.getTelefono(),
                beneficiarioRepo.findByApoderadosIdAndActivoTrueOrderById(usuarioId).stream()
                        .map(b -> new MisDatosResponse.Hijo(b.getId(), b.getNombre(), b.getRut(),
                                b.getFechaNacimiento(), b.getNacionalidad(), b.getGenero(), b.getNombreSocial(),
                                b.getDireccion(), completo(b.getNombre(), b.getRut(), b.getFechaNacimiento(),
                                b.getNacionalidad(), b.getGenero())))
                        .toList());
    }

    // Todo o nada. Devuelve false, sin guardar nada más que el intento, si la contraseña no es la correcta:
    // un error desharía también la cuenta de intentos
    @Transactional
    public boolean guardar(Long usuarioId, MisDatosRequest datos, String rol) {
        List<MisDatosRequest.Hijo> hijos = datos.beneficiarios() == null ? List.of() : datos.beneficiarios();
        Set<Long> ids = new HashSet<>();
        if (!hijos.stream().allMatch(h -> ids.add(h.id()))) {
            throw error(HttpStatus.BAD_REQUEST, "Hay un beneficiario repetido");
        }
        if (!new HashSet<>(beneficiarioRepo.idsDeApoderado(usuarioId)).containsAll(ids)) {
            throw sinPermiso();
        }
        // Mismo orden que apoderados y pagos: primero los beneficiarios, después la cuenta
        List<Beneficiario> bloqueados = beneficiarioRepo.findConBloqueoByIdInOrderById(List.copyOf(ids));
        if (bloqueados.stream().anyMatch(b -> !b.isActivo()
                || b.getApoderados().stream().noneMatch(a -> a.getId().equals(usuarioId)))) {
            throw sinPermiso();
        }
        Usuario cuenta = usuarioRepo.findConBloqueoById(usuarioId).orElseThrow();

        BeneficiarioService.exigirNombreCompleto(datos.nombre(), "del apoderado");
        UsuarioService.Contacto contacto = usuarioService.validarContacto(datos.nombre(), datos.correo(),
                datos.telefono());
        if (vacio(datos.rut())) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre y el RUT son obligatorios, de hasta 255 caracteres");
        }
        String rut = BeneficiarioService.normalizarRut(datos.rut());
        if (rut == null) {
            throw error(HttpStatus.BAD_REQUEST, "El RUT no es válido");
        }

        boolean otroCorreo = UsuarioService.distintos(contacto.correo(), cuenta.getEmail());
        boolean otroTelefono = !Objects.equals(contacto.telefono(), cuenta.getTelefono());
        // Antes de modificar nada
        if (otroCorreo || otroTelefono) {
            if (vacio(datos.contrasena())) {
                throw error(HttpStatus.BAD_REQUEST, "Escribe tu contraseña para cambiar tu celular o tu correo");
            }
            if (!sesionService.contrasenaCorrecta(cuenta, datos.contrasena())) {
                return false;
            }
        }

        for (Beneficiario b : bloqueados) {
            guardarHijo(b, hijos.stream().filter(h -> h.id().equals(b.getId())).findFirst().orElseThrow(),
                    cuenta, rol);
        }
        guardarCuenta(cuenta, contacto, rut, otroCorreo, otroTelefono, rol);
        return true;
    }

    private void guardarCuenta(Usuario cuenta, UsuarioService.Contacto contacto, String rut, boolean otroCorreo,
                               boolean otroTelefono, String rol) {
        if (contacto.correo() != null && usuarioRepo.findByEmail(contacto.correo())
                .filter(otra -> !otra.getId().equals(cuenta.getId())).isPresent()
                || contacto.telefono() != null && usuarioRepo.findByTelefono(contacto.telefono())
                .filter(otra -> !otra.getId().equals(cuenta.getId())).isPresent()) {
            throw contactoEnUso();
        }
        String nombre = conEspaciosSimples(contacto.nombre());
        List<String> cambios = new ArrayList<>();
        anotar(cambios, "cambia nombre", nombre, cuenta.getNombre());
        anotar(cambios, "cambia RUT", rut, cuenta.getRut());
        if (otroCorreo) {
            cambios.add("cambia correo");
        }
        if (otroTelefono) {
            cambios.add("cambia teléfono");
        }
        if (cambios.isEmpty()) {
            return;
        }
        cuenta.setNombre(nombre);
        cuenta.setRut(rut);
        cuenta.setEmail(contacto.correo());
        cuenta.setTelefono(contacto.telefono());
        // Como cuando lo corrige el administrador: pudieron llegarle a otra persona
        if (otroCorreo || otroTelefono) {
            enlaceService.anular(cuenta);
        }
        try {
            usuarioRepo.saveAndFlush(cuenta);
        } catch (DataIntegrityViolationException e) {
            String causa = e.getMostSpecificCause().getMessage();
            if (causa.contains("(email)") || causa.contains("(telefono)")) {
                throw contactoEnUso();
            }
            throw e;
        }
        registroService.registrar(cuenta, rol, "EDITAR_MIS_DATOS",
                "usuario " + cuenta.getId() + ": " + String.join(", ", cambios));
    }

    private void guardarHijo(Beneficiario b, MisDatosRequest.Hijo datos, Usuario quien, String rol) {
        BeneficiarioService.exigirNombreCompleto(datos.nombre(), "del beneficiario");
        if (vacio(datos.rut())) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre y el RUT son obligatorios, de hasta 255 caracteres");
        }
        if (datos.fechaNacimiento() == null) {
            throw error(HttpStatus.BAD_REQUEST, "La fecha de nacimiento es obligatoria");
        }
        String rut = beneficiarioService.revisarDatos(new CorreccionRequest(datos.nombre(), datos.rut(),
                datos.fechaNacimiento(), datos.direccion()), b);
        if (vacio(datos.nacionalidad()) || datos.nacionalidad().length() > 255
                || vacio(datos.genero()) || datos.genero().length() > 255) {
            throw error(HttpStatus.BAD_REQUEST,
                    "La nacionalidad y el género son obligatorios, de hasta 255 caracteres");
        }
        if (datos.nombreSocial() != null && datos.nombreSocial().length() > 255) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre social no puede pasar de 255 caracteres");
        }
        String nombre = conEspaciosSimples(datos.nombre());
        String nacionalidad = datos.nacionalidad().strip();
        String genero = datos.genero().strip();
        String nombreSocial = opcional(datos.nombreSocial());
        String direccion = opcional(datos.direccion());

        List<String> cambios = new ArrayList<>();
        anotar(cambios, "nombre", nombre, b.getNombre());
        anotar(cambios, "RUT", rut, b.getRut());
        anotar(cambios, "fecha de nacimiento", datos.fechaNacimiento(), b.getFechaNacimiento());
        anotar(cambios, "nacionalidad", nacionalidad, b.getNacionalidad());
        anotar(cambios, "género", genero, b.getGenero());
        anotar(cambios, "nombre social", nombreSocial, b.getNombreSocial());
        anotar(cambios, "dirección", direccion, b.getDireccion());
        if (cambios.isEmpty()) {
            return;
        }
        String repetido = "El RUT de " + nombre + " ya está inscrito. Revísalo o pídele ayuda a su dirigente";
        if (!rut.equals(b.getRut()) && beneficiarioRepo.existsByRut(rut)) {
            throw error(HttpStatus.CONFLICT, repetido);
        }
        b.setNombre(nombre);
        b.setRut(rut);
        b.setFechaNacimiento(datos.fechaNacimiento());
        b.setNacionalidad(nacionalidad);
        b.setGenero(genero);
        b.setNombreSocial(nombreSocial);
        b.setDireccion(direccion);
        try {
            beneficiarioRepo.saveAndFlush(b);
        } catch (DataIntegrityViolationException e) {
            // Otro lo guardó al mismo tiempo. La base nombra la columna: "(rut)"
            if (e.getMostSpecificCause().getMessage().contains("(rut)")) {
                throw error(HttpStatus.CONFLICT, repetido);
            }
            throw e;
        }
        // Qué cambió, nunca los valores
        registroService.registrar(quien, rol, "EDITAR_BENEFICIARIO",
                "beneficiario " + b.getId() + ": " + String.join(", ", cambios));
    }

    private void anotar(List<String> cambios, String que, Object nuevo, Object anterior) {
        if (!Objects.equals(nuevo, anterior)) {
            cambios.add(que);
        }
    }

    // Un nombre pegado puede traer espacios especiales, y UsuarioRepository.faltanDatos busca uno común
    private String conEspaciosSimples(String nombre) {
        return nombre.strip().replaceAll("(?U)\\s+", " ");
    }

    private String opcional(String texto) {
        return vacio(texto) ? null : texto.strip();
    }

    private boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private ResponseStatusException contactoEnUso() {
        return error(HttpStatus.CONFLICT,
                "No pudimos usar ese correo o ese celular. Revísalo o pídele ayuda al administrador");
    }

    private ResponseStatusException sinPermiso() {
        return error(HttpStatus.FORBIDDEN, "No tienes permiso sobre este beneficiario");
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
