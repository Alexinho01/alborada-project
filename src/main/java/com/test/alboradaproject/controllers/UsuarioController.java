package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.SesionService;
import com.test.alboradaproject.services.CorreoService;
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

    @Autowired
    private CorreoService correoService;

    @Autowired
    private SesionService sesionService;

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

    @PutMapping("/{id}")
    public UsuarioResponse editar(@PathVariable Long id, @Valid @RequestBody UsuarioRequest datos,
                                  @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        UsuarioService.CuentaEditada editada = usuarioService.editar(id, datos, sesion.id(), Sesion.rol(auth));
        if (editada.cerrarSesiones()) {
            sesionService.cerrarSesiones(id);
        }
        return editada.cuenta();
    }

    @PutMapping("/{id}/activa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activar(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        usuarioService.activar(id, sesion.id(), Sesion.rol(auth));
    }

    @DeleteMapping("/{id}/activa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactivar(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        if (usuarioService.desactivar(id, sesion.id(), Sesion.rol(auth))) {
            sesionService.cerrarSesiones(id);
        }
    }

    @PutMapping("/{id}/comite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void darComite(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        usuarioService.darComite(id, sesion.id(), Sesion.rol(auth));
    }

    @DeleteMapping("/{id}/comite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarComite(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        if (usuarioService.quitarComite(id, sesion.id(), Sesion.rol(auth))) {
            sesionService.cerrarSesiones(id);
        }
    }

    @PostMapping("/{id}/enlace")
    public EnlaceResponse crearEnlace(@PathVariable Long id,
                                      @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        EnlaceResponse enlace = usuarioService.crearEnlace(id, sesion.id(), Sesion.rol(auth));
        // La transacción ya terminó: el correo sale sin nada bloqueado
        return enlace.conCorreo(correoService.enviarEnlace(id, enlace.enlace()));
    }
}
