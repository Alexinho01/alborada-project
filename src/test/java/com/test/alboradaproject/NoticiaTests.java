package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Noticia;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.ApoderadoService;
import com.test.alboradaproject.services.BeneficiarioService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class NoticiaTests {

    private static final String CLAVE = "clave-de-prueba";
    private static final String[] DE_GRUPO = {"ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO",
            "ROLE_ASISTENTE_GRUPO"};
    private static final String[] DE_UNIDAD = {"ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD"};

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RelojDePrueba.Reloj reloj;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private ApoderadoService apoderadoService;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private NoticiaRepository noticiaRepo;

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
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory fabrica;

    private Usuario admin;
    private int cuentas;

    @BeforeEach
    void crearAdmin() {
        admin = usuario("jefatura", "ROLE_ADMIN");
        reloj.fijar("2026-05-10");
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void cadaRolDeDirigenteYTesoreroLeeLoQueLeToca() throws Exception {
        sembrar();

        for (String rol : DE_GRUPO) {
            assertThat(titulos(como(rol))).containsExactly("Lobatos", "Scouts", "Grupo");
        }
        for (String rol : DE_UNIDAD) {
            assertThat(titulos(como(rol, "Scouts"))).containsExactly("Scouts", "Grupo");
            assertThat(titulos(como(rol))).containsExactly("Grupo");
        }
        mvc.perform(get("/api/noticias")).andExpect(status().isUnauthorized());
    }

    @Test
    void elApoderadoLeeSegunSusBeneficiariosActivos() throws Exception {
        sembrar();
        long uno = inscribir("99000090-5", "Scouts", "900000031");
        inscribir("99000091-3", "Scouts", "900000031");
        MockHttpSession apoderado = entrar("900000031");
        assertThat(titulos(apoderado)).containsExactly("Scouts", "Grupo");

        inscribir("99000092-1", "Lobatos", "900000031");
        assertThat(titulos(apoderado)).containsExactly("Lobatos", "Scouts", "Grupo");

        apoderadoService.agregar(uno, new ApoderadoRequest("Apoderado Prueba", null, "900000032"), admin.getId(), "ROLE_ADMIN");
        entityManager.flush();
        MockHttpSession segundo = entrar("900000032");
        assertThat(titulos(segundo)).containsExactly("Scouts", "Grupo");

        beneficiarioRepo.findById(uno).orElseThrow().setActivo(false);
        assertThat(titulos(segundo)).containsExactly("Grupo");
        assertThat(titulos(apoderado)).containsExactly("Lobatos", "Scouts", "Grupo");
        beneficiarioRepo.findById(uno).orElseThrow().setActivo(true);
        assertThat(titulos(segundo)).containsExactly("Scouts", "Grupo");

        assertThat(titulos(como("ROLE_APODERADO"))).containsExactly("Grupo");
    }

    @Test
    void elDirigenteDeUnidadPublicaSoloEnLaSuya() throws Exception {
        for (String rol : DE_UNIDAD) {
            MockHttpSession sesion = como(rol, "Scouts");
            publicar(sesion, "Sin decirla", null).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.unidad").value("Scouts"));
            publicar(sesion, "La suya", unidad("Scouts")).andExpect(status().isCreated());
            publicar(sesion, "Ajena", unidad("Lobatos")).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail").value("No tienes permiso para publicar ahí"));
            publicar(sesion, "Inexistente", -1L).andExpect(status().isForbidden());
            publicar(como(rol), "Sin unidad", null).andExpect(status().isForbidden());
        }
        assertThat(noticiaRepo.findAll()).hasSize(4).allMatch(n -> n.getUnidad().getNombre().equals("Scouts"));
    }

    @Test
    void losDeGrupoPublicanDondeQuieranYElApoderadoNo() throws Exception {
        for (String rol : DE_GRUPO) {
            MockHttpSession sesion = como(rol);
            publicar(sesion, "Al grupo", null).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.unidad").isEmpty())
                    .andExpect(jsonPath("$.autor").value(rol.toLowerCase()))
                    .andExpect(jsonPath("$.fecha").value("2026-05-10T12:00:00"))
                    .andExpect(jsonPath("$.puedeCorregir").value(true));
            publicar(sesion, "A una unidad", unidad("Lobatos")).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.unidad").value("Lobatos"));
            publicar(sesion, "Inexistente", -1L).andExpect(status().isNotFound());
        }
        publicar(como("ROLE_APODERADO"), "No", null).andExpect(status().isForbidden());
        publicar(como("ROLE_APODERADO"), "No", unidad("Scouts")).andExpect(status().isForbidden());
        assertThat(noticiaRepo.count()).isEqualTo(8);
    }

    @Test
    void corrigeSoloElAutorYQuitaElAutorOElAdministrador() throws Exception {
        MockHttpSession autora = como("ROLE_RESPONSABLE_UNIDAD", "Scouts");
        long deUnidad = crear(autora, "De unidad", null);
        long deGrupo = crear(como("ROLE_TESORERO"), "De grupo", null);
        long ajena = crear(como("ROLE_TESORERO"), "De lobatos", unidad("Lobatos"));

        for (String rol : DE_GRUPO) {
            MockHttpSession otro = como(rol + "2", rol, null);
            corregir(otro, deUnidad, "Cambio").andExpect(status().isForbidden());
            if (!rol.equals("ROLE_ADMIN")) {
                quitar(otro, deUnidad).andExpect(status().isForbidden());
            }
        }
        for (String rol : DE_UNIDAD) {
            MockHttpSession otro = como(rol + "2", rol, "Scouts");
            for (long id : new long[]{deUnidad, deGrupo}) {
                corregir(otro, id, "Cambio").andExpect(status().isForbidden());
                quitar(otro, id).andExpect(status().isForbidden());
            }
            // Cambiando el id: lo que no puede leer responde igual que lo que no existe
            for (long id : new long[]{ajena, -1}) {
                corregir(otro, id, "Cambio").andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.detail").value("El aviso no existe"));
                quitar(otro, id).andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.detail").value("El aviso no existe"));
            }
        }
        MockHttpSession apoderado = como("ROLE_APODERADO");
        corregir(apoderado, deGrupo, "Cambio").andExpect(status().isForbidden());
        quitar(apoderado, deGrupo).andExpect(status().isForbidden());
        corregir(apoderado, deUnidad, "Cambio").andExpect(status().isNotFound());
        quitar(apoderado, ajena).andExpect(status().isNotFound());

        corregir(autora, deUnidad, "Corregida").andExpect(status().isOk());
        quitar(como("ROLE_ADMIN"), deGrupo).andExpect(status().isNoContent());
        quitar(autora, deUnidad).andExpect(status().isNoContent());
        for (long id : new long[]{deUnidad, deGrupo}) {
            corregir(como("ROLE_ADMIN"), id, "Revivir").andExpect(status().isNotFound());
            quitar(como("ROLE_ADMIN"), id).andExpect(status().isNotFound());
        }
        assertThat(titulos(como("ROLE_ADMIN"))).containsExactly("De lobatos");
        assertThat(noticiaRepo.count()).isEqualTo(3);
    }

    @Test
    void alCambiarDeRolODeUnidadCambiaLoQueSePuede() throws Exception {
        sembrar();
        long hijo = inscribir("99000090-5", "Lobatos", "900000031");
        assertThat(hijo).isPositive();
        Usuario persona = usuarioRepo.findByTelefono("+56900000031").orElseThrow();
        persona.setUnidad(unidadRepo.findByNombre("Scouts").orElseThrow());
        persona.getRoles().add(roleRepo.findByNombre("ROLE_RESPONSABLE_UNIDAD").orElseThrow());
        MockHttpSession sesion = entrar("900000031");
        cambiarRol(sesion, "ROLE_RESPONSABLE_UNIDAD");
        long propia = crear(sesion, "Mía", null);
        assertThat(titulos(sesion)).containsExactly("Mía", "Scouts", "Grupo");
        mvc.perform(get("/api/noticias").session(sesion))
                .andExpect(jsonPath("$[0].puedeCorregir").value(true))
                .andExpect(jsonPath("$[0].puedeQuitar").value(true))
                .andExpect(jsonPath("$[1].puedeCorregir").value(false))
                .andExpect(jsonPath("$[1].puedeQuitar").value(false));

        cambiarRol(sesion, "ROLE_APODERADO");
        assertThat(titulos(sesion)).containsExactly("Lobatos", "Grupo");
        publicar(sesion, "No", null).andExpect(status().isForbidden());
        corregir(sesion, propia, "No").andExpect(status().isNotFound());

        // De apoderado de un scout la lee, pero sigue sin poder tocarla
        inscribir("99000091-3", "Scouts", "900000031");
        mvc.perform(get("/api/noticias").session(sesion))
                .andExpect(jsonPath("$[0].titulo").value("Mía"))
                .andExpect(jsonPath("$[0].puedeCorregir").value(false))
                .andExpect(jsonPath("$[0].puedeQuitar").value(false));
        corregir(sesion, propia, "No").andExpect(status().isForbidden());
        quitar(sesion, propia).andExpect(status().isForbidden());

        cambiarRol(sesion, "ROLE_RESPONSABLE_UNIDAD");
        persona.setUnidad(unidadRepo.findByNombre("Pioneros").orElseThrow());
        assertThat(titulos(sesion)).containsExactly("Grupo");
        corregir(sesion, propia, "No").andExpect(status().isNotFound());
        quitar(sesion, propia).andExpect(status().isNotFound());
    }

    @Test
    void elAdministradorVeQueSoloPuedeQuitarLasAjenas() throws Exception {
        crear(como("ROLE_TESORERO"), "Ajena", null);

        mvc.perform(get("/api/noticias").session(como("ROLE_ADMIN")))
                .andExpect(jsonPath("$[0].puedeCorregir").value(false))
                .andExpect(jsonPath("$[0].puedeQuitar").value(true));
    }

    @Test
    void elTituloYElTextoSeRecortanYTienenLargoMaximo() throws Exception {
        MockHttpSession sesion = como("ROLE_TESORERO");
        String[][] malos = {{"", "x"}, {"   ", "x"}, {"x", ""}, {"x", " \\n \\t "},
                {"x".repeat(101), "x"}, {"x", "x".repeat(2001)}};
        for (String[] malo : malos) {
            enviar(sesion, post("/api/noticias"), "{\"titulo\": \"%s\", \"texto\": \"%s\"}".formatted(malo[0], malo[1]))
                    .andExpect(status().isBadRequest());
        }
        enviar(sesion, post("/api/noticias"), "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El título es obligatorio, de hasta 100 caracteres"));
        assertThat(noticiaRepo.count()).isZero();

        enviar(sesion, post("/api/noticias"), "{\"titulo\": \" %s \", \"texto\": \"%s\"}"
                .formatted("x".repeat(100), "y".repeat(2000))).andExpect(status().isCreated());
        long id = crearCon(sesion, "  Aviso  ", "\\n Primera\\n\\nSegunda <b>tal cual</b> \\n ");

        Noticia noticia = noticiaRepo.findById(id).orElseThrow();
        assertThat(noticia.getTitulo()).isEqualTo("Aviso");
        assertThat(noticia.getTexto()).isEqualTo("Primera\n\nSegunda <b>tal cual</b>");
        corregir(sesion, id, "   ").andExpect(status().isBadRequest());
        assertThat(noticia.getTitulo()).isEqualTo("Aviso");
    }

    @Test
    void corregirNoCambiaFechaAutorNiUnidadYTodoQuedaRegistrado() throws Exception {
        MockHttpSession sesion = como("ROLE_TESORERO");
        long id = crear(sesion, "Antes", unidad("Scouts"));
        reloj.fijar("2026-06-01");

        enviar(sesion, put("/api/noticias/" + id), "{\"titulo\": \"Antes\", \"texto\": \"otro\", \"unidadId\": %d}"
                .formatted(unidad("Lobatos"))).andExpect(status().isOk());
        corregir(sesion, id, "Después").andExpect(status().isOk());
        quitar(sesion, id).andExpect(status().isNoContent());

        Noticia noticia = noticiaRepo.findById(id).orElseThrow();
        assertThat(noticia.getFecha().toString()).isEqualTo("2026-05-10T12:00");
        assertThat(noticia.getUnidad().getNombre()).isEqualTo("Scouts");
        assertThat(noticia.getAutor().getNombre()).isEqualTo("role_tesorero");
        assertThat(noticia.isEliminada()).isTrue();
        String base = "noticia " + id + ", unidad " + unidad("Scouts");
        assertThat(registroRepo.findAll()).filteredOn(r -> r.getAccion().endsWith("_NOTICIA"))
                .extracting(r -> r.getAccion() + ": " + r.getDetalle())
                .containsExactlyInAnyOrder("PUBLICAR_NOTICIA: " + base, "CORREGIR_NOTICIA: " + base,
                        "CORREGIR_NOTICIA: " + base + ", título anterior: Antes", "QUITAR_NOTICIA: " + base);
    }

    @Test
    void lasNuevasVanPrimeroDe20En20SinDatosDelAutor() throws Exception {
        Usuario autora = usuario("autora", "ROLE_TESORERO");
        autora.setTelefono("+56900000099");
        MockHttpSession sesion = entrar(autora.getEmail());
        for (int i = 1; i <= 21; i++) {
            crear(sesion, "Noticia " + i, null);
        }
        reloj.fijar("2026-05-09");
        crear(sesion, "La más antigua", null);

        String primera = texto(mvc.perform(get("/api/noticias").session(sesion)));
        assertThat(primera).contains("\"autor\":\"autora\"").doesNotContain("@", "900000099", "correo", "telefono", "Id\"");
        mvc.perform(get("/api/noticias").session(sesion))
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].titulo").value("Noticia 21"))
                .andExpect(jsonPath("$[19].titulo").value("Noticia 2"));
        mvc.perform(get("/api/noticias?pagina=1").session(sesion))
                .andExpect(jsonPath("$[*].titulo").value(org.hamcrest.Matchers.contains("Noticia 1", "La más antigua")));
        mvc.perform(get("/api/noticias?pagina=2").session(sesion)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/noticias?pagina=-1").session(sesion)).andExpect(status().isBadRequest());
    }

    @Test
    void sinSesionOSinCsrfNoSeCambiaNada() throws Exception {
        MockHttpSession sesion = como("ROLE_TESORERO");
        long id = crear(sesion, "Aviso", null);
        String cuerpo = "{\"titulo\": \"x\", \"texto\": \"x\"}";
        for (MockHttpServletRequestBuilder pedido : List.of(post("/api/noticias"), put("/api/noticias/" + id),
                delete("/api/noticias/" + id))) {
            mvc.perform(pedido.session(sesion).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isForbidden());
        }
        MockHttpSession nadie = new MockHttpSession();
        enviar(nadie, post("/api/noticias"), cuerpo).andExpect(status().isUnauthorized());
        enviar(nadie, put("/api/noticias/" + id), cuerpo).andExpect(status().isUnauthorized());
        enviar(nadie, delete("/api/noticias/" + id), cuerpo).andExpect(status().isUnauthorized());
        assertThat(titulos(sesion)).containsExactly("Aviso");
    }

    @Test
    void laListaHaceLasMismasConsultasConMasNoticias() throws Exception {
        sembrar();
        inscribir("99000090-5", "Scouts", "900000031");
        MockHttpSession apoderado = entrar("900000031");
        long antes = consultas(apoderado);

        crear(como("ROLE_ADMIN"), "Otra", unidad("Scouts"));
        crear(como("ROLE_ASISTENTE_GRUPO"), "Y otra", null);

        assertThat(consultas(apoderado)).isEqualTo(antes);
    }

    private long consultas(MockHttpSession sesion) throws Exception {
        entityManager.flush();
        entityManager.clear();
        Statistics estadisticas = fabrica.unwrap(SessionFactory.class).getStatistics();
        estadisticas.setStatisticsEnabled(true);
        estadisticas.clear();
        mvc.perform(get("/api/noticias").session(sesion)).andExpect(status().isOk());
        long total = estadisticas.getPrepareStatementCount();
        estadisticas.setStatisticsEnabled(false);
        assertThat(total).isPositive();
        return total;
    }

    // Una al grupo, una a Scouts y una a Lobatos
    private void sembrar() throws Exception {
        MockHttpSession sesion = como("tesoreria", "ROLE_TESORERO", null);
        crear(sesion, "Grupo", null);
        crear(sesion, "Scouts", unidad("Scouts"));
        crear(sesion, "Lobatos", unidad("Lobatos"));
    }

    private ResultActions publicar(MockHttpSession sesion, String titulo, Long unidadId) throws Exception {
        return enviar(sesion, post("/api/noticias"),
                "{\"titulo\": \"%s\", \"texto\": \"texto\", \"unidadId\": %d}".formatted(titulo, unidadId));
    }

    private long crear(MockHttpSession sesion, String titulo, Long unidadId) throws Exception {
        return id(publicar(sesion, titulo, unidadId));
    }

    private long crearCon(MockHttpSession sesion, String titulo, String texto) throws Exception {
        return id(enviar(sesion, post("/api/noticias"),
                "{\"titulo\": \"%s\", \"texto\": \"%s\"}".formatted(titulo, texto)));
    }

    private long id(ResultActions respuesta) throws Exception {
        String cuerpo = respuesta.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private ResultActions corregir(MockHttpSession sesion, long id, String titulo) throws Exception {
        return enviar(sesion, put("/api/noticias/" + id), "{\"titulo\": \"%s\", \"texto\": \"texto\"}".formatted(titulo));
    }

    private ResultActions quitar(MockHttpSession sesion, long id) throws Exception {
        return enviar(sesion, delete("/api/noticias/" + id), "");
    }

    private ResultActions enviar(MockHttpSession sesion, MockHttpServletRequestBuilder pedido, String cuerpo)
            throws Exception {
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private List<String> titulos(MockHttpSession sesion) throws Exception {
        return com.jayway.jsonpath.JsonPath.read(texto(mvc.perform(get("/api/noticias").session(sesion))), "$[*].titulo");
    }

    private String texto(ResultActions respuesta) throws Exception {
        return respuesta.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private long inscribir(String rut, String unidad, String telefono) {
        long id = Inscribir.completo(beneficiarioService, beneficiarioRepo, "Niño", rut, null,
                unidad(unidad), new ApoderadoRequest("Apoderado Prueba", null, telefono),
                admin.getId());
        // Como si la familia ya hubiera completado al nuevo: si no, quedaría bloqueada
        Completar.alEntrar(usuarioRepo, beneficiarioRepo, telefono);
        entityManager.flush();
        return id;
    }

    private Long unidad(String nombre) {
        return unidadRepo.findByNombre(nombre).orElseThrow().getId();
    }

    private MockHttpSession como(String rol) throws Exception {
        return como(rol.toLowerCase(), rol, null);
    }

    private MockHttpSession como(String rol, String unidad) throws Exception {
        return como(unidad.toLowerCase() + rol.toLowerCase(), rol, unidad);
    }

    private MockHttpSession como(String nombre, String rol, String unidad) throws Exception {
        String clave = nombre.toLowerCase();
        Usuario u = usuarioRepo.findByEmail(clave + "@prueba.invalid").orElseGet(() -> usuario(clave, rol));
        if (unidad != null) {
            u.setUnidad(unidadRepo.findByNombre(unidad).orElseThrow());
        }
        return entrar(u.getEmail());
    }

    // Con correo o teléfono; las cuentas que deja la inscripción reciben aquí la contraseña
    private MockHttpSession entrar(String con) throws Exception {
        Completar.alEntrar(usuarioRepo, beneficiarioRepo, con);
        if (!con.contains("@")) {
            usuarioRepo.findByTelefono("+56" + con).orElseThrow().setContrasena(encoder.encode(CLAVE));
        }
        return (MockHttpSession) enviar(new MockHttpSession(), post("/api/sesion"),
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(con, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private void cambiarRol(MockHttpSession sesion, String rol) throws Exception {
        enviar(sesion, put("/api/sesion/rol"), "{\"rol\": \"%s\"}".formatted(rol)).andExpect(status().isOk());
    }

    private Usuario usuario(String nombre, String... roles) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(nombre + "@prueba.invalid");
        u.setContrasena(encoder.encode(CLAVE));
        for (String rol : roles) {
            u.getRoles().add(roleRepo.findByNombre(rol).orElseThrow());
        }
        return usuarioRepo.save(u);
    }
}
