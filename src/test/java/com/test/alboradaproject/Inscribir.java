package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.services.BeneficiarioService;

import java.time.LocalDate;

// Inscribe y completa lo que después llena la familia
final class Inscribir {

    static long completo(BeneficiarioService servicio, BeneficiarioRepository repo, String nombre, String rut,
                         String direccion, Long unidadId, ApoderadoRequest apoderado, Long adminId) {
        long id = servicio.inscribirNuevo(new InscripcionRequest(nombre + " Ficticio", unidadId, apoderado),
                adminId, "ROLE_ADMIN").id();
        Beneficiario b = repo.findById(id).orElseThrow();
        b.setNombre(nombre);
        b.setRut(rut);
        b.setFechaNacimiento(LocalDate.of(2015, 3, 2));
        b.setDireccion(direccion);
        repo.saveAndFlush(b);
        return id;
    }
}
