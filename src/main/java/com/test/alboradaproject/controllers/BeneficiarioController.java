package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.ApoderadoResponse;
import com.test.alboradaproject.dto.AsistenciaResponse;
import com.test.alboradaproject.dto.BeneficiarioDetalleResponse;
import com.test.alboradaproject.dto.BeneficiarioResponse;
import com.test.alboradaproject.dto.BeneficiarioResumenResponse;
import com.test.alboradaproject.dto.CorreccionRequest;
import com.test.alboradaproject.dto.DeudaDetalleResponse;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.ApoderadoService;
import com.test.alboradaproject.services.AsistenciaService;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.ConsultaService;
import com.test.alboradaproject.services.CorreoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/beneficiarios")
public class BeneficiarioController {

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private ApoderadoService apoderadoService;

    @Autowired
    private ConsultaService consultaService;

    @Autowired
    private AsistenciaService asistenciaService;

    @Autowired
    private CorreoService correoService;

    @GetMapping
    public List<BeneficiarioResumenResponse> listar(@AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return consultaService.beneficiarios(sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/{id}")
    public BeneficiarioDetalleResponse ver(@PathVariable Long id,
                                           @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return consultaService.beneficiario(id, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void corregir(@PathVariable Long id, @RequestBody CorreccionRequest datos,
                         @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        beneficiarioService.corregir(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/{id}/deudas")
    public List<DeudaDetalleResponse> deudas(@PathVariable Long id,
                                             @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return consultaService.deudas(id, sesion.id(), Sesion.rol(auth));
    }

    @GetMapping("/{id}/asistencia")
    public AsistenciaResponse asistencia(@PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return asistenciaService.dePersona(id, desde, hasta, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping("/inscribir")
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficiarioResponse inscribir(@Valid @RequestBody InscripcionRequest datos,
                                          @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        BeneficiarioResponse inscrito = beneficiarioService.inscribirNuevo(datos, sesion.id(), Sesion.rol(auth));
        return new BeneficiarioResponse(inscrito.id(), inscrito.nombre(), inscrito.unidad(),
                avisarPorCorreo(inscrito.apoderado()));
    }

    @PostMapping("/{id}/apoderados")
    @ResponseStatus(HttpStatus.CREATED)
    public ApoderadoResponse agregarApoderado(@PathVariable Long id, @Valid @RequestBody ApoderadoRequest datos,
                                              @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return avisarPorCorreo(apoderadoService.agregar(id, datos, sesion.id(), Sesion.rol(auth)));
    }

    // Aquí y no en el servicio: a esta altura la transacción ya terminó
    private ApoderadoResponse avisarPorCorreo(ApoderadoResponse apoderado) {
        return apoderado.conCorreo(correoService.enviarEnlace(apoderado.id(), apoderado.enlace()));
    }

    @DeleteMapping("/{id}/apoderados/{apoderadoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarApoderado(@PathVariable Long id, @PathVariable Long apoderadoId,
                                @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        apoderadoService.quitar(id, apoderadoId, sesion.id(), Sesion.rol(auth));
    }
}
