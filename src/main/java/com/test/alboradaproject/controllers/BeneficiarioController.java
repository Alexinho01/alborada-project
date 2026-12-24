package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.BeneficiarioResponse;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.BeneficiarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/beneficiarios")
public class BeneficiarioController {

    @Autowired
    private BeneficiarioService beneficiarioService;

    @PostMapping("/inscribir")
    public BeneficiarioResponse inscribir(
            @RequestBody InscripcionRequest datos,
            @RequestParam Long unidadId,
            @RequestParam Long apoderadoId,
            @AuthenticationPrincipal Sesion sesion,
            Authentication auth) {

        return BeneficiarioResponse.de(beneficiarioService.inscribirNuevo(
                datos, unidadId, apoderadoId, sesion.id(), Sesion.rol(auth)));
    }
}
