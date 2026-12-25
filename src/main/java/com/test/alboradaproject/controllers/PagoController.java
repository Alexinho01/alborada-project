package com.test.alboradaproject.controllers;

import com.test.alboradaproject.domain.entities.Pago.Medio;
import com.test.alboradaproject.dto.AnulacionRequest;
import com.test.alboradaproject.dto.PagoAnuladoResponse;
import com.test.alboradaproject.dto.PagoRequest;
import com.test.alboradaproject.dto.PagoResponse;
import com.test.alboradaproject.dto.PagoResumenResponse;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.PagoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pagos")
public class PagoController {

    @Autowired
    private PagoService pagoService;

    @GetMapping
    public List<PagoResumenResponse> listar(@RequestParam(defaultValue = "0") @Min(0) int pagina,
                                            @RequestParam(required = false) Medio medio) {
        return pagoService.listar(pagina, medio);
    }

    @GetMapping("/anulados")
    public List<PagoAnuladoResponse> anulados(@RequestParam(defaultValue = "0") @Min(0) int pagina) {
        return pagoService.anulados(pagina);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PagoResponse registrar(@Valid @RequestBody PagoRequest datos,
                                  @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return pagoService.registrar(datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/{id}/anular")
    public void anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest datos,
                       @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        pagoService.anular(id, datos.motivo(), sesion.id(), Sesion.rol(auth));
    }
}
