package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.NoticiaRequest;
import com.test.alboradaproject.dto.NoticiaResponse;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.services.NoticiaService;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/noticias")
public class NoticiaController {

    @Autowired
    private NoticiaService noticiaService;

    @GetMapping
    public List<NoticiaResponse> listar(@RequestParam(defaultValue = "0") @Min(0) int pagina,
                                        @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return noticiaService.listar(pagina, sesion.id(), Sesion.rol(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NoticiaResponse publicar(@RequestBody NoticiaRequest datos,
                                    @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return noticiaService.publicar(datos, sesion.id(), Sesion.rol(auth));
    }

    @PutMapping("/{id}")
    public void corregir(@PathVariable Long id, @RequestBody NoticiaRequest datos,
                         @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        noticiaService.corregir(id, datos, sesion.id(), Sesion.rol(auth));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitar(@PathVariable Long id, @AuthenticationPrincipal Sesion sesion, Authentication auth) {
        noticiaService.quitar(id, sesion.id(), Sesion.rol(auth));
    }
}
