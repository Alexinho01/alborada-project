package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.repositories.RoleRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.services.SesionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// El espía permite intervenir justo después del servicio, cuando la petición ya pasó los filtros
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CambioSimultaneoTests {

    private static final String CREDENCIALES =
            "{\"usuario\": \"carrera@prueba.invalid\", \"contrasena\": \"clave-de-prueba\"}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private SessionRegistry registro;

    @MockitoSpyBean
    private SesionService sesionService;

    private Usuario usuario;

    @BeforeEach
    void crearUsuario() {
        usuario = new Usuario();
        usuario.setNombre("Prueba");
        usuario.setEmail("carrera@prueba.invalid");
        usuario.setContrasena(encoder.encode("clave-de-prueba"));
        usuario.getRoles().add(roleRepo.findByNombre("ROLE_APODERADO").orElseThrow());
        usuarioRepo.save(usuario);
    }

    @Test
    void unaSesionVencidaDuranteElCambioDeRolNoRevive() throws Exception {
        MockHttpSession sesion = entrar();
        doAnswer(llamada -> {
            Object respuesta = llamada.callRealMethod();
            registro.getAllSessions(new Sesion(usuario.getId(), "Prueba"), false)
                    .forEach(SessionInformation::expireNow);
            return respuesta;
        }).when(sesionService).cambiarRol(any(), any(), any());

        cambiarRol(sesion);

        mvc.perform(get("/api/sesion").session(sesion)).andExpect(status().isUnauthorized());
    }

    @Test
    void elCambioDeRolConLaSesionInvalidadaNoCreaOtra() throws Exception {
        MockHttpSession sesion = entrar();
        doAnswer(llamada -> {
            Object respuesta = llamada.callRealMethod();
            sesion.invalidate();
            return respuesta;
        }).when(sesionService).cambiarRol(any(), any(), any());

        var resultado = cambiarRol(sesion).andExpect(status().isUnauthorized()).andReturn();

        assertThat(resultado.getRequest().getSession(false)).isNull();
    }

    @Test
    void entrarMientrasCambiaLaContrasenaNoDejaSesion() throws Exception {
        doAnswer(llamada -> {
            Object respuesta = llamada.callRealMethod();
            usuario.setContrasena(encoder.encode("otra-clave-de-prueba"));
            return respuesta;
        }).when(sesionService).entrar(any(), any());

        var resultado = mvc.perform(post("/api/sesion").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CREDENCIALES))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertThat(resultado.getRequest().getSession(false)).isNull();
    }

    private MockHttpSession entrar() throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/sesion").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CREDENCIALES))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private ResultActions cambiarRol(MockHttpSession sesion) throws Exception {
        return mvc.perform(put("/api/sesion/rol").session(sesion).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rol\": \"ROLE_APODERADO\"}"));
    }
}
