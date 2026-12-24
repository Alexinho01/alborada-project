package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.UnidadResponse;
import com.test.alboradaproject.services.ConsultaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/unidades")
public class UnidadController {

    @Autowired
    private ConsultaService consultaService;

    @GetMapping
    public List<UnidadResponse> listar() {
        return consultaService.unidades();
    }
}
