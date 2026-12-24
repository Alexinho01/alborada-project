package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    @GetMapping
    public List<UsuarioResponse> listar(@AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return usuarioService.listar(sesion.id(), Sesion.rol(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crear(@Valid @RequestBody UsuarioRequest datos,
                                 @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return usuarioService.crear(datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/{id}/enlace")
    public EnlaceResponse crearEnlace(@PathVariable Long id,
                                      @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return usuarioService.crearEnlace(id, sesion.id(), Sesion.rol(auth));
    }
}
