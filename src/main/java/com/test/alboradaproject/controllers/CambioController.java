package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.CambioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Receso, retiro, vuelta y cambio de unidad
@RestController
@RequestMapping("/api")
public class CambioController {

    @Autowired
    private CambioService cambioService;

    @GetMapping("/cambios")
    public List<CambioPendiente> pendientes(@AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return cambioService.pendientes(sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/beneficiarios/{id}/cambios")
    public CambiosResponse ver(@PathVariable Long id,
                               @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return cambioService.ver(id, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/beneficiarios/{id}/cambios")
    @ResponseStatus(HttpStatus.CREATED)
    public CambiosResponse.Pedido pedir(@PathVariable Long id, @Valid @RequestBody CambioRequest datos,
                                        @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return cambioService.pedir(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/cambios/{id}/respuesta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void responder(@PathVariable Long id, @Valid @RequestBody RespuestaCambioRequest datos,
                          @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        cambioService.responder(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/cambios/{id}/cancelar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelar(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        cambioService.cancelar(id, sesion.id(), Sesion.rol(auth));
    }
}
