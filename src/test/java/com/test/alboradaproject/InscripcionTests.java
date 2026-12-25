package com.test.alboradaproject;

import com.jayway.jsonpath.JsonPath;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Role;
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
import org.springframework.transaction.annotation.Transactional;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InscripcionTests {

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
    private EnlaceAccesoRepository enlaceRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private PasswordEncoder encoder;

    private MockHttpSession admin;

    @BeforeEach
    void entrarComoAdmin() throws Exception {
        usuario("jefatura@prueba.invalid", null, "ROLE_ADMIN");
        admin = entrar("jefatura@prueba.invalid");
    }

    @Test
    void deInscribirConCuentaNuevaHastaEntrarComoApoderado() throws Exception {
        String cuerpo = """
                {"nombre": "Zoila Ficticia", "unidadId": %d,
                 "roles": ["ROLE_ADMIN"],
                 "apoderado": {"nombre": "Ramona Inventada", "telefono": "9 0000 0011", "roles": ["ROLE_ADMIN"]}}
                """.formatted(unidad("Lobatos").getId());

        String respuesta = enviar(admin, cuerpo)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apoderado.nombre").value("Ramona Inventada"))
                .andExpect(jsonPath("$.apoderado.cuentaNueva").value(true))
                .andExpect(jsonPath("$.apoderado.aviso").isEmpty())
                .andReturn().getResponse().getContentAsString();
        String enlace = JsonPath.read(respuesta, "$.apoderado.enlace");
        String whatsapp = JsonPath.read(respuesta, "$.apoderado.whatsapp");
        long id = ((Number) JsonPath.read(respuesta, "$.id")).longValue();

        Usuario cuenta = usuarioRepo.findByTelefono("+56900000011").orElseThrow();
        assertThat(cuenta.getRoles()).extracting(Role::getNombre).containsExactly("ROLE_APODERADO");
        assertThat(beneficiarioRepo.findById(id).orElseThrow().getApoderados()).containsExactly(cuenta);
        assertThat(whatsapp).startsWith("https://wa.me/56900000011?text=");
        assertThat(registroRepo.findAll())
                .extracting(RegistroCambio::getAccion)
                .contains("CREAR_USUARIO", "GENERAR_ENLACE", "INSCRIBIR_BENEFICIARIO");
        String codigo = enlace.split("codigo=")[1];
        assertThat(registroRepo.findAll()).extracting(RegistroCambio::getDetalle).filteredOn(d -> d != null)
                .noneMatch(d -> d.contains("Zoila") || d.contains("Ramona") || d.contains("900000011") || d.contains(codigo));

        enviar(new MockHttpSession(), "/api/contrasena",
                "{\"codigo\": \"%s\", \"contrasena\": \"%s\"}".formatted(codigo, CLAVE))
                .andExpect(status().isNoContent());
        login("900000011").andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("ROLE_APODERADO"));
    }

    @Test
    void unHermanoQuedaConLaMismaCuentaYSinEnlace() throws Exception {
        Usuario cuenta = usuario("mama@prueba.invalid", "+56900000012", "ROLE_APODERADO");
        long usuarios = usuarioRepo.count();
        long enlaces = enlaceRepo.count();

        String[][] casos = {
                {"Uno Prueba", "\"correo\": \"Mama@prueba.invalid\""},
                {"Dos Prueba", "\"telefono\": \"900000012\""}};
        for (String[] caso : casos) {
            inscribir(admin, caso[0], "\"nombre\": \"ana  Pruéba\", " + caso[1])
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.apoderado.nombre").value(cuenta.getNombre()))
                    .andExpect(jsonPath("$.apoderado.cuentaNueva").value(false))
                    .andExpect(jsonPath("$.apoderado.enlace").isEmpty())
                    .andExpect(jsonPath("$.apoderado.whatsapp").isEmpty())
                    .andExpect(jsonPath("$.apoderado.aviso").isNotEmpty());
        }

        assertThat(usuarioRepo.count()).isEqualTo(usuarios);
        assertThat(enlaceRepo.count()).isEqualTo(enlaces);
    }

    @Test
    void elContactoDeOtraPersonaNoSeLiga() throws Exception {
        // Como si otra familia hubiera escrito por error este celular en su cuenta
        Usuario otra = usuario("otra@prueba.invalid", "+56900000020", "ROLE_RESPONSABLE_UNIDAD");
        otra.setUnidad(unidad("Scouts"));
        otra.setNombre("María de la Fuente Prueba");
        long beneficiarios = beneficiarioRepo.count();

        for (String nombre : new String[]{"Juan de la Cruz", "María Inventada"}) {
            inscribir(admin, "Niño Ficticio", "\"nombre\": \"" + nombre + "\", \"telefono\": \"900000020\"")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("Ese celular o correo ya lo usa otra persona. "
                            + "Revísalo con la familia o pídele ayuda al administrador"));
        }

        assertThat(beneficiarioRepo.count()).isEqualTo(beneficiarios);
        assertThat(otra.getRoles()).extracting(Role::getNombre).containsExactly("ROLE_RESPONSABLE_UNIDAD");
        inscribir(admin, "Niño Ficticio", "\"nombre\": \"Maria Fuente\", \"telefono\": \"900000020\"")
                .andExpect(status().isCreated());
    }

    @Test
    void unDirigenteConCuentaRecibeElRolDeApoderado() throws Exception {
        Usuario dirigente = usuario("dirigente@prueba.invalid", null, "ROLE_RESPONSABLE_UNIDAD");
        dirigente.setUnidad(unidad("Scouts"));
        String hash = dirigente.getContrasena();

        inscribir(admin, "Niño Prueba", "\"nombre\": \"Ana Prueba\", \"correo\": \"dirigente@prueba.invalid\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apoderado.enlace").isEmpty());

        assertThat(dirigente.getRoles()).extracting(Role::getNombre)
                .containsExactlyInAnyOrder("ROLE_RESPONSABLE_UNIDAD", "ROLE_APODERADO");
        assertThat(dirigente.getContrasena()).isEqualTo(hash);
        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().equals("AGREGAR_ROL"))
                .extracting(RegistroCambio::getDetalle)
                .containsExactly("usuario " + dirigente.getId() + ", rol ROLE_APODERADO");
    }

    @Test
    void correoYTelefonoQueNoCalzanSon409() throws Exception {
        usuario("uno@prueba.invalid", "+56900000013", "ROLE_APODERADO");
        Usuario soloCorreo = usuario("dos@prueba.invalid", null, "ROLE_APODERADO");

        // Dos cuentas distintas, o un dato que no calza con la cuenta: la respuesta es la misma
        String[] casos = {
                "\"correo\": \"dos@prueba.invalid\", \"telefono\": \"900000013\"",
                "\"correo\": \"uno@prueba.invalid\", \"telefono\": \"900000099\"",
                "\"correo\": \"nadie@prueba.invalid\", \"telefono\": \"900000013\""};
        Set<String> respuestas = new HashSet<>();
        for (String contacto : casos) {
            respuestas.add(inscribir(admin, "Niño Prueba", "\"nombre\": \"Ana Prueba\", " + contacto)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail")
                            .value("El correo y el teléfono no corresponden a una misma cuenta"))
                    .andReturn().getResponse().getContentAsString());
        }
        assertThat(respuestas).hasSize(1);

        inscribir(admin, "Niño Prueba", "\"nombre\": \"Ana Prueba\", \"correo\": \"dos@prueba.invalid\", \"telefono\": \"900000014\"")
                .andExpect(status().isCreated());
        assertThat(soloCorreo.getTelefono()).isNull();
    }

    @Test
    void unaCuentaInactivaEs400() throws Exception {
        usuario("inactivo@prueba.invalid", null, "ROLE_APODERADO").setActivo(false);

        inscribir(admin, "Niño Prueba", "\"nombre\": \"Ana Prueba\", \"correo\": \"inactivo@prueba.invalid\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La cuenta del apoderado está inactiva"));
    }

    @Test
    void losDatosQueFaltanSon400() throws Exception {
        long id = unidad("Lobatos").getId();
        String base = "{\"nombre\": \"Ana Prueba\", \"unidadId\": " + id;
        String apoderado = ", \"apoderado\": {\"nombre\": \"Rosa Prueba\", \"telefono\": \"900000015\"}}";
        String sinNombre = "Escribe el nombre y el apellido del ";
        String[][] casos = {
                {"{\"unidadId\": " + id + apoderado, sinNombre + "beneficiario"},
                {"{\"nombre\": \" Ana \", \"unidadId\": " + id + apoderado, sinNombre + "beneficiario"},
                {base + "}", "Faltan los datos del apoderado"},
                {base + ", \"apoderado\": {\"telefono\": \"900000015\"}}", sinNombre + "apoderado"},
                {base + ", \"apoderado\": {\"nombre\": \"Rosa\", \"telefono\": \"900000015\"}}", sinNombre + "apoderado"},
                {base + ", \"apoderado\": {\"nombre\": \"Rosa Prueba\"}}", "Ingresa un correo o un teléfono"},
                {base + ", \"apoderado\": {\"nombre\": \"Rosa Prueba\", \"correo\": \"\", \"telefono\": \" \"}}",
                        "Ingresa un correo o un teléfono"}};

        for (String[] caso : casos) {
            enviar(admin, caso[0]).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(caso[1]));
        }
        assertThat(usuarioRepo.findByTelefono("+56900000015")).isEmpty();
    }

    @Test
    void sinUnidadEs400() throws Exception {
        enviar(admin, """
                {"nombre": "Ana Prueba", "apoderado": {"nombre": "Rosa Prueba", "telefono": "900000015"}}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La unidad es obligatoria"));
    }

    @Test
    void sinRutQuedanCreadosYElSegundoNoChoca() throws Exception {
        long deudas = deudaRepo.count();
        long enlaces = enlaceRepo.count();

        for (String nombre : new String[]{"Ana Prueba", "Beto Prueba"}) {
            String respuesta = enviar(admin, """
                    {"nombre": "%s", "unidadId": %d,
                     "apoderado": {"nombre": "Rosa Prueba", "correo": "%s@prueba.invalid"}}
                    """.formatted(nombre, unidad("Scouts").getId(), nombre.substring(0, 3).strip()))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            long id = ((Number) JsonPath.read(respuesta, "$.id")).longValue();
            var guardado = beneficiarioRepo.findById(id).orElseThrow();
            assertThat(guardado.getRut()).isNull();
            assertThat(guardado.getFechaNacimiento()).isNull();
            assertThat(deudaRepo.findByBeneficiarioId(id)).isNotEmpty();
        }
        assertThat(enlaceRepo.count()).isEqualTo(enlaces + 2);
        assertThat(deudaRepo.count()).isGreaterThan(deudas);
    }

    @Test
    void elMismoNombreConElMismoApoderadoEs409SinCobrosNuevos() throws Exception {
        String apoderado = "\"nombre\": \"Rosa Prueba\", \"telefono\": \"900000018\"";
        inscribir(admin, "José  Muñoz", apoderado).andExpect(status().isCreated());
        long deudas = deudaRepo.count();
        long beneficiarios = beneficiarioRepo.count();

        inscribir(admin, " jose MUÑOZ ", apoderado).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ese beneficiario ya está inscrito con ese apoderado"));
        assertThat(deudaRepo.count()).isEqualTo(deudas);
        assertThat(beneficiarioRepo.count()).isEqualTo(beneficiarios);

        // Muñoz y Munoz no son el mismo apellido
        inscribir(admin, "José Munoz", apoderado).andExpect(status().isCreated());
    }

    @Test
    void elWhatsappAlInscribirDiceAQuienYAlReenviarEsElDeSiempre() throws Exception {
        String respuesta = inscribir(admin, "Zoila Ficticia",
                "\"nombre\": \"Ramona Inventada\", \"telefono\": \"900000019\"")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String enlace = JsonPath.read(respuesta, "$.apoderado.enlace");
        assertThat(mensaje(JsonPath.read(respuesta, "$.apoderado.whatsapp"))).isEqualTo("Hola Ramona. Inscribimos a "
                + "Zoila Ficticia en Scouts del grupo Alborada. Entra aquí para crear tu contraseña y completar sus "
                + "datos (el enlace dura 48 horas y sirve una sola vez): " + enlace);

        String otra = enviar(admin, "/api/usuarios/" + usuarioRepo.findByTelefono("+56900000019").orElseThrow()
                .getId() + "/enlace", "").andReturn().getResponse().getContentAsString();
        assertThat(mensaje(JsonPath.read(otra, "$.whatsapp"))).startsWith(
                "Hola Ramona Inventada, crea tu contraseña de Alborada con este enlace ");
    }

    private String mensaje(String whatsapp) {
        return URLDecoder.decode(whatsapp.substring(whatsapp.indexOf("?text=") + 6), StandardCharsets.UTF_8);
    }

    @Test
    void unDirigenteQueNuncaEligioRolSigueEntrandoConElSuyo() throws Exception {
        usuario("dirigente@prueba.invalid", null, "ROLE_RESPONSABLE_UNIDAD").setUnidad(unidad("Scouts"));

        inscribir(admin, "Niño Prueba", "\"nombre\": \"Ana Prueba\", \"correo\": \"dirigente@prueba.invalid\"")
                .andExpect(status().isCreated());

        login("dirigente@prueba.invalid").andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ROLE_RESPONSABLE_UNIDAD"));
    }

    @Test
    void sinPermisoEs403YNoSeCreaNada() throws Exception {
        usuario("lobatos@prueba.invalid", null, "ROLE_RESPONSABLE_UNIDAD").setUnidad(unidad("Lobatos"));
        usuario("tesorero@prueba.invalid", null, "ROLE_TESORERO");
        usuario("apoderado@prueba.invalid", "+56900000016", "ROLE_APODERADO");
        long usuarios = usuarioRepo.count();
        long beneficiarios = beneficiarioRepo.count();

        for (String correo : new String[]{"lobatos", "tesorero", "apoderado"}) {
            MockHttpSession sesion = entrar(correo + "@prueba.invalid");
            // Responde igual con un teléfono nuevo que con uno que ya tiene cuenta
            for (String telefono : new String[]{"900000017", "900000016"}) {
                inscribir(sesion, "Niño Prueba", "\"nombre\": \"Ana Prueba\", \"telefono\": \"" + telefono + "\"")
                        .andExpect(status().isForbidden());
            }
        }

        assertThat(usuarioRepo.count()).isEqualTo(usuarios);
        assertThat(beneficiarioRepo.count()).isEqualTo(beneficiarios);
    }

    private ResultActions inscribir(MockHttpSession sesion, String nombre, String apoderado) throws Exception {
        return enviar(sesion, """
                {"nombre": "%s", "unidadId": %d, "apoderado": {%s}}
                """.formatted(nombre, unidad("Scouts").getId(), apoderado));
    }

    private ResultActions enviar(MockHttpSession sesion, String cuerpo) throws Exception {
        return enviar(sesion, "/api/beneficiarios/inscribir", cuerpo);
    }

    private ResultActions enviar(MockHttpSession sesion, String ruta, String cuerpo) throws Exception {
        return mvc.perform(post(ruta).session(sesion).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions login(String usuario) throws Exception {
        return enviar(new MockHttpSession(), "/api/sesion",
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(usuario, CLAVE));
    }

    private MockHttpSession entrar(String usuario) throws Exception {
        return (MockHttpSession) login(usuario).andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private Usuario usuario(String correo, String telefono, String rol) {
        Usuario u = new Usuario();
        u.setNombre("Ana Prueba de " + correo);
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
