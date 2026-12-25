package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.CampamentoService;
import com.test.alboradaproject.services.PagoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/campamentos")
public class CampamentoController {

    @Autowired
    private CampamentoService campamentoService;

    @Autowired
    private PagoService pagoService;

    @GetMapping
    public List<CampamentoResumen> listar() {
        return campamentoService.listar();
    }

    @GetMapping("/posibles")
    public PosiblesResponse posibles() {
        return campamentoService.posibles();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CampamentoResponse crear(@Valid @RequestBody CampamentoRequest datos,
                                    @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return campamentoService.crear(datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/{id}")
    public CampamentoResponse ver(@PathVariable Long id) {
        return campamentoService.ver(id);
    }

    @PutMapping("/{id}")
    public CampamentoResponse editar(@PathVariable Long id, @Valid @RequestBody CampamentoRequest datos,
                                     @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return campamentoService.editar(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest datos,
                       @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        campamentoService.anular(id, datos.motivo(), sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/{id}/abonos")
    @ResponseStatus(HttpStatus.CREATED)
    public PagoResponse abonar(@PathVariable Long id, @Valid @RequestBody AbonoRequest datos,
                               @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return pagoService.abonar(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/{id}/desglose")
    public DesgloseResponse desglose(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion,
                                     Authentication auth) {
        return campamentoService.desglose(id, sesion.id(), Sesion.rol(auth));
    }
}
