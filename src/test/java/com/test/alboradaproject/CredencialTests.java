package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.CobroService;
import jakarta.persistence.EntityManager;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class CredencialTests {

    private static final String CLAVE = "clave-de-prueba";
    private static final String APODERADO = "900000031";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RelojDePrueba.Reloj reloj;

    @Autowired
    private CobroService cobroService;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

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
    private ValorRepository valorRepo;

    @Autowired
    private EntityManager entityManager;

    private Usuario admin;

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
    void elValorCorregidoRigeSoloConLasDosConfirmaciones() throws Exception {
        long antes = inscribir("99000093-K", "Scouts");
        long pagado = inscribir("99000094-8", "Scouts");
        Usuario apoderado = usuario("apoderado", "ROLE_APODERADO");
        Usuario anulado = usuario("anulado", "ROLE_APODERADO");
        MockHttpSession admin = como("ROLE_ADMIN");
        MockHttpSession tesorero = como("ROLE_TESORERO");
        agregarCredencial(tesorero, apoderado).andExpect(status().isCreated());
        agregarCredencial(tesorero, anulado).andExpect(status().isCreated());
        anularCredencial(tesorero, credencialDe(anulado).getId(), "Error").andExpect(status().isOk());
        pagar(pagado, credencialDe(pagado, "2026-04")).andExpect(status().isCreated());

        long valor = proponer(admin, "16000");
        mvc.perform(get("/api/valores").session(tesorero))
                .andExpect(jsonPath("$[?(@.id == %d)].pendiente".formatted(valor)).value(true))
                .andExpect(jsonPath("$[?(@.id == %d)].confirmadoTesorero".formatted(valor)).value(false));
        confirmar(tesorero, valor, "16000").andExpect(status().isOk())
                .andExpect(jsonPath("$.pendiente").value(true))
                .andExpect(jsonPath("$.confirmadoTesorero").value(true))
                .andExpect(jsonPath("$.confirmadoResponsable").value(false));
        long aMedias = inscribir("99000095-6", "Scouts");
        assertThat(montoDe(aMedias)).isEqualTo(14500);
        assertThat(montoDe(antes)).isEqualTo(14500);

        confirmar(como("ROLE_RESPONSABLE_GRUPO"), valor, "16000").andExpect(status().isOk())
                .andExpect(jsonPath("$.pendiente").value(false));
        // En la app cada petición guarda al terminar; aquí se guarda a mano antes de releer
        entityManager.flush();
        entityManager.clear();

        assertThat(montoDe(antes)).isEqualTo(16000);
        assertThat(montoDe(aMedias)).isEqualTo(16000);
        assertThat(montoDe(pagado)).isEqualTo(14500);
        assertThat(credencialDe(apoderado).getMonto().intValue()).isEqualTo(16000);
        assertThat(credencialDe(anulado).getMonto().intValue()).isEqualTo(14500);
        assertThat(montoDe(inscribir("99000096-4", "Scouts"))).isEqualTo(16000);
        entityManager.flush();
        agregarCredencial(tesorero, anulado).andExpect(status().isCreated());
        entityManager.clear();
        assertThat(credencialDe(anulado).getMonto().intValue()).isEqualTo(16000);

        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().equals("PROPONER_CREDENCIAL")
                        || r.getAccion().equals("CONFIRMAR_CREDENCIAL"))
                .extracting(r -> r.getUsuario().getNombre(), RegistroCambio::getDetalle)
                .containsExactlyInAnyOrder(
                        tuple("role_admin", "credencial 2026: 14500 a 16000"),
                        tuple("role_tesorero", "credencial 2026: 14500 a 16000"),
                        tuple("role_responsable_grupo", "credencial 2026: 14500 a 16000, 3 credenciales cambiadas"));
    }

    @Test
    void laTemporadaSiguienteUsaSuAbrilSiExisteYSiNoElCorregido() throws Exception {
        long id = inscribir("99000093-K", "Scouts");
        corregir("16000");

        reloj.fijar("2027-04-01");
        cobroService.crearPendientes();
        assertThat(deudaDe(id, "2027-04")).isEqualTo(16000);

        enviar(como("ROLE_TESORERO"), "/api/valores",
                "{\"tipo\": \"REGISTRO\", \"monto\": 17000, \"mes\": \"2028-04\"}").andExpect(status().isOk());
        reloj.fijar("2028-04-01");
        cobroService.crearPendientes();
        assertThat(deudaDe(id, "2028-04")).isEqualTo(17000);
    }

    @Test
    void enEneroSeCorrigeSinTocarElAbrilYaGuardado() throws Exception {
        reloj.fijar("2027-01-10");
        long id = inscribir("99000093-K", "Scouts");
        enviar(como("ROLE_TESORERO"), "/api/valores",
                "{\"tipo\": \"REGISTRO\", \"monto\": 17000, \"mes\": \"2027-04\"}").andExpect(status().isOk());

        corregir("16000");
        assertThat(montoDe(id)).isEqualTo(16000);

        reloj.fijar("2027-04-01");
        cobroService.crearPendientes();
        assertThat(deudaDe(id, "2027-04")).isEqualTo(17000);
    }

    @Test
    void alAnularElPagoLaCredencialTomaElValorCorregido() throws Exception {
        long id = inscribir("99000093-K", "Scouts");
        pagar(id, credencialDe(id, "2026-04")).andExpect(status().isCreated());
        corregir("16000");

        anularPago(pagoDe(id)).andExpect(status().isOk());

        assertThat(montoDe(id)).isEqualTo(16000);
    }

    @Test
    void elPagoDeUnaCredencialSeAnulaSoloHastaEl31DeEnero() throws Exception {
        long id = inscribir("99000093-K", "Scouts", "900000031", "2027-01-10");
        Long credencial = credencialDe(id, "2026-04");
        Long cuota = deuda(id, "Cuota mensual");
        pagar(id, credencial).andExpect(status().isCreated());

        reloj.fijar("2027-01-31");
        anularPago(pagoDe(id)).andExpect(status().isOk());
        enviar(como("ROLE_TESORERO"), "/api/pagos",
                "{\"beneficiarioId\": %d, \"deudaIds\": [%d, %d], \"medio\": \"EFECTIVO\"}".formatted(id, credencial, cuota))
                .andExpect(status().isCreated());
        long juntos = pagoDe(id);

        reloj.fijar("2027-02-01");
        anularPago(juntos).andExpect(status().isConflict()).andExpect(jsonPath("$.detail")
                .value("La temporada de esa credencial ya terminó, el pago no se puede anular"));
        assertThat(deudas(id)).extracting(Deuda::getEstado).containsOnly("PAGADO");

        long otro = inscribir("99000094-8", "Scouts", "900000031", "2027-01-10");
        pagar(otro, deuda(otro, "Cuota mensual")).andExpect(status().isCreated());
        reloj.fijar("2027-02-01");
        anularPago(deudaRepo.findById(deuda(otro, "Cuota mensual")).orElseThrow().getPago().getId())
                .andExpect(status().isOk());
    }

    @Test
    void nadieConfirmaLoSuyoNiDaLasDosConfirmaciones() throws Exception {
        Usuario todo = usuario("todo", "ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO");
        Usuario doble = usuario("doble", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO");
        MockHttpSession sesion = entrar(todo, todo.getEmail());
        cambiarRol(sesion, "ROLE_ADMIN");
        long valor = proponer(sesion, "16000");
        for (String rol : new String[]{"ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO"}) {
            cambiarRol(sesion, rol);
            confirmar(sesion, valor, "16000").andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("Quien propone no puede confirmar"));
        }

        MockHttpSession otra = entrar(doble, doble.getEmail());
        cambiarRol(otra, "ROLE_TESORERO");
        confirmar(otra, valor, "16000").andExpect(status().isOk());
        confirmar(otra, valor, "16000").andExpect(status().isConflict());
        confirmar(como("ROLE_TESORERO"), valor, "16000").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya está confirmada por ese rol"));
        cambiarRol(otra, "ROLE_RESPONSABLE_GRUPO");
        confirmar(otra, valor, "16000").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Una persona no puede dar las dos confirmaciones"));
    }

    @Test
    void reemplazarLaPropuestaBorraLasConfirmaciones() throws Exception {
        MockHttpSession admin = como("ROLE_ADMIN");
        MockHttpSession tesorero = como("ROLE_TESORERO");
        long valor = proponer(admin, "16000");
        confirmar(tesorero, valor, "16000").andExpect(status().isOk());

        reloj.fijar("2026-05-12");
        assertThat(proponer(admin, "15000")).isEqualTo(valor);

        confirmar(como("ROLE_RESPONSABLE_GRUPO"), valor, "16000").andExpect(status().isConflict());
        mvc.perform(get("/api/valores").session(tesorero))
                .andExpect(jsonPath("$[?(@.pendiente == true)].monto").value(15000))
                .andExpect(jsonPath("$[?(@.pendiente == true)].confirmadoTesorero").value(false));
        confirmar(tesorero, valor, "15000").andExpect(status().isOk());
    }

    @Test
    void lasPropuestasYConfirmacionesFueraDeReglaSeRechazan() throws Exception {
        MockHttpSession admin = como("ROLE_ADMIN");
        MockHttpSession tesorero = como("ROLE_TESORERO");
        for (String malo : new String[]{"0", "-1", "16000.5", "null"}) {
            enviar(admin, "/api/valores/credencial", "{\"monto\": %s}".formatted(malo)).andExpect(status().isBadRequest());
        }
        enviar(admin, "/api/valores/credencial", "{\"monto\": 14500}").andExpect(status().isConflict());
        confirmar(tesorero, -1, "16000").andExpect(status().isNotFound());
        Long deSiempre = valorRepo.findAll().stream().filter(v -> v.getPropuestoPor() == null)
                .findFirst().orElseThrow().getId();
        confirmar(tesorero, deSiempre, "14500").andExpect(status().isConflict());

        long valor = proponer(admin, "16000");
        reloj.fijar("2027-02-01");
        confirmar(tesorero, valor, "16000").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La temporada de esa propuesta ya terminó"));
        enviar(admin, "/api/valores/credencial", "{\"monto\": 17000}").andExpect(status().isConflict());
        reloj.fijar("2027-04-01");
        confirmar(tesorero, valor, "16000").andExpect(status().isConflict());

        // La misma fila sirve para la propuesta siguiente; confirmada, no se pisa el mismo día
        corregir("18000");
        enviar(admin, "/api/valores/credencial", "{\"monto\": 19000}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya hay un valor de la credencial con la fecha de hoy, propón mañana"));
    }

    @Test
    void cadaRolHaceSoloLoSuyo() throws Exception {
        long valor = proponer(como("ROLE_ADMIN"), "16000");
        for (String rol : new String[]{"ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"}) {
            MockHttpSession sesion = como(rol);
            boolean confirma = rol.equals("ROLE_TESORERO") || rol.equals("ROLE_RESPONSABLE_GRUPO");
            mvc.perform(get("/api/valores").session(sesion))
                    .andExpect(confirma || rol.equals("ROLE_ADMIN") ? status().isOk() : status().isForbidden());
            if (!rol.equals("ROLE_ADMIN")) {
                enviar(sesion, "/api/valores/credencial", "{\"monto\": 1000}").andExpect(status().isForbidden());
            }
            if (!confirma) {
                confirmar(sesion, valor, "16000").andExpect(status().isForbidden());
            }
        }
        enviar(como("ROLE_RESPONSABLE_GRUPO"), "/api/valores",
                "{\"tipo\": \"CUOTA_MENSUAL\", \"monto\": 8000, \"mes\": \"2027-04\"}").andExpect(status().isForbidden());
        enviar(new MockHttpSession(), "/api/valores/credencial", "{\"monto\": 1}").andExpect(status().isUnauthorized());
        confirmar(new MockHttpSession(), valor, "16000").andExpect(status().isUnauthorized());

        mvc.perform(get("/api/valores").session(como("ROLE_TESORERO")))
                .andExpect(jsonPath("$[0].nombre").doesNotExist())
                .andExpect(jsonPath("$[0].propuestoPor").doesNotExist());
    }

    private void corregir(String monto) throws Exception {
        long valor = proponer(como("ROLE_ADMIN"), monto);
        confirmar(como("ROLE_TESORERO"), valor, monto).andExpect(status().isOk());
        confirmar(como("ROLE_RESPONSABLE_GRUPO"), valor, monto).andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();
    }

    private long proponer(MockHttpSession sesion, String monto) throws Exception {
        String cuerpo = enviar(sesion, "/api/valores/credencial", "{\"monto\": %s}".formatted(monto))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private ResultActions confirmar(MockHttpSession sesion, long valorId, String monto) throws Exception {
        return enviar(sesion, "/api/valores/" + valorId + "/confirmar", "{\"monto\": %s}".formatted(monto));
    }

    private ResultActions pagar(long beneficiarioId, Long deudaId) throws Exception {
        return enviar(como("ROLE_TESORERO"), "/api/pagos",
                "{\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}".formatted(beneficiarioId, deudaId));
    }

    private ResultActions anularPago(long pagoId) throws Exception {
        return enviar(como("ROLE_TESORERO"), "/api/pagos/" + pagoId + "/anular", "{\"motivo\": \"Error\"}");
    }

    private void cambiarRol(MockHttpSession sesion, String rol) throws Exception {
        mvc.perform(put("/api/sesion/rol").session(sesion).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rol\": \"%s\"}".formatted(rol)))
                .andExpect(status().isOk());
    }

    // La credencial de la temporada 2026
    private int montoDe(long beneficiarioId) {
        return deudaDe(beneficiarioId, "2026-04");
    }

    private int deudaDe(long beneficiarioId, String temporada) {
        Long id = credencialDe(beneficiarioId, temporada);
        return deudaRepo.findById(id).orElseThrow().getMonto().intValue();
    }

    private long pagoDe(long beneficiarioId) {
        return deudaRepo.findById(credencialDe(beneficiarioId, "2026-04")).orElseThrow().getPago().getId();
    }

    private long inscribir(String rut, String unidad) {
        return inscribir(rut, unidad, APODERADO);
    }

    private long inscribir(String rut, String unidad, String telefono) {
        return beneficiarioService.inscribirNuevo(new InscripcionRequest("Niño", rut, LocalDate.of(2015, 3, 2), null,
                        unidad(unidad), new ApoderadoRequest("Prueba", null, telefono)),
                admin.getId(), "ROLE_ADMIN").id();
    }

    private Long unidad(String nombre) {
        return unidadRepo.findByNombre(nombre).orElseThrow().getId();
    }

    private MockHttpSession como(String rol) throws Exception {
        Usuario u = usuarioRepo.findByEmail(rol.toLowerCase() + "@prueba.invalid")
                .orElseGet(() -> usuario(rol.toLowerCase(), rol));
        return entrar(u, u.getEmail());
    }

    private MockHttpSession entrar(Usuario usuario, String con) throws Exception {
        return (MockHttpSession) enviar(new MockHttpSession(), "/api/sesion",
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(con, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private ResultActions anularCredencial(MockHttpSession sesion, long deudaId, String motivo) throws Exception {
        return enviar(sesion, "/api/credenciales/" + deudaId + "/anular", "{\"motivo\": \"%s\"}".formatted(motivo));
    }

    private ResultActions agregarCredencial(MockHttpSession sesion, Usuario usuario) throws Exception {
        return enviar(sesion, "/api/credenciales", "{\"usuarioId\": %d}".formatted(usuario.getId()));
    }

    private Long credencialDe(long beneficiarioId, String temporada) {
        return deudas(beneficiarioId).stream()
                .filter(d -> d.getTipo() == Deuda.TipoDeuda.REGISTRO && d.getMesRef().equals(temporada))
                .findFirst().orElseThrow().getId();
    }

    private Long deuda(long beneficiarioId, String motivo) {
        String porTipo = motivo.equals("Cuota mensual") ? "CUOTA_MENSUAL" : "BENEFICIOS";
        return deudas(beneficiarioId).stream().filter(d -> d.getTipo().name().equals(porTipo))
                .findFirst().orElseThrow().getId();
    }

    private Deuda credencialDe(Usuario usuario) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getUsuario() != null && d.getUsuario().getId().equals(usuario.getId()))
                .findFirst().orElseThrow();
    }

    private List<Deuda> deudas(long beneficiarioId) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario() != null && d.getBeneficiario().getId() == beneficiarioId)
                .toList();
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

    private ResultActions enviar(MockHttpSession sesion, String ruta, String cuerpo) throws Exception {
        return mvc.perform(post(ruta).session(sesion).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private long inscribir(String rut, String unidad, String telefono, String dia) {
        reloj.fijar(dia);
        return inscribir(rut, unidad, telefono);
    }
}
