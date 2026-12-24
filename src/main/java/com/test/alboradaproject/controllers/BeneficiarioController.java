package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.ApoderadoResponse;
import com.test.alboradaproject.dto.BeneficiarioResponse;
import com.test.alboradaproject.dto.EnlaceResponse;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.ApoderadoService;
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

    @Autowired
    private ApoderadoService apoderadoService;

    @PostMapping("/inscribir")
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficiarioResponse inscribir(@Valid @RequestBody InscripcionRequest datos,
                                          @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return beneficiarioService.inscribirNuevo(datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/{id}/apoderados")
    @ResponseStatus(HttpStatus.CREATED)
    public ApoderadoResponse agregarApoderado(@PathVariable Long id, @Valid @RequestBody ApoderadoRequest datos,
                                              @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return apoderadoService.agregar(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @DeleteMapping("/{id}/apoderados/{apoderadoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarApoderado(@PathVariable Long id, @PathVariable Long apoderadoId,
                                @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        apoderadoService.quitar(id, apoderadoId, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/{id}/apoderados/{apoderadoId}/enlace")
    public EnlaceResponse enlaceApoderado(@PathVariable Long id, @PathVariable Long apoderadoId,
                                          @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return apoderadoService.enlace(id, apoderadoId, sesion.id(), Sesion.rol(auth));
    }
}
