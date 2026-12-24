package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.RegistroCambioRepository;
import com.test.alboradaproject.repositories.RoleRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.services.SesionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Sin @Transactional: hay que ver lo que queda guardado de verdad. Se limpia al final.
@SpringBootTest
class BloqueoTests {

    @Autowired
    private SesionService sesionService;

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
        usuario.setEmail("bloqueo@prueba.invalid");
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
    void elIntentoFallidoQuedaGuardadoAunqueRespondaError() {
        fallar();

        assertThat(usuarioRepo.findById(usuario.getId()).orElseThrow().getIntentosFallidos()).isEqualTo(1);
    }

    @Test
    void losIntentosSimultaneosNoSeSaltanElLimite() throws Exception {
        try (var hilos = Executors.newFixedThreadPool(5)) {
            List<Future<?>> intentos = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                intentos.add(hilos.submit(this::fallar));
            }
            for (Future<?> intento : intentos) {
                intento.get();
            }
        }

        assertThat(usuarioRepo.findById(usuario.getId()).orElseThrow().getBloqueadoHasta()).isNotNull();
    }

    private void fallar() {
        assertThatThrownBy(() -> sesionService.entrar("bloqueo@prueba.invalid", "mala-mala"))
                .isInstanceOf(ResponseStatusException.class);
    }
}
