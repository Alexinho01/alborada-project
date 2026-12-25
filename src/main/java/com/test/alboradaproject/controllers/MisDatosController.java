package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.MisDatosRequest;
import com.test.alboradaproject.dto.MisDatosResponse;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.MisDatosService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/mis-datos")
public class MisDatosController {

    @Autowired
    private MisDatosService misDatosService;

    @GetMapping
    public MisDatosResponse ver(@AuthenticationPrincipal Sesion sesion) {
        return misDatosService.ver(sesion.id());
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void guardar(@Valid @RequestBody MisDatosRequest datos,
                        @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        if (!misDatosService.guardar(sesion.id(), datos, Sesion.rol(auth))) {
            // Aquí, con el intento ya guardado. No es 401: el frontend cerraría la sesión
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña no es correcta");
        }
    }
}
