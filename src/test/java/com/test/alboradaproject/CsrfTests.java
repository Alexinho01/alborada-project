package com.test.alboradaproject;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Contexto nuevo: csrf() de otras pruebas cambia el repositorio del filtro y no habría cookie
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CsrfTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void laCookieCsrfSirveParaPedirEntrar() throws Exception {
        Cookie token = mvc.perform(get("/api/sesion"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();

        // 401 y no 403: pasó el filtro CSRF y llegó a revisar los datos
        mvc.perform(post("/api/sesion").cookie(token).header("X-XSRF-TOKEN", token.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\": \"nadie@prueba.invalid\", \"contrasena\": \"no-existe\"}"))
                .andExpect(status().isUnauthorized());
    }
}
