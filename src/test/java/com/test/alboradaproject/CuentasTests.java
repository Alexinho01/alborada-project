package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Evento;
import com.test.alboradaproject.domain.entities.Noticia;
import com.test.alboradaproject.domain.entities.Pago.Medio;
import com.test.alboradaproject.domain.entities.Patrulla;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.CobroRequest;
import com.test.alboradaproject.dto.PagoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.CobroService;
import com.test.alboradaproject.services.PagoService;
import com.test.alboradaproject.services.RegistroService;
import com.jayway.jsonpath.JsonPath;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CuentasTests {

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
    private RegistroCambioRepository registroRepo;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private CobroService cobroService;

    @Autowired
    private PagoService pagoService;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private PatrullaRepository patrullaRepo;

    @Autowired
    private EventoRepository eventoRepo;

    @Autowired
    private NoticiaRepository noticiaRepo;

    @Autowired
    private EntityManager entityManager;

    private Usuario admin;
    private Usuario rosa;
    private MockHttpSession jefe;

    @BeforeEach
    void preparar() throws Exception {
        // Solo cuentan los administradores de la prueba
        usuarioRepo.findAll().forEach(u -> u.setActivo(false));
        admin = usuario("jefatura", "ROLE_ADMIN");
        rosa = usuario("rosa", "ROLE_TESORERO");
        jefe = entrar(admin);
    }

    @Test
    void laListaMuestraElEstadoSinContrasenas() throws Exception {
        Usuario nueva = usuario("nueva", "ROLE_TESORERO");
        nueva.setContrasena(null);
        Usuario fuera = usuario("fuera", "ROLE_TESORERO");
        fuera.setContrasena(null);
        fuera.setActivo(false);

        String lista = leer(jefe, "/api/usuarios");

        assertThat(lista).doesNotContain("contrasena\"", "$2a$");
        assertThat(estado(lista, "rosa")).isEqualTo("ACTIVA");
        assertThat(estado(lista, "nueva")).isEqualTo("SIN_CONTRASENA");
        assertThat(estado(lista, "fuera")).isEqualTo("DESACTIVADA");
    }

    @Test
    void editarValidaContactoRolesYUnidad() throws Exception {
        usuario("otra", "ROLE_TESORERO").setTelefono("+56900000041");

        editar(rosa, "Rosa", "otra@prueba.invalid", null, null, "ROLE_TESORERO").andExpect(status().isConflict());
        editar(rosa, "Rosa", null, "900000041", null, "ROLE_TESORERO").andExpect(status().isConflict());
        editar(rosa, "Rosa", null, null, null, "ROLE_TESORERO").andExpect(status().isBadRequest());
        editar(rosa, "Rosa", "rosa@prueba.invalid", "123", null, "ROLE_TESORERO").andExpect(status().isBadRequest());
        editar(rosa, "Rosa", "rosa@prueba.invalid", null, null, "ROLE_RESPONSABLE_UNIDAD")
                .andExpect(status().isBadRequest());
        editar(rosa, "Rosa", "rosa@prueba.invalid", null, -1L, "ROLE_RESPONSABLE_UNIDAD")
                .andExpect(status().isBadRequest());
        editar(rosa, "Rosa", "rosa@prueba.invalid", null, null, "ROLE_NADA").andExpect(status().isBadRequest());
        editar(rosa, "Rosa", "rosa@prueba.invalid", null, null, "ROLE_TESORERO", "ROLE_APODERADO")
                .andExpect(status().isBadRequest());
        Usuario madre = usuario("madre", "ROLE_APODERADO");
        editar(madre, "Madre", "madre@prueba.invalid", null, null, "ROLE_TESORERO").andExpect(status().isBadRequest());
        enviar(jefe, put("/api/usuarios/-1"), cuerpo("x", "x@prueba.invalid", null, null, "ROLE_TESORERO"))
                .andExpect(status().isNotFound());

        // Los propios no chocan, y sin rol de unidad la unidad queda vacía
        editar(rosa, "Rosa Soto", "ROSA@prueba.invalid", null, unidad("Scouts"), "ROLE_TESORERO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Rosa Soto"))
                .andExpect(jsonPath("$.correo").value("rosa@prueba.invalid"))
                .andExpect(jsonPath("$.unidadId").isEmpty())
                .andExpect(jsonPath("$.estado").value("ACTIVA"));
        assertThat(registro("EDITAR_USUARIO")).containsExactly("usuario " + rosa.getId() + ": cambia nombre");

        // Sin cambios no se anota nada
        editar(rosa, "Rosa Soto", "rosa@prueba.invalid", null, null, "ROLE_TESORERO").andExpect(status().isOk());
        assertThat(registro("EDITAR_USUARIO")).hasSize(1);
    }

    @Test
    void perderUnRolOCambiarDeUnidadCortaLaSesion() throws Exception {
        MockHttpSession sesion = entrar(rosa);
        editar(rosa, "Rosa", "rosa@prueba.invalid", null, unidad("Scouts"), "ROLE_TESORERO",
                "ROLE_RESPONSABLE_UNIDAD").andExpect(status().isOk());
        // Ganar un rol con unidad nueva cambia la unidad
        mvc.perform(get("/api/sesion").session(sesion)).andExpect(status().isUnauthorized());

        sesion = entrar(rosa);
        // No le cambia con qué rol entra
        mvc.perform(get("/api/sesion").session(sesion)).andExpect(jsonPath("$.rol").value("ROLE_TESORERO"));
        editar(rosa, "Rosa", "rosa@prueba.invalid", null, unidad("Scouts"), "ROLE_TESORERO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_COMITE").andExpect(status().isOk());
        mvc.perform(get("/api/sesion").session(sesion)).andExpect(status().isOk());

        editar(rosa, "Rosa", "rosa@prueba.invalid", null, unidad("Guías"), "ROLE_TESORERO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_COMITE").andExpect(status().isOk());
        mvc.perform(get("/api/sesion").session(sesion)).andExpect(status().isUnauthorized());

        sesion = entrar(rosa);
        editar(rosa, "Rosa", "rosa@prueba.invalid", null, unidad("Guías"), "ROLE_RESPONSABLE_UNIDAD")
                .andExpect(status().isOk());
        mvc.perform(get("/api/sesion").session(sesion)).andExpect(status().isUnauthorized());
        assertThat(rosa.getUltimoRol()).isNull();
    }

    @Test
    void cambiarElContactoDejaInservibleElEnlacePendiente() throws Exception {
        String codigo = enlace(rosa);
        editar(rosa, "Rosa María", "rosa@prueba.invalid", null, null, "ROLE_TESORERO").andExpect(status().isOk());
        String segundo = enlace(rosa);
        editar(rosa, "Rosa", "rosa.nueva@prueba.invalid", null, null, "ROLE_TESORERO").andExpect(status().isOk());
        usar(codigo).andExpect(status().isBadRequest());
        usar(segundo).andExpect(status().isBadRequest());

        String tercero = enlace(rosa);
        editar(rosa, "Rosa", "rosa.nueva@prueba.invalid", "900000042", null, "ROLE_TESORERO")
                .andExpect(status().isOk());
        usar(tercero).andExpect(status().isBadRequest());

        // Un cambio de nombre no lo anula
        String cuarto = enlace(rosa);
        editar(rosa, "Rosa Soto", "rosa.nueva@prueba.invalid", "900000042", null, "ROLE_TESORERO")
                .andExpect(status().isOk());
        usar(cuarto).andExpect(status().is2xxSuccessful());
    }

    @Test
    void desactivarCortaLaSesionYLosEnlaces() throws Exception {
        MockHttpSession sesion = entrar(rosa);
        String codigo = enlace(rosa);
        String ruta = "/api/usuarios/" + rosa.getId() + "/activa";

        enviar(jefe, delete(ruta), "").andExpect(status().isNoContent());
        enviar(jefe, delete(ruta), "").andExpect(status().isNoContent());
        mvc.perform(get("/api/sesion").session(sesion)).andExpect(status().isUnauthorized());
        usar(codigo).andExpect(status().isBadRequest());
        login(rosa).andExpect(status().isUnauthorized());
        enviar(jefe, post("/api/usuarios/" + rosa.getId() + "/enlace"), "").andExpect(status().isConflict());

        enviar(jefe, put(ruta), "").andExpect(status().isNoContent());
        enviar(jefe, put(ruta), "").andExpect(status().isNoContent());
        login(rosa).andExpect(status().isOk());
        assertThat(registro("DESACTIVAR_CUENTA")).containsExactly("usuario " + rosa.getId());
        assertThat(registro("ACTIVAR_CUENTA")).containsExactly("usuario " + rosa.getId());
        enviar(jefe, delete("/api/usuarios/-1/activa"), "").andExpect(status().isNotFound());
        enviar(jefe, put("/api/usuarios/-1/activa"), "").andExpect(status().isNotFound());
    }

    @Test
    void elUnicoAdministradorActivoNoSePierde() throws Exception {
        String ruta = "/api/usuarios/" + admin.getId() + "/activa";
        enviar(jefe, delete(ruta), "").andExpect(status().isConflict());
        editar(admin, "Jefatura", "jefatura@prueba.invalid", null, null, "ROLE_TESORERO")
                .andExpect(status().isConflict());

        usuario("segundo", "ROLE_ADMIN");
        editar(admin, "Jefatura", "jefatura@prueba.invalid", null, null, "ROLE_TESORERO").andExpect(status().isOk());
        // Se quitó el rol a sí mismo
        mvc.perform(get("/api/usuarios").session(jefe)).andExpect(status().isUnauthorized());
    }

    @Test
    void soloElAdministradorAdministra() throws Exception {
        for (String rol : new String[]{"ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO", "ROLE_COMITE"}) {
            MockHttpSession otro = entrar(usuario(rol.toLowerCase(), rol));
            for (MockHttpServletRequestBuilder pedido : pedidos()) {
                enviar(otro, pedido, "{}").andExpect(status().isForbidden());
            }
            for (String ruta : new String[]{"/api/usuarios", "/api/registro-cambios?buscar=a&tipo=CUENTAS"}) {
                mvc.perform(get(ruta).session(otro)).andExpect(status().isForbidden());
            }
        }
        for (MockHttpServletRequestBuilder pedido : pedidos()) {
            enviar(new MockHttpSession(), pedido, "{}").andExpect(status().isUnauthorized());
        }
        // Sin el token CSRF no se cambia nada
        for (MockHttpServletRequestBuilder pedido : pedidos()) {
            mvc.perform(pedido.session(jefe).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }
    }

    // Nuevos en cada uso: el pedido guarda el token que se le pone
    private List<MockHttpServletRequestBuilder> pedidos() {
        String base = "/api/usuarios/" + rosa.getId();
        return List.of(put(base), put(base + "/activa"), delete(base + "/activa"), post(base + "/enlace"),
                post("/api/usuarios"));
    }

    @Test
    void elRegistroSeFiltraPorTipoCuentaYTexto() throws Exception {
        registroRepo.deleteAll();
        registroService.registrar(admin, "ROLE_ADMIN", "REGISTRAR_PAGO", "pago 0, total 100%");
        registroService.registrar(rosa, "ROLE_TESORERO", "PASAR_LISTA", "unidad " + unidad("Scouts") + ", 100 marcas");
        registroService.registrar(rosa, "ROLE_TESORERO", "ENTRAR", null);
        registroService.registrar(rosa, "ROLE_TESORERO", "VER_ALGO_NUEVO", null);

        assertThat(acciones("")).containsExactly("PASAR_LISTA", "REGISTRAR_PAGO");
        assertThat(acciones("?tipo=ENTRADAS")).containsExactly("VER_REGISTRO", "VER_ALGO_NUEVO", "ENTRAR");
        assertThat(acciones("?tipo=DINERO")).containsExactly("REGISTRAR_PAGO");
        assertThat(acciones("?tipo=ASISTENCIA")).containsExactly("PASAR_LISTA");
        assertThat(acciones("?tipo=AVISOS")).isEmpty();
        assertThat(acciones("?usuarioId=" + rosa.getId())).containsExactly("PASAR_LISTA");
        assertThat(acciones("?usuarioId=-1")).isEmpty();
        assertThat(acciones("?buscar=ROSA")).containsExactly("PASAR_LISTA");
        assertThat(acciones("?buscar=jefatura@")).containsExactly("REGISTRAR_PAGO");
        // El nombre de la unidad se encuentra aunque esté guardado su id
        assertThat(acciones("?buscar=scou")).containsExactly("PASAR_LISTA");
        assertThat(acciones("?buscar=%25")).containsExactly("REGISTRAR_PAGO");
        assertThat(acciones("?buscar=_")).isEmpty();
        mvc.perform(get("/api/registro-cambios?tipo=OTRO").session(jefe)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/registro-cambios?buscar=" + "x".repeat(101)).session(jefe))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/registro-cambios").session(jefe))
                .andExpect(jsonPath("$[0].tipo").value("ASISTENCIA"));
        assertThat(acciones("?pagina=1")).isEmpty();
    }

    @Test
    void elDetalleMuestraNombresYNoIds() throws Exception {
        long nino = beneficiarioService.inscribirNuevo(new InscripcionRequest("Camila Ficticia", "99000090-5",
                        LocalDate.of(2015, 3, 2), null, unidad("Scouts"),
                        new ApoderadoRequest("Padre Ficticio", null, "900000031")),
                admin.getId(), "ROLE_ADMIN").id();
        entityManager.flush();
        String guardado = "beneficiario " + nino + ", unidad " + unidad("Scouts") + ", rol ROLE_COMITE, "
                + "usuario " + rosa.getId() + ", beneficiario 987654";
        registroService.registrar(admin, "ROLE_ADMIN", "EDITAR_CONTACTO", guardado);

        assertThat(detalle("?tipo=BENEFICIARIOS&buscar=camila")).first().isEqualTo(
                "Camila Ficticia, unidad Scouts, rol comité, rosa, beneficiario 987654");
        assertThat(detalle("?tipo=BENEFICIARIOS").get(1))
                .startsWith("Camila Ficticia, unidad Scouts, apoderado Padre Ficticio");
        // Lo guardado no se reescribe
        assertThat(registro("EDITAR_CONTACTO")).containsExactly(guardado);
    }

    @Test
    void cadaClaseDeIdTieneSuNombre() throws Exception {
        Long scouts = unidad("Scouts");
        long nino = beneficiarioService.inscribirNuevo(new InscripcionRequest("Camila Ficticia", "99000090-5",
                        LocalDate.of(2015, 3, 2), null, scouts,
                        new ApoderadoRequest("Padre Ficticio", null, "900000031")),
                admin.getId(), "ROLE_ADMIN").id();
        Long cobro = cobroService.cobrar(new CobroRequest("Campamento", BigDecimal.valueOf(15000),
                LocalDate.now().plusDays(30), scouts, false), admin.getId(), "ROLE_ADMIN").id();
        Long deuda = deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario().getId() == nino && "Campamento".equals(d.getMotivo()))
                .findFirst().orElseThrow().getId();
        Long pago = pagoService.registrar(new PagoRequest(nino, null, List.of(deuda), null, Medio.EFECTIVO),
                admin.getId(), "ROLE_ADMIN").id();
        Patrulla patrulla = new Patrulla();
        patrulla.setNombre("Puma");
        patrulla.setColor(Patrulla.Color.VERDE);
        patrulla.setUnidad(unidadRepo.findById(scouts).orElseThrow());
        patrullaRepo.save(patrulla);
        Evento evento = new Evento();
        evento.setNombre("Bingo");
        evento.setTipo(Evento.Tipo.GRUPO);
        eventoRepo.save(evento);
        Noticia noticia = new Noticia();
        noticia.setTitulo("Reunión");
        noticia.setTexto("Texto");
        noticia.setAutor(admin);
        noticia.setFecha(LocalDateTime.now());
        noticiaRepo.save(noticia);
        registroRepo.deleteAll();
        registroService.registrar(admin, "ROLE_ADMIN", "REGISTRAR_PAGO", "cobro " + cobro + ", pago " + pago
                + ", deudas [" + deuda + ", 987654], evento " + evento.getId() + ", noticia " + noticia.getId()
                + ", patrulla " + patrulla.getId());

        assertThat(detalle("")).containsExactly("cobro Campamento, pago de 15000 del " + LocalDate.now()
                + ", deudas [Campamento, 987654], evento Bingo, noticia Reunión, patrulla Puma");
    }

    @Test
    void loQueEscribioUnaPersonaNoSeTraduce() throws Exception {
        Long scouts = unidad("Scouts");
        String libre = "usuario " + rosa.getId() + " y unidad " + scouts + " ROLE_ADMIN";
        registroRepo.deleteAll();
        anotar("ANULAR_PAGO", "usuario " + rosa.getId() + ", deudas [987654]: " + libre);
        anotar("CREAR_EVENTO", "evento 987654: Salida " + libre + ", 2026-05-02, unidad " + scouts);
        anotar("CREAR_COBRO", "cobro 987654: " + libre + ", 500, unidad " + scouts + ", 3 deudas");
        anotar("EDITAR_COBRO", "cobro 987654: a, 1, 2026-05-02 -> " + libre + ", unidad " + scouts);
        anotar("CREAR_PATRULLA", "patrulla 987654 (" + libre + ", VERDE), unidad " + scouts);
        anotar("EDITAR_PROGRESION", "beneficiario 987654: patrulla 987653, usuario " + rosa.getId());

        assertThat(detalle("")).containsExactly(
                "beneficiario 987654: patrulla 987653, rosa",
                "patrulla 987654 (" + libre + ", VERDE), unidad Scouts",
                "cobro 987654: a, 1, 2026-05-02 -> " + libre + ", unidad " + scouts,
                "cobro 987654: " + libre + ", 500, unidad Scouts, 3 deudas",
                "evento 987654: Salida " + libre + ", 2026-05-02, unidad Scouts",
                "rosa, deudas [987654]: " + libre);
        // Buscando por nombre cuenta la unidad que va al final
        assertThat(acciones("?buscar=scouts")).containsExactlyInAnyOrder("CREAR_PATRULLA", "CREAR_COBRO",
                "CREAR_EVENTO", "EDITAR_COBRO");
    }

    private void anotar(String accion, String detalle) {
        registroService.registrar(admin, "ROLE_ADMIN", accion, detalle);
    }

    private List<String> acciones(String parametros) throws Exception {
        return JsonPath.read(leer(jefe, "/api/registro-cambios" + parametros), "$[*].accion");
    }

    private List<String> detalle(String parametros) throws Exception {
        return JsonPath.read(leer(jefe, "/api/registro-cambios" + parametros), "$[*].detalle");
    }

    private List<String> registro(String accion) {
        return registroRepo.findAll().stream().filter(r -> r.getAccion().equals(accion))
                .map(RegistroCambio::getDetalle).toList();
    }

    private String estado(String lista, String nombre) {
        return JsonPath.<List<String>>read(lista, "$[?(@.nombre == '" + nombre + "')].estado").getFirst();
    }

    private String enlace(Usuario usuario) throws Exception {
        String cuerpo = enviar(jefe, post("/api/usuarios/" + usuario.getId() + "/enlace"), "")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.<String>read(cuerpo, "$.enlace").split("codigo=")[1];
    }

    private ResultActions usar(String codigo) throws Exception {
        return enviar(new MockHttpSession(), post("/api/contrasena"),
                "{\"codigo\": \"%s\", \"contrasena\": \"%s\"}".formatted(codigo, CLAVE));
    }

    private ResultActions editar(Usuario usuario, String nombre, String correo, String telefono, Long unidadId,
                                 String... roles) throws Exception {
        return enviar(jefe, put("/api/usuarios/" + usuario.getId()),
                cuerpo(nombre, correo, telefono, unidadId, roles));
    }

    private String cuerpo(String nombre, String correo, String telefono, Long unidadId, String... roles) {
        return "{\"nombre\": \"%s\", \"correo\": %s, \"telefono\": %s, \"unidadId\": %d, \"roles\": [\"%s\"]}"
                .formatted(nombre, correo == null ? null : "\"" + correo + "\"",
                        telefono == null ? null : "\"" + telefono + "\"", unidadId, String.join("\", \"", roles));
    }

    private ResultActions enviar(MockHttpSession sesion, MockHttpServletRequestBuilder pedido, String cuerpo)
            throws Exception {
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private String leer(MockHttpSession sesion, String ruta) throws Exception {
        entityManager.flush();
        return mvc.perform(get(java.net.URI.create(ruta)).session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions login(Usuario usuario) throws Exception {
        return enviar(new MockHttpSession(), post("/api/sesion"),
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(usuario.getEmail(), CLAVE));
    }

    private MockHttpSession entrar(Usuario usuario) throws Exception {
        return (MockHttpSession) login(usuario).andExpect(status().isOk()).andReturn().getRequest().getSession();
    }

    private Long unidad(String nombre) {
        return unidadRepo.findByNombre(nombre).orElseThrow().getId();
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
