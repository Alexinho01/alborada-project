package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;

import java.time.LocalDate;

// Deja a un apoderado y a sus beneficiarios sin datos pendientes, como después de la primera entrada.
// Solo llena lo que está vacío; a un nombre de una palabra le agrega apellido
final class Completar {

    // Para el ayudante de entrada de cada prueba: con otro correo o celular, o sin el rol, no hace nada
    static void alEntrar(UsuarioRepository usuarios, BeneficiarioRepository beneficiarios, String con) {
        (con.contains("@") ? usuarios.findByEmail(con) : usuarios.findByTelefono("+56" + con))
                .filter(u -> u.getRoles().stream().anyMatch(r -> r.getNombre().equals("ROLE_APODERADO")))
                .ifPresent(u -> apoderado(usuarios, beneficiarios, u));
    }

    static void apoderado(UsuarioRepository usuarios, BeneficiarioRepository beneficiarios, Usuario apoderado) {
        Usuario u = usuarios.findById(apoderado.getId()).orElseThrow();
        u.setNombre(conApellido(u.getNombre()));
        if (u.getRut() == null) {
            u.setRut("11111111-1");
        }
        usuarios.saveAndFlush(u);
        beneficiarios.findByApoderadosIdAndActivoTrueOrderById(u.getId()).forEach(b -> {
            b.setNombre(conApellido(b.getNombre()));
            if (b.getRut() == null) {
                b.setRut("sin-rut-" + b.getId());
            }
            if (b.getFechaNacimiento() == null) {
                b.setFechaNacimiento(LocalDate.of(2015, 3, 2));
            }
            b.setNacionalidad("chilena");
            b.setGenero("femenino");
            beneficiarios.saveAndFlush(b);
        });
    }

    private static String conApellido(String nombre) {
        return nombre.strip().contains(" ") ? nombre : nombre + " Completo";
    }
}
