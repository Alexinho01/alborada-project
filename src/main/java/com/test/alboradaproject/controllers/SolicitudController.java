package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.SolicitudService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/solicitudes")
public class SolicitudController {

    @Autowired
    private SolicitudService solicitudService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitudResponse pedir(@RequestBody SolicitudRequest datos,
                                   @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return solicitudService.pedir(datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/unidad")
    public List<SolicitudResponse> deMiUnidad(@AuthenticationPrincipal Sesion sesion) {
        return solicitudService.deMiUnidad(sesion.id());
    }

    @GetMapping
    public List<SolicitudResponse> todas() {
        return solicitudService.todas();
    }

    @PutMapping("/{id}/respuesta")
    public SolicitudResponse responder(@PathVariable Long id, @Valid @RequestBody RevisionRequest datos,
                                       @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return solicitudService.responder(id, datos, sesion.id(), Sesion.rol(auth));
    }
}
