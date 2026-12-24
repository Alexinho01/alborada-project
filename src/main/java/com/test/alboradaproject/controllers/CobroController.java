package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.CobroService;
import com.test.alboradaproject.services.ValorService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CobroController {

    @Autowired
    private ValorService valorService;

    @Autowired
    private CobroService cobroService;

    @GetMapping("/valores")
    public List<ValorResponse> valores() {
        return valorService.listar();
    }

    @PostMapping("/valores")
    public ValorResponse guardarValor(@Valid @RequestBody ValorRequest datos,
                                      @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return valorService.guardar(datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/credenciales")
    @ResponseStatus(HttpStatus.CREATED)
    public void agregarCredencial(@Valid @RequestBody CredencialRequest datos,
                                  @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        cobroService.agregarCredencial(datos.usuarioId(), sesion.id(), Sesion.rol(auth));
    }
}
