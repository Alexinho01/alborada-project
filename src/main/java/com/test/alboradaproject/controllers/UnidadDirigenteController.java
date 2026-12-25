package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.AsistenciaService;
import com.test.alboradaproject.services.ListaService;
import com.test.alboradaproject.services.PatrullaService;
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

// Lista, patrullas y asistencia de una unidad
@RestController
@RequestMapping("/api")
public class UnidadDirigenteController {

    @Autowired
    private ListaService listaService;

    @Autowired
    private PatrullaService patrullaService;

    @Autowired
    private AsistenciaService asistenciaService;

    @GetMapping("/unidad/dirigentes")
    public List<DirigenteUnidadResponse> dirigentes(@AuthenticationPrincipal Sesion sesion) {
        return listaService.dirigentes(sesion.id());
    }

    @GetMapping("/lista")
    public ListaResponse lista(@RequestParam(required = false) Long unidadId,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return listaService.lista(unidadId, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/beneficiarios/{id}/progresion")
    public void progresion(@PathVariable Long id, @Valid @RequestBody ProgresionRequest datos,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        listaService.progresion(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/beneficiarios/{id}/contacto")
    public void contacto(@PathVariable Long id, @RequestBody ContactoRequest datos,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        listaService.contacto(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/patrullas")
    public List<PatrullaResponse> patrullas(@RequestParam(required = false) Long unidadId,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return patrullaService.listar(unidadId, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/patrullas")
    @ResponseStatus(HttpStatus.CREATED)
    public PatrullaResponse crearPatrulla(@Valid @RequestBody PatrullaRequest datos,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return patrullaService.crear(datos, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/patrullas/{id}")
    public void corregirPatrulla(@PathVariable Long id, @Valid @RequestBody PatrullaRequest datos,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        patrullaService.corregir(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @DeleteMapping("/patrullas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarPatrulla(@PathVariable Long id,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        patrullaService.quitar(id, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/asistencia")
    public AsistenciaResponse asistencia(@RequestParam(required = false) Long unidadId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate hasta,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return asistenciaService.ver(unidadId, desde, hasta, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/asistencia/{fecha}")
    public void pasarLista(@PathVariable @DateTimeFormat(iso = ISO.DATE) LocalDate fecha, @Valid @RequestBody AsistenciaRequest datos,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        asistenciaService.guardar(fecha, datos, sesion.id(), Sesion.rol(auth));
    }
}
