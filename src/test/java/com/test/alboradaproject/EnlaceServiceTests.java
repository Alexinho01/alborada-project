package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.EnlaceAcceso;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.EnlaceAccesoRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.services.EnlaceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class EnlaceServiceTests {

    @Autowired
    private EnlaceService enlaceService;

    @Autowired
    private EnlaceAccesoRepository enlaceRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    private Usuario usuario;

    @BeforeEach
    void crearUsuario() {
        usuario = new Usuario();
        usuario.setNombre("Prueba");
        usuarioRepo.save(usuario);
    }

    @Test
    void elEnlaceSirveUnaVezYNoDos() {
        String codigo = codigoNuevo();

        assertThat(enlaceService.usar(codigo).getId()).isEqualTo(usuario.getId());
        assertNoSirve(codigo);
    }

    @Test
    void elEnlaceVencidoFalla() {
        String codigo = codigoNuevo();
        enlaceRepo.findByUsuarioAndUsadoFalse(usuario).getFirst().setVence(LocalDateTime.now().minusMinutes(1));

        assertNoSirve(codigo);
    }

    @Test
    void crearUnEnlaceNuevoInvalidaElAnterior() {
        String anterior = codigoNuevo();
        String nuevo = codigoNuevo();

        assertNoSirve(anterior);
        assertThat(enlaceService.usar(nuevo).getId()).isEqualTo(usuario.getId());
    }

    @Test
    void enLaBaseNoQuedaElCodigoOriginal() {
        String codigo = codigoNuevo();

        assertThat(enlaceRepo.findAll())
                .extracting(EnlaceAcceso::getCodigo)
                .isNotEmpty()
                .doesNotContain(codigo);
    }

    private String codigoNuevo() {
        return enlaceService.crear(usuario).split("codigo=")[1];
    }

    private void assertNoSirve(String codigo) {
        assertThatThrownBy(() -> enlaceService.usar(codigo))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("El enlace no es válido o ya venció");
    }
}
