package com.test.alboradaproject.controllers;

import com.test.alboradaproject.domain.entities.Boleta;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.BoletaService;
import com.test.alboradaproject.services.GastoService;
import com.test.alboradaproject.services.RendicionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

// Compras de las unidades, sus boletas y los gastos del tesorero
@RestController
@RequestMapping("/api")
public class RendicionController {

    @Autowired
    private RendicionService rendicionService;

    @Autowired
    private GastoService gastoService;

    @Autowired
    private BoletaService boletaService;

    @GetMapping("/rendiciones/unidad")
    public RendicionResponse miUnidad(@RequestParam(required = false) String mes,
                                      @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return rendicionService.miUnidad(mes, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping(value = "/rendiciones/compras", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CompraFila subir(@RequestPart("datos") CompraRequest datos,
                            @RequestPart(name = "boleta", required = false) MultipartFile boleta,
                            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return rendicionService.subir(datos, boleta, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/rendiciones/tesorero-unidad")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elegirTesorero(@Valid @RequestBody TesoreroUnidadRequest datos,
                               @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        rendicionService.elegirTesorero(datos.usuarioId(), sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/rendiciones")
    public List<RendicionResponse> todas(@RequestParam(required = false) String mes) {
        return rendicionService.todas(mes);
    }

    @GetMapping("/rendiciones/pendientes")
    public List<PendienteResponse> pendientes() {
        return rendicionService.pendientes();
    }

    @GetMapping("/rendiciones/{unidadId}/{mes}")
    public RendicionResponse detalle(@PathVariable Long unidadId, @PathVariable String mes) {
        return rendicionService.detalle(unidadId, mes);
    }

    @PostMapping("/rendiciones/{unidadId}/{mes}/transferencia")
    @ResponseStatus(HttpStatus.CREATED)
    public TransferenciaResponse transferir(@PathVariable Long unidadId, @PathVariable String mes,
                                            @RequestBody(required = false) TransferenciaRequest datos,
                                            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return rendicionService.transferir(unidadId, mes, datos == null ? null : datos.fecha(),
                sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/gastos/{id}/revision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revisar(@PathVariable Long id, @Valid @RequestBody RevisionRequest datos,
                        @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        rendicionService.revisar(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/gastos")
    public GastosResponse gastos() {
        return gastoService.listar();
    }

    @PostMapping(value = "/gastos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public GastoFila anotar(@RequestPart("datos") GastoRequest datos,
                            @RequestPart(name = "boleta", required = false) MultipartFile boleta,
                            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return gastoService.anotar(datos, boleta, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/gastos/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest datos,
                       @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        gastoService.anular(id, datos.motivo(), sesion.id(), Sesion.rol(auth));
    }

    // Como archivo y sin permiso para ejecutar nada
    @GetMapping("/boletas/{gastoId}")
    public ResponseEntity<byte[]> boleta(@PathVariable Long gastoId,
                                         @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        Boleta boleta = boletaService.ver(gastoId, sesion.id(), Sesion.rol(auth));
        String extension = boleta.getTipo().substring(boleta.getTipo().indexOf('/') + 1);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(boleta.getTipo()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"boleta-" + gastoId + "." + extension + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .cacheControl(CacheControl.noStore())
                .body(boleta.getArchivo());
    }
}
