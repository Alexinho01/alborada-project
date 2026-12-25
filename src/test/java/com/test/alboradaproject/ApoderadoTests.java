package com.test.alboradaproject;

import com.jayway.jsonpath.JsonPath;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApoderadoTests {

    private static final String CLAVE = "clave-de-prueba";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private PasswordEncoder encoder;

    private MockHttpSession admin;
    private long nino;
    private long hermano;
    private long mama;

    @BeforeEach
    void inscribirDosHermanos() throws Exception {
        usuario("jefatura@prueba.invalid", null, "ROLE_ADMIN");
        admin = entrar("jefatura@prueba.invalid");
        nino = inscribir("99000040-9");
        hermano = inscribir("99000041-7");
        mama = usuarioRepo.findByTelefono("+56900000021").orElseThrow().getId();
    }

    @Test
    void seAgregaUnSegundoApoderadoNuevoYNoUnTercero() throws Exception {
        agregar(admin, nino, "900000022").andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.cuentaNueva").value(true))
                .andExpect(jsonPath("$.enlace").isNotEmpty());
        assertThat(apoderados(nino)).hasSize(2);

        agregar(admin, nino, "900000023").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El beneficiario ya tiene dos apoderados"));
        assertThat(usuarioRepo.findByTelefono("+56900000023")).isEmpty();
    }

    @Test
    void unaCuentaExistenteSeLigaSinEnlaceYNoSeRepite() throws Exception {
        usuario("tio@prueba.invalid", "+56900000024", "ROLE_APODERADO");

        agregar(admin, nino, "900000021").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Esa persona ya es apoderado del beneficiario"));
        agregar(admin, nino, "900000024").andExpect(status().isCreated())
                .andExpect(jsonPath("$.cuentaNueva").value(false))
                .andExpect(jsonPath("$.enlace").isEmpty());
        assertThat(apoderados(nino)).hasSize(2);
    }

    @Test
    void laCuentaDeOtraPersonaNoSeLiga() throws Exception {
        usuario("tio@prueba.invalid", "+56900000024", "ROLE_APODERADO").setNombre("Otra Persona");

        agregar(admin, nino, "900000024").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ese celular o correo ya lo usa otra persona. "
                        + "Revísalo con la familia o pídele ayuda al administrador"));
        assertThat(apoderados(nino)).hasSize(1);
    }

    @Test
    void quitarDejaLaCuentaActivaYConSuOtroBeneficiario() throws Exception {
        quitar(admin, nino, mama).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Debe quedar al menos un apoderado"));
        long papa = agregado(nino, "900000022");

        quitar(admin, nino, mama).andExpect(status().isNoContent());

        assertThat(apoderados(nino)).extracting(Usuario::getId).containsExactly(papa);
        assertThat(apoderados(hermano)).extracting(Usuario::getId).containsExactly(mama);
        Usuario cuenta = usuarioRepo.findById(mama).orElseThrow();
        assertThat(cuenta.isActivo()).isTrue();
        assertThat(cuenta.getRoles()).hasSize(1);
        quitar(admin, nino, mama).andExpect(status().isNotFound());
    }

    @Test
    void cambiarUnIdPorUnoAjenoNoPermiteNada() throws Exception {
        long papa = agregado(nino, "900000022");
        MockHttpSession lobatos = dirigente("ROLE_RESPONSABLE_UNIDAD", "Lobatos");

        // papa no está ligado al hermano
        quitar(admin, hermano, papa).andExpect(status().isNotFound());
        // Para un dirigente, un beneficiario ajeno y uno inexistente responden igual
        for (long id : new long[]{nino, -1}) {
            agregar(lobatos, id, "900000025").andExpect(status().isForbidden());
            quitar(lobatos, id, mama).andExpect(status().isForbidden());
        }
        agregar(admin, -1, "900000025").andExpect(status().isNotFound());
        assertThat(usuarioRepo.findByTelefono("+56900000025")).isEmpty();
        assertThat(apoderados(nino)).hasSize(2);
    }

    @Test
    void losRolesSinPermisoReciben403() throws Exception {
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_TESORERO", "ROLE_APODERADO"}) {
            usuario(rol.toLowerCase() + "@prueba.invalid", null, rol);
            MockHttpSession sesion = entrar(rol.toLowerCase() + "@prueba.invalid");
            agregar(sesion, nino, "900000026").andExpect(status().isForbidden());
            quitar(sesion, nino, mama).andExpect(status().isForbidden());
        }
        assertThat(apoderados(nino)).hasSize(1);
    }

    @Test
    void unDirigenteDeLaUnidadPuedeAgregarYQuitar() throws Exception {
        for (String rol : new String[]{"ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD"}) {
            MockHttpSession sesion = dirigente(rol, "Scouts");
            agregar(sesion, nino, "900000022").andExpect(status().isCreated());
            quitar(sesion, nino, usuarioRepo.findByTelefono("+56900000022").orElseThrow().getId())
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    void noSeAgregaUnaCuentaInactiva() throws Exception {
        usuario("tio@prueba.invalid", "+56900000024", "ROLE_APODERADO").setActivo(false);

        agregar(admin, nino, "900000024").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La cuenta del apoderado está inactiva"));
        assertThat(apoderados(nino)).hasSize(1);
    }

    @Test
    void unDirigenteSinUnidadNoTienePermiso() throws Exception {
        usuario("sinunidad@prueba.invalid", null, "ROLE_RESPONSABLE_UNIDAD");
        MockHttpSession sesion = entrar("sinunidad@prueba.invalid");

        agregar(sesion, nino, "900000025").andExpect(status().isForbidden());
        quitar(sesion, nino, mama).andExpect(status().isForbidden());
    }

    @Test
    void elSegundoEnlaceSoloLoDaElAdministrador() throws Exception {
        MockHttpSession dirigente = dirigente("ROLE_RESPONSABLE_UNIDAD", "Scouts");

        for (MockHttpSession sesion : new MockHttpSession[]{dirigente, admin}) {
            mvc.perform(post("/api/beneficiarios/{id}/apoderados/{a}/enlace", nino, mama)
                    .session(sesion).with(csrf())).andExpect(status().isNotFound());
        }
        mvc.perform(post("/api/usuarios/{id}/enlace", mama).session(dirigente).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAvisoSaleSoloConUnaCuentaQueYaExistia() throws Exception {
        usuario("tio@prueba.invalid", "+56900000024", "ROLE_APODERADO");

        agregar(admin, nino, "900000022").andExpect(jsonPath("$.aviso").isEmpty());
        agregar(admin, hermano, "900000024").andExpect(jsonPath("$.aviso").value(
                "Confirma con el apoderado que puede entrar. Si no puede, pide un enlace al administrador"));
    }

    @Test
    void elRegistroGuardaSoloIds() throws Exception {
        long papa = agregado(nino, "900000022");
        quitar(admin, nino, papa).andExpect(status().isNoContent());

        String detalle = "beneficiario " + nino + ", apoderado " + papa;
        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().endsWith("_APODERADO"))
                .extracting(RegistroCambio::getAccion, RegistroCambio::getDetalle)
                .containsExactlyInAnyOrder(
                        org.assertj.core.api.Assertions.tuple("AGREGAR_APODERADO", detalle),
                        org.assertj.core.api.Assertions.tuple("QUITAR_APODERADO", detalle));
        assertThat(registroRepo.findAll()).extracting(RegistroCambio::getDetalle).filteredOn(d -> d != null)
                .noneMatch(d -> d.contains("Ficticio") || d.contains("900000022") || d.contains("codigo"));
    }

    private long inscribir(String rut) throws Exception {
        String cuerpo = """
                {"nombre": "Niño %s", "unidadId": %d,
                 "apoderado": {"nombre": "Rosa Ficticia", "telefono": "900000021"}}
                """.formatted(rut, unidad("Scouts").getId());
        String respuesta = enviar(admin, post("/api/beneficiarios/inscribir"), cuerpo)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(respuesta, "$.id")).longValue();
    }

    private ResultActions agregar(MockHttpSession sesion, long beneficiario, String telefono) throws Exception {
        return enviar(sesion, post("/api/beneficiarios/{id}/apoderados", beneficiario),
                "{\"nombre\": \"Rosa Ficticia\", \"telefono\": \"%s\"}".formatted(telefono));
    }

    private long agregado(long beneficiario, String telefono) throws Exception {
        String respuesta = agregar(admin, beneficiario, telefono).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(respuesta, "$.id")).longValue();
    }

    private ResultActions quitar(MockHttpSession sesion, long beneficiario, long apoderado) throws Exception {
        return mvc.perform(delete("/api/beneficiarios/{id}/apoderados/{a}", beneficiario, apoderado)
                .session(sesion).with(csrf()));
    }

    private ResultActions enviar(MockHttpSession sesion, MockHttpServletRequestBuilder peticion, String cuerpo)
            throws Exception {
        return mvc.perform(peticion.session(sesion).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private Set<Usuario> apoderados(long beneficiario) {
        return beneficiarioRepo.findById(beneficiario).orElseThrow().getApoderados();
    }

    private MockHttpSession dirigente(String rol, String unidad) throws Exception {
        String correo = (rol + unidad).toLowerCase() + "@prueba.invalid";
        usuario(correo, null, rol).setUnidad(unidad(unidad));
        return entrar(correo);
    }

    private MockHttpSession entrar(String correo) throws Exception {
        return (MockHttpSession) enviar(new MockHttpSession(), post("/api/sesion"),
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(correo, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private Usuario usuario(String correo, String telefono, String rol) {
        Usuario u = new Usuario();
        u.setNombre("Rosa Ficticia");
        u.setEmail(correo);
        u.setTelefono(telefono);
        u.setContrasena(encoder.encode(CLAVE));
        u.getRoles().add(roleRepo.findByNombre(rol).orElseThrow());
        return usuarioRepo.save(u);
    }

    private Unidad unidad(String nombre) {
        return unidadRepo.findByNombre(nombre).orElseThrow();
    }
}
