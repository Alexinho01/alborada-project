package com.test.alboradaproject;

import com.jayway.jsonpath.JsonPath;
import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.EnlaceService;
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

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SesionTests {

    private static final String CLAVE = "clave-de-prueba-ñ";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private EnlaceService enlaceService;

    private Usuario admin;

    @BeforeEach
    void crearAdmin() {
        admin = usuario("jefatura@prueba.invalid", "+56900000001", "ROLE_ADMIN", "ROLE_RESPONSABLE_UNIDAD");
        admin.setUnidad(unidad("Lobatos"));
    }

    @Test
    void seEntraConCorreoOConTelefonoEscritoDeVariasFormas() throws Exception {
        for (String dato : new String[]{"JEFATURA@prueba.invalid", "900000001", "+56 9 0000 0001", "56-900000001"}) {
            login(dato, CLAVE).andExpect(status().isOk())
                    .andExpect(jsonPath("$.rol").value("ROLE_ADMIN"))
                    .andExpect(jsonPath("$.contrasena").doesNotExist());
        }
    }

    @Test
    void todosLosRechazosRespondenIgual() throws Exception {
        String esperado = "Datos incorrectos o cuenta bloqueada. Si fallaste 5 veces, espera 15 minutos.";
        Usuario sinClave = usuario("sinclave@prueba.invalid", null, "ROLE_APODERADO");
        sinClave.setContrasena(null);
        usuario("inactivo@prueba.invalid", null, "ROLE_APODERADO").setActivo(false);

        String[][] casos = {
                {"jefatura@prueba.invalid", "mala-mala"},
                {"jefatura@prueba.invalid", "x".repeat(100)},
                {"nadie@prueba.invalid", CLAVE},
                {"123", CLAVE},
                {"sinclave@prueba.invalid", CLAVE},
                {"inactivo@prueba.invalid", CLAVE}};
        for (String[] caso : casos) {
            login(caso[0], caso[1]).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value(esperado));
        }
    }

    @Test
    void alQuintoFalloSeBloqueaYSeDesbloqueaAlPasarElTiempo() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("jefatura@prueba.invalid", "mala-mala").andExpect(status().isUnauthorized());
        }
        login("jefatura@prueba.invalid", CLAVE).andExpect(status().isUnauthorized());

        admin.setBloqueadoHasta(LocalDateTime.now().minusSeconds(1));
        login("jefatura@prueba.invalid", CLAVE).andExpect(status().isOk());
    }

    @Test
    void deCrearElUsuarioHastaEntrar() throws Exception {
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        String creado = mvc.perform(json(post("/api/usuarios"), """
                        {"nombre": "Ana Muñoz", "telefono": "9 0000 0002", "roles": ["ROLE_APODERADO"]}
                        """).session(sesion))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.telefono").value("+56900000002"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(creado, "$.id");

        String respuesta = mvc.perform(post("/api/usuarios/{id}/enlace", id).session(sesion).with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String enlace = JsonPath.read(respuesta, "$.enlace");
        String whatsapp = JsonPath.read(respuesta, "$.whatsapp");
        assertThat(whatsapp).startsWith("https://wa.me/56900000002?text=").doesNotContain("+");
        assertThat(URLDecoder.decode(whatsapp, StandardCharsets.UTF_8)).contains("Ana Muñoz", "contraseña", enlace);
        String codigo = enlace.split("codigo=")[1];

        // Muy corta, y 37 eñes son 74 bytes: ninguna gasta el enlace
        contrasena(codigo, "corta").andExpect(status().isBadRequest());
        contrasena(codigo, "ñ".repeat(37)).andExpect(status().isBadRequest());
        contrasena(codigo, "ñ".repeat(36)).andExpect(status().isNoContent());
        contrasena(codigo, CLAVE).andExpect(status().isBadRequest());
        login("900000002", "ñ".repeat(36)).andExpect(status().isOk());

        mvc.perform(get("/api/registro-cambios").session(sesion))
                .andExpect(status().isOk())
                // Las entradas se ven solo al pedir ese tipo
                .andExpect(jsonPath("$[?(@.accion == 'ENTRAR')]").isEmpty())
                .andExpect(jsonPath("$[0].accion").value("CREAR_CONTRASENA"))
                .andExpect(jsonPath("$[?(@.accion == 'CREAR_USUARIO' && @.correo == 'jefatura@prueba.invalid')].rol").value("ROLE_ADMIN"))
                .andExpect(jsonPath("$[?(@.accion == 'GENERAR_ENLACE')].correo").value("jefatura@prueba.invalid"))
                .andExpect(jsonPath("$[?(@.accion == 'CREAR_CONTRASENA')].nombre").value("Ana Muñoz"));
        assertThat(registroRepo.findAll().toString()).doesNotContain(codigo, "ñññ");
    }

    @Test
    void crearUsuarioValidaLosDatos() throws Exception {
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        String[] malos = {
                "{\"nombre\": \"A\", \"roles\": [\"ROLE_APODERADO\"]}",
                "{\"nombre\": \"A\", \"telefono\": \"123\", \"roles\": [\"ROLE_APODERADO\"]}",
                "{\"nombre\": \"A\", \"correo\": \"a@prueba.invalid\", \"roles\": []}",
                "{\"nombre\": \"A\", \"correo\": \"a@prueba.invalid\", \"roles\": [\"ROLE_OTRO\"]}",
                "{\"nombre\": \"A\", \"correo\": \"a@prueba.invalid\", \"roles\": [\"ROLE_ASISTENTE_UNIDAD\"]}"};
        for (String malo : malos) {
            mvc.perform(json(post("/api/usuarios"), malo).session(sesion)).andExpect(status().isBadRequest());
        }
        mvc.perform(json(post("/api/usuarios"),
                        "{\"nombre\": \"A\", \"correo\": \"Jefatura@prueba.invalid\", \"roles\": [\"ROLE_APODERADO\"]}")
                        .session(sesion))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe una cuenta con ese correo"));
        mvc.perform(post("/api/usuarios/{id}/enlace", -1).session(sesion).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/usuarios").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].contrasena").isEmpty());
    }

    @Test
    void sinSesionEs401YSinCsrfEs403() throws Exception {
        mvc.perform(get("/api/sesion")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/otra")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/sesion").session(entrar("jefatura@prueba.invalid")))
                .andExpect(status().isForbidden());
    }

    @Test
    void entrarCambiaElIdDeSesionYSalirLaCierra() throws Exception {
        MockHttpSession previa = new MockHttpSession();
        String idPrevio = previa.getId();
        mvc.perform(json(post("/api/sesion"), credenciales("jefatura@prueba.invalid", CLAVE)).session(previa))
                .andExpect(status().isOk());
        assertThat(previa.getId()).isNotEqualTo(idPrevio);

        mvc.perform(delete("/api/sesion").session(previa).with(csrf())).andExpect(status().isNoContent());
        assertThat(previa.isInvalid()).isTrue();
    }

    @Test
    void apoderadoYTesoreroNoVenUsuariosNiRegistro() throws Exception {
        usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        usuario("tesorero@prueba.invalid", null, "ROLE_TESORERO");
        for (String correo : new String[]{"apoderado@prueba.invalid", "tesorero@prueba.invalid"}) {
            MockHttpSession sesion = entrar(correo);
            mvc.perform(get("/api/usuarios").session(sesion)).andExpect(status().isForbidden());
            mvc.perform(get("/api/registro-cambios").session(sesion)).andExpect(status().isForbidden());
            mvc.perform(post("/api/usuarios/{id}/enlace", admin.getId()).session(sesion).with(csrf()))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void elRolActivoMandaYSoloSeEligeUnoPropio() throws Exception {
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");

        cambiarRol(sesion, "ROLE_TESORERO").andExpect(status().isForbidden());
        cambiarRol(sesion, "ROLE_RESPONSABLE_UNIDAD").andExpect(status().isOk())
                .andExpect(jsonPath("$.unidad").value("Lobatos"));
        mvc.perform(get("/api/usuarios").session(sesion)).andExpect(status().isForbidden());
        login("jefatura@prueba.invalid", CLAVE).andExpect(jsonPath("$.rol").value("ROLE_RESPONSABLE_UNIDAD"));

        cambiarRol(sesion, "ROLE_ADMIN").andExpect(status().isOk());
        mvc.perform(get("/api/usuarios").session(sesion)).andExpect(status().isOk());
    }

    @Test
    void unDirigenteDeUnidadSoloInscribeEnLaSuya() throws Exception {
        Usuario apoderado = usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        usuario("sinunidad@prueba.invalid", null, "ROLE_ASISTENTE_UNIDAD");
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        cambiarRol(sesion, "ROLE_RESPONSABLE_UNIDAD");
        String cuerpo = "{\"id\": 999999, \"nombre\": \"Niño Prueba\"}";

        inscribir(sesion, cuerpo, unidad("Scouts"), apoderado).andExpect(status().isForbidden());
        inscribir(entrar("sinunidad@prueba.invalid"), cuerpo, unidad("Lobatos"), apoderado)
                .andExpect(status().isForbidden());
        inscribir(entrar("apoderado@prueba.invalid"), cuerpo, unidad("Lobatos"), apoderado)
                .andExpect(status().isForbidden());
        inscribir(sesion, cuerpo, unidad("Lobatos"), apoderado)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unidad").value("Lobatos"))
                .andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.not(999999)))
                .andExpect(jsonPath("$.apoderado.cuentaNueva").value(false));
    }

    @Test
    void cambiarLaContrasenaCierraSoloLasSesionesDeEsaPersona() throws Exception {
        usuario("otra@prueba.invalid", null, "ROLE_APODERADO");
        MockHttpSession una = entrar("jefatura@prueba.invalid");
        MockHttpSession dos = entrar("jefatura@prueba.invalid");
        MockHttpSession ajena = entrar("otra@prueba.invalid");
        cambiarRol(dos, "ROLE_RESPONSABLE_UNIDAD").andExpect(status().isOk());
        String codigo = enlaceService.crear(admin).split("codigo=")[1];

        contrasena("codigo-invalido", CLAVE).andExpect(status().isBadRequest());
        contrasena(codigo, "corta").andExpect(status().isBadRequest());
        for (MockHttpSession sesion : new MockHttpSession[]{una, dos, ajena}) {
            mvc.perform(get("/api/sesion").session(sesion)).andExpect(status().isOk());
        }

        contrasena(codigo, "otra-clave-de-prueba").andExpect(status().isNoContent());
        mvc.perform(get("/api/sesion").session(una)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sesion").session(dos)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sesion").session(ajena)).andExpect(status().isOk());
    }

    @Test
    void inscribirGuardaLaDeudaYQuedaEnElRegistroSinDatosPersonales() throws Exception {
        Usuario apoderado = usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        Unidad lobatos = unidad("Lobatos");
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        String cuerpo = "{\"nombre\": \"Zoila Ficticia\"}";

        String respuesta = inscribir(sesion, cuerpo, lobatos, apoderado)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(respuesta, "$.id")).longValue();

        var deudas = deudaRepo.findAll().stream().filter(d -> d.getBeneficiario().getId() == id).toList();
        assertThat(deudas).extracting(Deuda::getMesRef).allMatch(mes -> mes.matches("[0-9]{4}-[0-9]{2}"));
        assertThat(deudas).isNotEmpty();
        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().equals("INSCRIBIR_BENEFICIARIO"))
                .extracting(RegistroCambio::getRol, RegistroCambio::getDetalle)
                .containsExactly(tuple("ROLE_ADMIN",
                        "beneficiario " + id + ", unidad " + lobatos.getId() + ", apoderado " + apoderado.getId()));

        String repetido = inscribir(sesion, cuerpo, lobatos, apoderado)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ese beneficiario ya está inscrito con ese apoderado"))
                .andReturn().getResponse().getContentAsString();
        assertThat(repetido).doesNotContainIgnoringCase("sql").doesNotContainIgnoringCase("insert");
    }

    @Test
    void inscribirConDatosMalosRespondeElError() throws Exception {
        Usuario apoderado = usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        Unidad lobatos = unidad("Lobatos");
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        long id = inscrito(sesion, "Niño Prueba", lobatos, apoderado);

        for (String malo : new String[]{"{\"rut\": \"99000003-4\"}", "{\"nombre\": \" \", \"rut\": \"99000003-4\"}"}) {
            mvc.perform(json(put("/api/beneficiarios/" + id), malo).session(sesion))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(
                            "El nombre y el RUT son obligatorios, de hasta 255 caracteres"));
        }
        mvc.perform(json(post("/api/beneficiarios/inscribir"), ("{\"nombre\": \"Niño Prueba\", \"unidadId\": -1,"
                        + " \"apoderado\": {\"nombre\": \"Apoderado Prueba\", \"correo\": \"%s\"}}")
                        .formatted(apoderado.getEmail())).session(sesion))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("La unidad no existe"));
    }

    @Test
    void soloElAdministradorCreaUsuarios() throws Exception {
        String cuerpo = "{\"nombre\": \"A\", \"correo\": \"a@prueba.invalid\", \"roles\": [\"ROLE_ADMIN\"]}";
        for (String rol : new String[]{"ROLE_APODERADO", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO",
                "ROLE_ASISTENTE_GRUPO", "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD"}) {
            usuario(rol.toLowerCase() + "@prueba.invalid", null, rol);
            MockHttpSession sesion = entrar(rol + "@prueba.invalid");
            mvc.perform(json(post("/api/usuarios"), cuerpo).session(sesion)).andExpect(status().isForbidden());
            mvc.perform(post("/api/usuarios/{id}/enlace", admin.getId()).session(sesion).with(csrf()))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void quienPuedeInscribirSegunElRolDeGrupo() throws Exception {
        Usuario apoderado = usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        String[][] casos = {
                {"ROLE_TESORERO", "403", "Uno Prueba"}, {"ROLE_APODERADO", "403", "Dos Prueba"},
                {"ROLE_RESPONSABLE_GRUPO", "201", "Tres Prueba"}, {"ROLE_ASISTENTE_GRUPO", "201", "Cuatro Prueba"}};
        for (String[] caso : casos) {
            usuario(caso[0].toLowerCase() + "@prueba.invalid", null, caso[0]);
            String cuerpo = "{\"nombre\": \"%s\"}".formatted(caso[2]);
            inscribir(entrar(caso[0] + "@prueba.invalid"), cuerpo, unidad("Scouts"), apoderado)
                    .andExpect(status().is(Integer.parseInt(caso[1])));
        }
    }

    @Test
    void losTextosDemasiadoLargosSon400() throws Exception {
        Usuario apoderado = usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        String largo = "a".repeat(256);

        inscribir(sesion, "{\"nombre\": \"Ana %s\"}".formatted(largo), unidad("Scouts"), apoderado)
                .andExpect(status().isBadRequest());
        long id = inscrito(sesion, "Niño Prueba", unidad("Scouts"), apoderado);
        mvc.perform(json(put("/api/beneficiarios/" + id),
                        "{\"nombre\": \"A\", \"rut\": \"99000004-2\", \"direccion\": \"%s\"}".formatted(largo))
                        .session(sesion))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/usuarios"),
                        "{\"nombre\": \"%s\", \"telefono\": \"900000009\", \"roles\": [\"ROLE_APODERADO\"]}"
                                .formatted(largo)).session(sesion))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unAciertoReiniciaElContador() throws Exception {
        for (int i = 0; i < 4; i++) {
            login("jefatura@prueba.invalid", "mala-mala").andExpect(status().isUnauthorized());
        }
        assertThat(admin.getIntentosFallidos()).isEqualTo(4);

        login("jefatura@prueba.invalid", CLAVE).andExpect(status().isOk());
        assertThat(admin.getIntentosFallidos()).isZero();
    }

    @Test
    void elRutSeGuardaDeUnaSolaForma() throws Exception {
        Usuario apoderado = usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        Unidad lobatos = unidad("Lobatos");
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        long uno = inscrito(sesion, "Uno Prueba", lobatos, apoderado);
        long otro = inscrito(sesion, "Dos Prueba", lobatos, apoderado);

        ponerRut(sesion, uno, " 099.000.000-k ").andExpect(status().isNoContent());
        assertThat(beneficiarioRepo.existsByRut("99000000-K")).isTrue();
        for (String otraForma : new String[]{"99000000-K", "99000000k", "99.000.000-K"}) {
            ponerRut(sesion, otro, otraForma).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("Ya hay un beneficiario con ese RUT"));
        }
    }

    @Test
    void elRutInvalidoEs400() throws Exception {
        Usuario apoderado = usuario("apoderado@prueba.invalid", null, "ROLE_APODERADO");
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");
        long id = inscrito(sesion, "Niño Prueba", unidad("Lobatos"), apoderado);

        for (String malo : new String[]{"99000001-1", "99.000.001", "1-9", "1 2 3", "rut 99000001-8",
                "99000001-8x", "99/000/001-8"}) {
            ponerRut(sesion, id, malo).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("El RUT no es válido"));
        }
        // Vacío solo vale mientras no tenga uno guardado
        ponerRut(sesion, id, "99000001-8").andExpect(status().isNoContent());
        ponerRut(sesion, id, "").andExpect(status().isBadRequest());
    }

    @Test
    void verUsuariosYRegistroQuedaAnotado() throws Exception {
        MockHttpSession sesion = entrar("jefatura@prueba.invalid");

        mvc.perform(get("/api/usuarios").session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/api/registro-cambios").param("pagina", "1").session(sesion)).andExpect(status().isOk());

        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().startsWith("VER_"))
                .extracting(r -> r.getUsuario().getId(), RegistroCambio::getRol,
                        RegistroCambio::getAccion, RegistroCambio::getDetalle)
                .containsExactlyInAnyOrder(
                        tuple(admin.getId(), "ROLE_ADMIN", "VER_USUARIOS", null),
                        tuple(admin.getId(), "ROLE_ADMIN", "VER_REGISTRO", "página 1"));
    }

    @Test
    void unaConsultaRechazadaNoDejaRegistro() throws Exception {
        usuario("tesorero@prueba.invalid", null, "ROLE_TESORERO");
        MockHttpSession sesion = entrar("tesorero@prueba.invalid");
        long antes = registroRepo.count();

        mvc.perform(get("/api/usuarios").session(sesion)).andExpect(status().isForbidden());
        mvc.perform(get("/api/registro-cambios").session(sesion)).andExpect(status().isForbidden());

        assertThat(registroRepo.count()).isEqualTo(antes);
    }

    private ResultActions ponerRut(MockHttpSession sesion, long id, String rut) throws Exception {
        return mvc.perform(json(put("/api/beneficiarios/" + id),
                "{\"nombre\": \"Niño Prueba\", \"rut\": \"%s\"}".formatted(rut)).session(sesion));
    }

    private long inscrito(MockHttpSession sesion, String nombre, Unidad unidad, Usuario apoderado) throws Exception {
        String respuesta = inscribir(sesion, "{\"nombre\": \"%s\"}".formatted(nombre), unidad, apoderado)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(respuesta, "$.id")).longValue();
    }

    private Usuario usuario(String correo, String telefono, String... roles) {
        Usuario u = new Usuario();
        u.setNombre("Apoderado Prueba");
        u.setEmail(correo);
        u.setTelefono(telefono);
        u.setContrasena(encoder.encode(CLAVE));
        for (String rol : roles) {
            u.getRoles().add(roleRepo.findByNombre(rol).orElseThrow());
        }
        return usuarioRepo.save(u);
    }

    private Unidad unidad(String nombre) {
        return unidadRepo.findByNombre(nombre).orElseThrow();
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo).with(csrf());
    }

    private String credenciales(String usuario, String clave) {
        return "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(usuario, clave);
    }

    private ResultActions login(String usuario, String clave) throws Exception {
        return mvc.perform(json(post("/api/sesion"), credenciales(usuario, clave)));
    }

    private MockHttpSession entrar(String usuario) throws Exception {
        return (MockHttpSession) login(usuario, CLAVE).andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private ResultActions contrasena(String codigo, String clave) throws Exception {
        return mvc.perform(json(post("/api/contrasena"),
                "{\"codigo\": \"%s\", \"contrasena\": \"%s\"}".formatted(codigo, clave)));
    }

    private ResultActions cambiarRol(MockHttpSession sesion, String rol) throws Exception {
        return mvc.perform(json(put("/api/sesion/rol"), "{\"rol\": \"%s\"}".formatted(rol)).session(sesion));
    }

    private ResultActions inscribir(MockHttpSession sesion, String cuerpo, Unidad unidad, Usuario apoderado)
            throws Exception {
        String completo = cuerpo.substring(0, cuerpo.lastIndexOf('}'))
                + ", \"unidadId\": %d".formatted(unidad.getId())
                + ", \"apoderado\": {\"nombre\": \"Apoderado Prueba\", \"correo\": \"%s\"}}".formatted(apoderado.getEmail());
        return mvc.perform(json(post("/api/beneficiarios/inscribir"), completo).session(sesion));
    }
}
