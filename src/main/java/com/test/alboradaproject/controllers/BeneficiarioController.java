package com.test.alboradaproject.controllers;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/beneficiarios")
public class BeneficiarioController {

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private UsuarioRepository usuarioRepo; // Temporal para simular el login

    @PostMapping("/inscribir")
    public ResponseEntity<?> inscribir(
            @RequestBody Beneficiario beneficiario,
            @RequestParam Long unidadId,
            @RequestParam Long apoderadoId,
            @RequestParam Long operadorId) {

        try {
            // verifica si un dirigente hace la accion
            Usuario operador = usuarioRepo.findById(operadorId)
                    .orElseThrow(() -> new RuntimeException("Operador no encontrado"));

            Beneficiario nuevo = beneficiarioService.inscribirNuevo(beneficiario, unidadId, apoderadoId, operador);

            return ResponseEntity.ok(nuevo);

        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}