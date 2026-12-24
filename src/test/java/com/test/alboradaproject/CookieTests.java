package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.RegistroCambioRepository;
import com.test.alboradaproject.repositories.RoleRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

// La cookie de sesión la pone Tomcat: MockMvc no la genera
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CookieTests {

    @LocalServerPort
    private int puerto;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private PasswordEncoder encoder;

    private Usuario usuario;

    @BeforeEach
    void crearUsuario() {
        usuario = new Usuario();
        usuario.setNombre("Prueba");
        usuario.setEmail("cookie@prueba.invalid");
        usuario.setContrasena(encoder.encode("clave-de-prueba"));
        usuario.getRoles().add(roleRepo.findByNombre("ROLE_APODERADO").orElseThrow());
        usuarioRepo.save(usuario);
    }

    @AfterEach
    void borrar() {
        registroRepo.deleteAll(registroRepo.findAll().stream()
                .filter(r -> r.getUsuario() != null && r.getUsuario().getId().equals(usuario.getId()))
                .toList());
        usuarioRepo.deleteById(usuario.getId());
    }

    @Test
    void laCookieDeSesionEsHttpOnly() throws Exception {
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            URI sesion = URI.create("http://localhost:" + puerto + "/api/sesion");
            String token = cliente.send(HttpRequest.newBuilder(sesion).build(), HttpResponse.BodyHandlers.discarding())
                    .headers().allValues("Set-Cookie").stream()
                    .filter(c -> c.startsWith("XSRF-TOKEN="))
                    .findFirst().orElseThrow()
                    .split("[=;]")[1];

            var respuesta = cliente.send(HttpRequest.newBuilder(sesion)
                    .header("Content-Type", "application/json")
                    .header("Cookie", "XSRF-TOKEN=" + token)
                    .header("X-XSRF-TOKEN", token)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"usuario\": \"cookie@prueba.invalid\", \"contrasena\": \"clave-de-prueba\"}"))
                    .build(), HttpResponse.BodyHandlers.discarding());

            assertThat(respuesta.statusCode()).isEqualTo(200);
            assertThat(respuesta.headers().allValues("Set-Cookie"))
                    .filteredOn(c -> c.startsWith("JSESSIONID="))
                    .singleElement().asString().contains("HttpOnly", "SameSite=Lax");
        }
    }
}
