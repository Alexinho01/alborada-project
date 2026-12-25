package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoResponse;
import com.test.alboradaproject.dto.BeneficiarioResponse;
import com.test.alboradaproject.dto.CorreccionRequest;
import com.test.alboradaproject.dto.EnlaceResponse;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.repositories.ValorRepository;
import com.test.alboradaproject.services.UsuarioService.CuentaApoderado;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class BeneficiarioService {

    @Autowired
    private Clock reloj;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private ValorRepository valorRepo;

    @Autowired
    private CobroService cobroService;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private UsuarioService usuarioService;

    @Transactional
    public BeneficiarioResponse inscribirNuevo(InscripcionRequest datos, Long operadorId, String rol) {
        // Antes de bloquear la cuenta del apoderado: este candado va siempre primero
        valorRepo.bloquearValores();

        Long unidadId = datos.unidadId();
        // Antes de buscar cuentas: sin permiso no se puede saber quién tiene una
        if (!puedeInscribir(operadorId, rol, unidadId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para inscribir en esta unidad");
        }
        if (unidadId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La unidad es obligatoria");
        }
        exigirNombreCompleto(datos.nombre(), "del beneficiario");
        if (datos.apoderado() != null) {
            exigirNombreCompleto(datos.apoderado().nombre(), "del apoderado");
        }

        Unidad unidad = unidadRepo.findById(unidadId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La unidad no existe"));
        CuentaApoderado cuenta = usuarioService.cuentaApoderado(datos.apoderado(), operadorId, rol);
        Usuario apoderado = cuenta.usuario();
        // Sin RUT, un doble clic inscribiría y cobraría dos veces
        String nombre = comparable(datos.nombre());
        if (beneficiarioRepo.nombresDeApoderado(apoderado.getId()).stream()
                .anyMatch(otro -> comparable(otro).equals(nombre))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ese beneficiario ya está inscrito con ese apoderado");
        }

        Beneficiario beneficiario = new Beneficiario();
        beneficiario.setNombre(datos.nombre().trim());
        beneficiario.setUnidad(unidad);
        beneficiario.getApoderados().add(apoderado);

        Beneficiario guardado = guardar(beneficiario);

        cobroService.cobrarInscripcion(guardado.getId());

        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "INSCRIBIR_BENEFICIARIO",
                "beneficiario " + guardado.getId() + ", unidad " + unidadId + ", apoderado " + apoderado.getId());

        EnlaceResponse enlace = cuenta.nueva()
                ? usuarioService.enlazarInscripcion(apoderado, guardado.getNombre(), unidad.getNombre(), operadorId, rol)
                : new EnlaceResponse(null, null);
        return BeneficiarioResponse.de(guardado, ApoderadoResponse.de(apoderado, cuenta.nueva(), enlace));
    }

    // La unidad no se cambia aquí. Vale también para un inactivo
    @Transactional
    public void corregir(Long id, CorreccionRequest datos, Long operadorId, String rol) {
        Long unidadId = beneficiarioRepo.unidadDe(id).orElse(null);
        // Los mismos que inscriben en esa unidad
        if (!puedeInscribir(operadorId, rol, unidadId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso sobre este beneficiario");
        }
        Beneficiario beneficiario = beneficiarioRepo.findConBloqueoById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El beneficiario no existe"));
        String rut = revisarDatos(datos, beneficiario);
        String nombre = datos.nombre().trim();
        String direccion = datos.direccion() == null || datos.direccion().isBlank() ? null : datos.direccion();

        List<String> cambios = new ArrayList<>();
        if (!nombre.equals(beneficiario.getNombre())) {
            cambios.add("nombre");
        }
        if (!Objects.equals(rut, beneficiario.getRut())) {
            if (beneficiarioRepo.existsByRut(rut)) {
                throw rutRepetido();
            }
            cambios.add("RUT");
        }
        if (!Objects.equals(datos.fechaNacimiento(), beneficiario.getFechaNacimiento())) {
            cambios.add("fecha de nacimiento");
        }
        if (!Objects.toString(direccion, "").equals(Objects.toString(beneficiario.getDireccion(), ""))) {
            cambios.add("dirección");
        }
        if (cambios.isEmpty()) {
            return;
        }
        beneficiario.setNombre(nombre);
        beneficiario.setRut(rut);
        beneficiario.setFechaNacimiento(datos.fechaNacimiento());
        beneficiario.setDireccion(direccion);
        guardar(beneficiario);
        // Qué cambió, nunca los valores
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "EDITAR_BENEFICIARIO",
                "beneficiario " + id + ": " + String.join(", ", cambios));
    }

    private void exigirNombreCompleto(String nombre, String deQuien) {
        if (nombre == null || nombre.strip().split("(?U)\\s+").length < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe el nombre y el apellido " + deQuien);
        }
        if (nombre.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre no puede pasar de 255 caracteres");
        }
    }

    // Sin mayúsculas, tildes ni espacios de más; la ñ sigue siendo otra letra
    private String comparable(String nombre) {
        return Normalizer.normalize(nombre, Normalizer.Form.NFD)
                .replaceAll("[\\u0300\\u0301\\u0308]", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("(?U)\\s+", " ")
                .strip();
    }

    // El RUT y la fecha pueden venir vacíos solo si todavía no se han guardado. Devuelve el RUT normalizado
    private String revisarDatos(CorreccionRequest datos, Beneficiario actual) {
        boolean sinRut = datos.rut() == null || datos.rut().isBlank();
        if (!textoValido(datos.nombre()) || (sinRut ? actual.getRut() != null : !textoValido(datos.rut()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El nombre y el RUT son obligatorios, de hasta 255 caracteres");
        }
        if (datos.direccion() != null && datos.direccion().length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La dirección no puede pasar de 255 caracteres");
        }
        LocalDate nacimiento = datos.fechaNacimiento();
        if (nacimiento == null && actual.getFechaNacimiento() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha de nacimiento es obligatoria");
        }
        if (nacimiento != null && nacimiento.isAfter(LocalDate.now(reloj))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha de nacimiento no puede ser futura");
        }
        if (sinRut) {
            return null;
        }
        String rut = normalizarRut(datos.rut());
        if (rut == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El RUT no es válido");
        }
        return rut;
    }

    private Beneficiario guardar(Beneficiario beneficiario) {
        try {
            return beneficiarioRepo.saveAndFlush(beneficiario);
        } catch (DataIntegrityViolationException e) {
            // Otro cambio simultáneo ganó con el mismo RUT. La base nombra la columna: "(rut)"
            if (e.getMostSpecificCause().getMessage().contains("(rut)")) {
                throw rutRepetido();
            }
            throw e;
        }
    }

    // Devuelve 12345678-5, o null si el formato o el dígito verificador (módulo 11) no calzan
    private String normalizarRut(String rut) {
        String limpio = rut.replaceAll("[.\\s-]", "").toUpperCase(Locale.ROOT);
        if (!limpio.matches("0*[1-9][0-9]{6,7}[0-9K]")) {
            return null;
        }
        String cuerpo = limpio.substring(0, limpio.length() - 1).replaceFirst("^0+", "");
        int suma = 0;
        for (int i = 0; i < cuerpo.length(); i++) {
            // Desde la derecha los factores van de 2 a 7 y se repiten
            suma += (cuerpo.charAt(cuerpo.length() - 1 - i) - '0') * (i % 6 + 2);
        }
        // La posición es el resto de dividir por 11
        char digito = "0K987654321".charAt(suma % 11);
        return limpio.charAt(limpio.length() - 1) == digito ? cuerpo + "-" + digito : null;
    }

    private ResponseStatusException rutRepetido() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay un beneficiario con ese RUT");
    }

    private boolean textoValido(String texto) {
        return texto != null && !texto.isBlank() && texto.length() <= 255;
    }

    private boolean puedeInscribir(Long operadorId, String rol, Long unidadId) {
        if (rol.equals("ROLE_ADMIN") || rol.equals("ROLE_RESPONSABLE_GRUPO") || rol.equals("ROLE_ASISTENTE_GRUPO")) {
            return true;
        }
        if (rol.equals("ROLE_RESPONSABLE_UNIDAD") || rol.equals("ROLE_ASISTENTE_UNIDAD")) {
            Unidad propia = usuarioRepo.findById(operadorId).orElseThrow().getUnidad();
            return propia != null && propia.getId().equals(unidadId);
        }
        return false;
    }
    //recordar agregar deuda interna de unidad (campamento o actividades internas)

}
