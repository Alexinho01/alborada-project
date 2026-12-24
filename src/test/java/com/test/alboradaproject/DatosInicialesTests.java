package com.test.alboradaproject;

import com.test.alboradaproject.config.DatosIniciales;
import com.test.alboradaproject.repositories.RegistroCambioRepository;
import com.test.alboradaproject.repositories.RoleRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.repositories.ValorRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
@Transactional
class DatosInicialesTests {

    @Autowired
    private DatosIniciales datosIniciales;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private ValorRepository valorRepo;

    @Value("${app.admin.correo}")
    private String correoConfigurado;

    @AfterEach
    void restaurarCorreo() {
        ReflectionTestUtils.setField(datosIniciales, "correoAdmin", correoConfigurado);
    }

    @Test
    void losDatosInicialesNoSeDuplicanAlCorrerDosVeces() {
        // El correo se fija aquí para que el administrador de prueba se deshaga con la transacción
        ReflectionTestUtils.setField(datosIniciales, "correoAdmin", "Admin@Prueba.cl");

        boolean yaHabiaAdmin = usuarioRepo.existsByRolesNombre("ROLE_ADMIN");

        datosIniciales.run(new DefaultApplicationArguments());
        if (!yaHabiaAdmin) {
            Long id = usuarioRepo.findByEmail("admin@prueba.cl").orElseThrow().getId();
            assertThat(registroRepo.findAll()).extracting("accion", "detalle")
                    .contains(tuple("CREAR_USUARIO", "primer administrador, usuario " + id));
        }
        long roles = roleRepo.count();
        long unidades = unidadRepo.count();
        long usuarios = usuarioRepo.count();
        long valores = valorRepo.count();
        assertThat(valores).isGreaterThanOrEqualTo(2);

        datosIniciales.run(new DefaultApplicationArguments());

        assertThat(roleRepo.count()).isEqualTo(roles);
        assertThat(unidadRepo.count()).isEqualTo(unidades);
        assertThat(usuarioRepo.count()).isEqualTo(usuarios);
        assertThat(valorRepo.count()).isEqualTo(valores);
        assertThat(usuarioRepo.existsByRolesNombre("ROLE_ADMIN")).isTrue();
    }
}
