package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.CobroService;
import com.test.alboradaproject.services.ConsultaService;
import com.test.alboradaproject.services.PlanillaService;
import com.test.alboradaproject.services.ValorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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

    @PostMapping("/valores/credencial")
    @ResponseStatus(HttpStatus.CREATED)
    public ValorResponse cambiarCredencial(@Valid @RequestBody ValorCredencialRequest datos,
                                           @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return valorService.cambiarCredencial(datos.monto(), datos.motivo(), sesion.id(), Sesion.rol(auth));
    }

    @Autowired
    private ConsultaService consultaService;

    @Autowired
    private PlanillaService planillaService;

    @PostMapping("/cobros")
    @ResponseStatus(HttpStatus.CREATED)
    public CobroResponse cobrar(@Valid @RequestBody CobroRequest datos,
                                @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return cobroService.cobrar(datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/cobros")
    public List<CobroResumenResponse> cobros(@RequestParam(defaultValue = "0") @Min(0) int pagina) {
        return cobroService.listar(pagina);
    }

    @PutMapping("/cobros/{id}")
    public void editarCobro(@PathVariable Long id, @Valid @RequestBody CobroEdicionRequest datos,
                            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        cobroService.editar(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/cobros/{id}/anular")
    public void anularCobro(@PathVariable Long id, @Valid @RequestBody AnulacionRequest datos,
                            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        cobroService.anular(id, datos.motivo(), sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/credenciales/{deudaId}/anular")
    public void anularCredencial(@PathVariable Long deudaId, @Valid @RequestBody AnulacionRequest datos,
                                 @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        cobroService.anularCredencial(deudaId, datos.motivo(), sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/mis-deudas")
    public List<DeudaDetalleResponse> misDeudas(@AuthenticationPrincipal Sesion sesion) {
        return consultaService.misDeudas(sesion.id());
    }

    @GetMapping("/atrasados")
    public List<AtrasadoResponse> atrasados(@AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return consultaService.atrasados(sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/credenciales")
    public List<CredencialResponse> credenciales() {
        return consultaService.credenciales();
    }

    @GetMapping("/credenciales/posibles")
    public List<OpcionResponse> posiblesCredenciales() {
        return planillaService.posiblesCredenciales();
    }

    @GetMapping("/planilla")
    public PlanillaResponse planilla(@RequestParam(required = false) @Min(2020) @Max(2100) Integer anio) {
        return planillaService.planilla(anio);
    }

    @PostMapping("/credenciales")
    @ResponseStatus(HttpStatus.CREATED)
    public void agregarCredencial(@Valid @RequestBody CredencialRequest datos,
                                  @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        cobroService.agregarCredencial(datos.usuarioId(), sesion.id(), Sesion.rol(auth));
    }
}
