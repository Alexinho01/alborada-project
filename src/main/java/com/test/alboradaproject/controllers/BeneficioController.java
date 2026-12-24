package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.BeneficioService;
import com.test.alboradaproject.services.SaldoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Beneficios y saldos
@RestController
@RequestMapping("/api")
public class BeneficioController {

    @Autowired
    private BeneficioService beneficioService;

    @Autowired
    private SaldoService saldoService;

    @GetMapping("/beneficios")
    public List<BeneficioResponse> listar(@RequestParam(defaultValue = "0") @Min(0) int pagina) {
        return beneficioService.listar(pagina);
    }

    @PostMapping("/beneficios")
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficioCreadoResponse crear(@Valid @RequestBody BeneficioRequest datos,
                                         @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return beneficioService.crear(datos, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/beneficios/{id}")
    public void editar(@PathVariable Long id, @Valid @RequestBody BeneficioEdicionRequest datos,
                       @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        beneficioService.editar(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/beneficios/{id}/anular")
    public void anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest datos,
                       @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        beneficioService.anular(id, datos.motivo(), sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/beneficios/{id}/ventas")
    public VentasResponse ventas(@PathVariable Long id) {
        return beneficioService.ventas(id);
    }

    @PostMapping("/beneficios/{id}/ventas")
    @ResponseStatus(HttpStatus.CREATED)
    public VentaResponse vender(@PathVariable Long id, @Valid @RequestBody VentaRequest datos,
                                @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return beneficioService.vender(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/beneficios/{id}/ventas/{beneficiarioId}/anular")
    public void anularVenta(@PathVariable Long id, @PathVariable Long beneficiarioId,
                            @Valid @RequestBody AnulacionRequest datos,
                            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        beneficioService.anularVenta(id, beneficiarioId, datos.motivo(), sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/saldos")
    public List<SaldoResponse> saldos() {
        return saldoService.listar();
    }

    @PostMapping("/saldos")
    @ResponseStatus(HttpStatus.CREATED)
    public void cargar(@Valid @RequestBody SaldoRequest datos,
                       @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        saldoService.cargar(datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/saldos/disponibles")
    public List<SaldoDisponibleResponse> disponibles(@RequestParam Long beneficiarioId) {
        return saldoService.disponibles(beneficiarioId);
    }

    @GetMapping("/beneficiarios/{id}/saldo")
    public SaldoDetalleResponse deBeneficiario(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion,
                                               Authentication auth) {
        return saldoService.deBeneficiario(id, sesion.id(), Sesion.rol(auth));
    }
}
