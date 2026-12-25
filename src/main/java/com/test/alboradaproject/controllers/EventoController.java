package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.EventoRequest;
import com.test.alboradaproject.dto.EventoResponse;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.EventoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/eventos")
public class EventoController {

    @Autowired
    private EventoService eventoService;

    @GetMapping
    public List<EventoResponse> listar(@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate hasta,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return eventoService.listar(desde, hasta, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventoResponse crear(@Valid @RequestBody EventoRequest datos,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return eventoService.crear(datos, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/{id}")
    public EventoResponse corregir(@PathVariable Long id, @Valid @RequestBody EventoRequest datos,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return eventoService.corregir(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitar(@PathVariable Long id,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        eventoService.quitar(id, sesion.id(), Sesion.rol(auth));
    }
}
