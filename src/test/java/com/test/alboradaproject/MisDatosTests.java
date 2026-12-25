package com.test.alboradaproject;

import com.jayway.jsonpath.JsonPath;
import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.EnlaceService;
import jakarta.persistence.EntityManager;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MisDatosTests {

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
    private EnlaceAccesoRepository enlaceRepo;

    @Autowired
    private EnlaceService enlaceService;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private EntityManager entityManager;

    private Usuario mama;
    private long ana;
    private long ajeno;
    private MockHttpSession sesion;

    @BeforeEach
    void preparar() throws Exception {
        mama = usuario("mama", "+56900000041", "ROLE_APODERADO");
        ana = beneficiario("Ana", mama);
        ajeno = beneficiario("Ajeno Prueba", usuario("otra", null, "ROLE_APODERADO"));
        sesion = entrar("mama");
    }

    @Test
    void conDatosPendientesSoloQuedaEntrarYCompletarlos() throws Exception {
        leer(sesion, "/api/sesion", "$.faltanDatos", true);
        for (String ruta : new String[]{"/api/beneficiarios", "/api/mis-deudas", "/api/noticias", "/api/eventos",
                "/api/unidades"}) {
            pedir(sesion, get(ruta), "").andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail").value("Completa tus datos para seguir"));
        }
        pedir(sesion, get("/api/mis-datos"), "").andExpect(status().isOk())
                .andExpect(jsonPath("$.beneficiarios.length()").value(1))
                .andExpect(jsonPath("$.beneficiarios[0].completo").value(false));

        guardar(cuerpo("mama@prueba.invalid", "900000041", null, hijo(ana, "Ana Prueba", "99000201-0")))
                .andExpect(status().isNoContent());

        leer(sesion, "/api/sesion", "$.faltanDatos", false);
        pedir(sesion, get("/api/beneficiarios"), "").andExpect(status().isOk());
        pedir(sesion, get("/api/mis-datos"), "").andExpect(jsonPath("$.beneficiarios[0].completo").value(true))
                .andExpect(jsonPath("$.rut").value("11111111-1"));

        // Uno nuevo vuelve a pedirse; uno inactivo no
        long nuevo = beneficiario("Beto", mama);
        pedir(sesion, get("/api/beneficiarios"), "").andExpect(status().isForbidden());
        beneficiarioRepo.findById(nuevo).orElseThrow().setActivo(false);
        pedir(sesion, get("/api/beneficiarios"), "").andExpect(status().isOk());
        guardar(cuerpo("mama@prueba.invalid", "900000041", null, hijo(nuevo, "Beto Prueba", "99000202-9")))
                .andExpect(status().isForbidden());
    }

    @Test
    void conRolDeDirigenteNoSeBloqueaYPuedeCambiarDeRol() throws Exception {
        Usuario jefa = usuario("jefa", null, "ROLE_APODERADO", "ROLE_RESPONSABLE_UNIDAD");
        jefa.setUnidad(unidadRepo.findByNombre("Scouts").orElseThrow());
        jefa.setUltimoRol("ROLE_APODERADO");
        beneficiario("Lia", jefa);
        MockHttpSession una = entrar("jefa");

        pedir(una, get("/api/noticias"), "").andExpect(status().isForbidden());
        pedir(una, put("/api/sesion/rol"), "{\"rol\": \"ROLE_RESPONSABLE_UNIDAD\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.faltanDatos").value(false));
        pedir(una, get("/api/noticias"), "").andExpect(status().isOk());
        pedir(una, get("/api/mis-datos"), "").andExpect(status().isForbidden());
        pedir(una, put("/api/mis-datos"), "{}").andExpect(status().isForbidden());
        // Para la lista de los dirigentes falta lo del beneficiario
        String lista = pedir(una, get("/api/lista"), "").andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<List<Boolean>>read(lista, "$.beneficiarios[?(@.nombre == 'Lia')].faltanDatos"))
                .containsExactly(true);
        assertThat(lista).doesNotContain("nacionalidad", "genero", "nombreSocial");
    }

    @Test
    void elSegundoApoderadoSoloCompletaLoSuyo() throws Exception {
        guardar(cuerpo("mama@prueba.invalid", "900000041", null, hijo(ana, "Ana Prueba", "99000201-0")))
                .andExpect(status().isNoContent());
        Usuario papa = usuario("papa", null, "ROLE_APODERADO");
        beneficiarioRepo.findById(ana).orElseThrow().getApoderados().add(papa);
        MockHttpSession dos = entrar("papa");

        pedir(dos, get("/api/mis-datos"), "").andExpect(jsonPath("$.beneficiarios[0].completo").value(true));
        pedir(dos, put("/api/mis-datos"), cuerpo("papa@prueba.invalid", null, null)).andExpect(status().isNoContent());
        pedir(dos, get("/api/beneficiarios"), "").andExpect(status().isOk());
    }

    @Test
    void noSeVeNiSeCambiaAUnBeneficiarioAjeno() throws Exception {
        assertThat(pedir(sesion, get("/api/mis-datos"), "").andReturn().getResponse().getContentAsString())
                .doesNotContain("Ajeno");
        for (long id : new long[]{ajeno, 999999}) {
            guardar(cuerpo("mama@prueba.invalid", "900000041", null, hijo(id, "Otro Nombre", "99000201-0")))
                    .andExpect(status().isForbidden());
        }
        assertThat(beneficiarioRepo.findById(ajeno).orElseThrow().getNombre()).isEqualTo("Ajeno Prueba");
        guardar(cuerpo("mama@prueba.invalid", "900000041", null, hijo(ana, "Ana Prueba", "99000201-0"),
                hijo(ana, "Ana Prueba", "99000201-0"))).andExpect(status().isBadRequest());
    }

    @Test
    void cambiarElContactoPideLaContrasenaYCuentaLosIntentos() throws Exception {
        String enlace = enlaceService.crear(mama);
        String hijo = hijo(ana, "Ana Prueba", "99000201-0");
        guardar(cuerpo("nuevo@prueba.invalid", "900000041", null, hijo)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Escribe tu contraseña para cambiar tu celular o tu correo"));
        for (int i = 0; i < 4; i++) {
            guardar(cuerpo("nuevo@prueba.invalid", "900000041", "mala-mala", hijo)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("La contraseña no es correcta"));
        }
        entityManager.flush();
        entityManager.clear();
        assertThat(usuarioRepo.findById(mama.getId()).orElseThrow().getIntentosFallidos()).isEqualTo(4);
        guardar(cuerpo("nuevo@prueba.invalid", "900000041", "mala-mala", hijo)).andExpect(status().isBadRequest());
        // Bloqueada: ni la correcta sirve, y la respuesta es la misma
        guardar(cuerpo("nuevo@prueba.invalid", "900000041", CLAVE, hijo)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La contraseña no es correcta"));
        entityManager.flush();
        entityManager.clear();
        Usuario guardada = usuarioRepo.findById(mama.getId()).orElseThrow();
        assertThat(guardada.getBloqueadoHasta()).isNotNull();
        assertThat(guardada.getEmail()).isEqualTo("mama@prueba.invalid");
        assertThat(guardada.getRut()).isNull();
        assertThat(beneficiarioRepo.findById(ana).orElseThrow().getRut()).isNull();
        assertThat(registroRepo.findAll()).extracting(RegistroCambio::getAccion).contains("BLOQUEAR_CUENTA")
                .doesNotContain("EDITAR_MIS_DATOS");

        guardada.setBloqueadoHasta(null);
        guardar(cuerpo("nuevo@prueba.invalid", "900000042", CLAVE, hijo)).andExpect(status().isNoContent());
        assertThat(enlaceRepo.findByUsuarioAndUsadoFalse(usuarioRepo.findById(mama.getId()).orElseThrow()))
                .isEmpty();
        assertThat(enlace).isNotBlank();
        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().startsWith("EDITAR_"))
                .extracting(RegistroCambio::getAccion, RegistroCambio::getDetalle)
                .containsExactlyInAnyOrder(
                        org.assertj.core.api.Assertions.tuple("EDITAR_BENEFICIARIO", "beneficiario " + ana
                                + ": nombre, RUT, fecha de nacimiento, nacionalidad, género"),
                        org.assertj.core.api.Assertions.tuple("EDITAR_MIS_DATOS", "usuario " + mama.getId()
                                + ": cambia nombre, cambia RUT, cambia correo, cambia teléfono"));
    }

    @Test
    void unNombrePegadoConOtroEspacioTambienCompleta() throws Exception {
        guardar(cuerpo("mama@prueba.invalid", "900000041", null, hijo(ana, "Ana\u00a0Prueba", "99000201-0"))
                .replace("Rosa Prueba", "Rosa\u00a0Prueba")).andExpect(status().isNoContent());
        assertThat(beneficiarioRepo.findById(ana).orElseThrow().getNombre()).isEqualTo("Ana Prueba");
        leer(sesion, "/api/sesion", "$.faltanDatos", false);
    }

    @Test
    void losDatosMalosNoGuardanNada() throws Exception {
        long beto = beneficiario("Beto Prueba", mama);
        String bien = hijo(ana, "Ana Prueba", "99000201-0");
        String[][] casos = {
                {hijo(beto, "Beto", "99000202-9"), "Escribe el nombre y el apellido del beneficiario"},
                {hijo(beto, "Beto Prueba", ""), "El nombre y el RUT son obligatorios, de hasta 255 caracteres"},
                {hijo(beto, "Beto Prueba", "99000202-1"), "El RUT no es válido"},
                {hijo(beto, "Beto Prueba", "99000202-9").replace("2015-03-02", "2999-01-01"),
                        "La fecha de nacimiento no puede ser futura"},
                {hijo(beto, "Beto Prueba", "99000202-9").replace("chilena", " "),
                        "La nacionalidad y el género son obligatorios, de hasta 255 caracteres"}};
        for (String[] caso : casos) {
            guardar(cuerpo("mama@prueba.invalid", "900000041", null, bien, caso[0]))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(caso[1]));
        }

        // El RUT que ya tiene otro, y el contacto de otra cuenta
        beneficiarioRepo.findById(ajeno).orElseThrow().setRut("99000202-9");
        guardar(cuerpo("mama@prueba.invalid", "900000041", null, hijo(beto, "Beto Prueba", "99000202-9")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail")
                        .value("El RUT de Beto Prueba ya está inscrito. Revísalo o pídele ayuda a su dirigente"));
        guardar(cuerpo("otra@prueba.invalid", "900000041", CLAVE)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "No pudimos usar ese correo o ese celular. Revísalo o pídele ayuda al administrador"));
    }

    private ResultActions guardar(String cuerpo) throws Exception {
        return pedir(sesion, put("/api/mis-datos"), cuerpo);
    }

    private String cuerpo(String correo, String telefono, String clave, String... hijos) {
        return ("{\"nombre\": \"Rosa Prueba\", \"rut\": \"11.111.111-1\", \"correo\": %s, \"telefono\": %s,"
                + " \"contrasena\": %s, \"beneficiarios\": [%s]}")
                .formatted(texto(correo), texto(telefono), texto(clave), String.join(", ", hijos));
    }

    private String texto(String valor) {
        return valor == null ? "null" : "\"" + valor + "\"";
    }

    private String hijo(long id, String nombre, String rut) {
        return ("{\"id\": %d, \"nombre\": \"%s\", \"rut\": \"%s\", \"fechaNacimiento\": \"2015-03-02\","
                + " \"nacionalidad\": \"chilena\", \"genero\": \"femenino\"}").formatted(id, nombre, rut);
    }

    private void leer(MockHttpSession quien, String ruta, String campo, Object valor) throws Exception {
        pedir(quien, get(ruta), "").andExpect(jsonPath(campo).value(valor));
    }

    private ResultActions pedir(MockHttpSession quien, MockHttpServletRequestBuilder pedido, String cuerpo)
            throws Exception {
        return mvc.perform(pedido.session(quien).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private long beneficiario(String nombre, Usuario apoderado) {
        Beneficiario b = new Beneficiario();
        b.setNombre(nombre);
        b.setUnidad(unidadRepo.findByNombre("Scouts").orElseThrow());
        b.getApoderados().add(apoderado);
        return beneficiarioRepo.save(b).getId();
    }

    private Usuario usuario(String nombre, String telefono, String... roles) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(nombre + "@prueba.invalid");
        u.setTelefono(telefono);
        u.setContrasena(encoder.encode(CLAVE));
        for (String rol : roles) {
            u.getRoles().add(roleRepo.findByNombre(rol).orElseThrow());
        }
        return usuarioRepo.save(u);
    }

    private MockHttpSession entrar(String nombre) throws Exception {
        return (MockHttpSession) pedir(new MockHttpSession(), post("/api/sesion"),
                "{\"usuario\": \"%s@prueba.invalid\", \"contrasena\": \"%s\"}".formatted(nombre, CLAVE))
                .andExpect(status().isOk()).andReturn().getRequest().getSession();
    }
}
