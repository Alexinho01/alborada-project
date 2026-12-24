package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.RegistroResponse;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.RegistroService;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/registro-cambios")
public class RegistroCambioController {

    @Autowired
    private RegistroService registroService;

    @GetMapping
    public List<RegistroResponse> listar(@RequestParam(defaultValue = "0") @Min(0) int pagina,
                                         @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return registroService.listar(pagina, sesion.id(), Sesion.rol(auth));
    }
}
