package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.BeneficiarioResponse;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.BeneficiarioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/beneficiarios")
public class BeneficiarioController {

    @Autowired
    private BeneficiarioService beneficiarioService;

    @PostMapping("/inscribir")
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficiarioResponse inscribir(@Valid @RequestBody InscripcionRequest datos,
                                          @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return beneficiarioService.inscribirNuevo(datos, sesion.id(), Sesion.rol(auth));
    }
}
