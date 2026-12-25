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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
class CorreccionTests {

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
    void corregirElCobroCambiaTodasSusDeudasYNoLasDeOtraUnidad() throws Exception {
        long scout = inscribir("99000093-K", "Scouts");
        long scout2 = inscribir("99000094-8", "Scouts");
        long lobato = inscribir("99000095-6", "Lobatos");
        MockHttpSession sesion = como("ROLE_TESORERO");
        long cobro = crear(sesion, "Campamento", "15000", "2026-06-01", aUnidad("Scouts"));
        crear(sesion, "Campamento", "15000", "2026-06-01", aUnidad("Lobatos"));

        editar(sesion, cobro, "Campamento  de invierno", "12000", "2026-07-01").andExpect(status().isOk());

        for (long id : new long[]{scout, scout2}) {
            assertThat(extraordinarios(id))
                    .extracting(Deuda::getMotivo, d -> d.getMonto().intValue(), d -> d.getVence().toString())
                    .containsExactly(tuple("Campamento de invierno", 12000, "2026-07-01"));
        }
        assertThat(extraordinarios(lobato)).extracting(Deuda::getMotivo, d -> d.getMonto().intValue())
                .containsExactly(tuple("Campamento", 15000));
        assertThat(registro("EDITAR_COBRO")).containsExactly("cobro " + cobro
                + ": Campamento, 15000, 2026-06-01 -> Campamento de invierno, 12000, 2026-07-01");
    }

    @Test
    void conUnPagoSoloCambianMotivoYPlazoYNoSeAnula() throws Exception {
        long scout = inscribir("99000093-K", "Scouts");
        long scout2 = inscribir("99000094-8", "Scouts");
        MockHttpSession sesion = como("ROLE_TESORERO");
        long cobro = crear(sesion, "Campamento", "15000", "2026-06-01", "\"todoElGrupo\": true");
        pagar(sesion, scout, deuda(scout, "Campamento")).andExpect(status().isCreated());

        editar(sesion, cobro, "Campamento", "12000", "2026-06-01").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Primero anula los pagos de este cobro"));
        anular(sesion, cobro, "Error").andExpect(status().isConflict());
        editar(sesion, cobro, "Campamento de invierno", "15000", "2026-07-01").andExpect(status().isOk());
        assertThat(extraordinarios(scout)).extracting(Deuda::getMotivo, Deuda::getEstado)
                .containsExactly(tuple("Campamento de invierno", "PAGADO"));

        mvc.perform(post("/api/pagos/" + extraordinarios(scout).getFirst().getPago().getId() + "/anular")
                        .session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Error\"}"))
                .andExpect(status().isOk());
        editar(sesion, cobro, "Campamento de invierno", "12000", "2026-07-01").andExpect(status().isOk());
        assertThat(extraordinarios(scout2)).extracting(d -> d.getMonto().intValue()).containsExactly(12000);
    }

    @Test
    void anularElCobroLoDejaEnElHistorialSinCobrarse() throws Exception {
        long scout = inscribir("99000093-K", "Scouts");
        MockHttpSession sesion = como("ROLE_TESORERO");
        long cobro = crear(sesion, "Campamento", "15000", "2026-05-10", aUnidad("Scouts"));
        Long deuda = deuda(scout, "Campamento");

        anular(sesion, cobro, " ").andExpect(status().isBadRequest());
        anular(sesion, cobro, "x".repeat(501)).andExpect(status().isBadRequest());
        anular(sesion, cobro, "Era otra unidad").andExpect(status().isOk());

        reloj.fijar("2026-05-20");
        assertThat(extraordinarios(scout)).extracting(Deuda::getEstado).containsExactly("ANULADA");
        assertThat(registro("ANULAR_COBRO")).containsExactly("cobro " + cobro + ": Era otra unidad");
        mvc.perform(get("/api/beneficiarios/" + scout + "/deudas").session(sesion))
                .andExpect(jsonPath("$[?(@.motivo == 'Campamento')].estado").value("ANULADA"))
                .andExpect(jsonPath("$[?(@.motivo == 'Campamento')].atrasada").value(false));
        mvc.perform(get("/api/beneficiarios").session(sesion))
                .andExpect(jsonPath("$[0].deudaPendiente").value(21500.0));
        mvc.perform(get("/api/atrasados").session(sesion))
                .andExpect(jsonPath("$[0].total").value(7000.0));
        pagar(sesion, scout, deuda).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Una de las deudas está anulada"));
        anular(sesion, cobro, "Otra vez").andExpect(status().isConflict());
        editar(sesion, cobro, "Campamento", "15000", "2026-06-01").andExpect(status().isConflict());

        // Anulado ya no cuenta como repetido
        crear(sesion, "Campamento", "15000", "2026-05-20", aUnidad("Scouts"));
        mvc.perform(get("/api/cobros").session(sesion))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].anulado").value(false))
                .andExpect(jsonPath("$[0].unidad").value("Scouts"))
                .andExpect(jsonPath("$[0].deudas").value(1))
                .andExpect(jsonPath("$[0].pagadas").value(0))
                .andExpect(jsonPath("$[1].id").value(cobro))
                .andExpect(jsonPath("$[1].anulado").value(true));
    }

    @Test
    void corregirRevisaLoMismoQueCrear() throws Exception {
        inscribir("99000093-K", "Scouts");
        MockHttpSession sesion = como("ROLE_ADMIN");
        long uno = crear(sesion, "Campamento", "15000", "2026-06-01", aUnidad("Scouts"));
        long dos = crear(sesion, "Polerón", "9000", "2026-06-01", aUnidad("Scouts"));

        editar(sesion, dos, "CAMPAMENTO", "9000", "2026-06-01").andExpect(status().isConflict());
        editar(sesion, dos, " ", "9000", "2026-06-01").andExpect(status().isBadRequest());
        editar(sesion, dos, "x".repeat(201), "9000", "2026-06-01").andExpect(status().isBadRequest());
        editar(sesion, dos, "Polerón", "0", "2026-06-01").andExpect(status().isBadRequest());
        editar(sesion, dos, "Polerón", "9000.5", "2026-06-01").andExpect(status().isBadRequest());
        editar(sesion, dos, "Polerón", "9000", "2026-05-09").andExpect(status().isBadRequest());
        editar(sesion, -1, "Polerón", "9000", "2026-06-01").andExpect(status().isNotFound());
        anular(sesion, -1, "Error").andExpect(status().isNotFound());

        // Con el plazo ya vencido se puede corregir lo demás sin moverlo
        reloj.fijar("2026-06-10");
        editar(sesion, uno, "Campamento de Verano", "14000", "2026-06-01").andExpect(status().isOk());
        editar(sesion, uno, "Campamento de Verano", "14000", "2026-06-02").andExpect(status().isBadRequest());
    }

    @Test
    void soloElTesoreroYElAdministradorCorrigenYAnulan() throws Exception {
        inscribir("99000093-K", "Scouts");
        long cobro = crear(como("ROLE_TESORERO"), "Campamento", "15000", "2026-06-01", aUnidad("Scouts"));
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO", "ROLE_RESPONSABLE_UNIDAD",
                "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"}) {
            MockHttpSession sesion = como(rol);
            mvc.perform(get("/api/cobros").session(sesion)).andExpect(status().isForbidden());
            editar(sesion, cobro, "Otro", "1", "2026-06-01").andExpect(status().isForbidden());
            anular(sesion, cobro, "Error").andExpect(status().isForbidden());
            anularCredencial(sesion, 1, "Error").andExpect(status().isForbidden());
            mvc.perform(get("/api/mis-deudas").session(sesion)).andExpect(status().isOk());
        }
        for (String rol : new String[]{"ROLE_ADMIN", "ROLE_TESORERO"}) {
            mvc.perform(get("/api/cobros").session(como(rol))).andExpect(status().isOk());
            mvc.perform(get("/api/mis-deudas").session(como(rol))).andExpect(status().isOk());
        }
        mvc.perform(get("/api/cobros").session(new MockHttpSession())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/mis-deudas").session(new MockHttpSession())).andExpect(status().isUnauthorized());
    }

    @Test
    void laCredencialAgregadaPorErrorSeAnulaYSePuedeVolverAAgregar() throws Exception {
        MockHttpSession sesion = como("ROLE_TESORERO");
        Usuario apoderado = usuario("apoderado", "ROLE_APODERADO");
        agregarCredencial(sesion, apoderado).andExpect(status().isCreated());
        Long deuda = credencialDe(apoderado).getId();

        anularCredencial(sesion, deuda, "No correspondía").andExpect(status().isOk());

        assertThat(credencialDe(apoderado).getEstado()).isEqualTo("ANULADA");
        assertThat(registro("ANULAR_CREDENCIAL"))
                .containsExactly("deuda " + deuda + ", usuario " + apoderado.getId() + ": No correspondía");
        anularCredencial(sesion, deuda, "Otra vez").andExpect(status().isConflict());
        // Anulada sigue siéndolo pasado el plazo, no pasa a vencida
        reloj.fijar("2027-02-05");
        mvc.perform(get("/api/credenciales").session(sesion))
                .andExpect(jsonPath("$[?(@.deudaId == %d)].estado".formatted(deuda)).value("ANULADA"));

        reloj.fijar("2026-05-12");
        entityManager.flush();
        agregarCredencial(sesion, apoderado).andExpect(status().isCreated());
        entityManager.clear();
        assertThat(credencialDe(apoderado)).extracting(Deuda::getId, Deuda::getEstado)
                .containsExactly(deuda, "PENDIENTE");
    }

    @Test
    void noSeAnulaLaCredencialDeDirigenteNiLaPagadaNiLaDeBeneficiario() throws Exception {
        long scout = inscribir("99000093-K", "Scouts");
        MockHttpSession sesion = como("ROLE_ADMIN");
        Usuario apoderado = usuario("apoderado", "ROLE_APODERADO");
        agregarCredencial(sesion, apoderado).andExpect(status().isCreated());
        Usuario dirigente = usuario("dirigente", "ROLE_ASISTENTE_UNIDAD");
        cobroService.crearPendientes();
        Long deBeneficiario = deudas(scout).stream().filter(d -> d.getTipo() == Deuda.TipoDeuda.REGISTRO)
                .findFirst().orElseThrow().getId();

        anularCredencial(sesion, credencialDe(dirigente).getId(), "Error").andExpect(status().isConflict());
        anularCredencial(sesion, deBeneficiario, "Error").andExpect(status().isNotFound());
        anularCredencial(sesion, deuda(scout, "Cuota mensual"), "Error").andExpect(status().isNotFound());
        anularCredencial(sesion, -1, "Error").andExpect(status().isNotFound());
        enviar(sesion, "/api/pagos", "{\"usuarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}"
                .formatted(apoderado.getId(), credencialDe(apoderado).getId())).andExpect(status().isCreated());
        anularCredencial(sesion, credencialDe(apoderado).getId(), "Error").andExpect(status().isConflict());
    }

    @Test
    void siQuienTeniaLaCredencialAnuladaPasaADirigenteVuelveACobrarse() throws Exception {
        Usuario apoderado = usuario("apoderado", "ROLE_APODERADO");
        MockHttpSession sesion = como("ROLE_TESORERO");
        agregarCredencial(sesion, apoderado).andExpect(status().isCreated());
        anularCredencial(sesion, credencialDe(apoderado).getId(), "Error").andExpect(status().isOk());
        entityManager.flush();
        cobroService.crearPendientes();
        entityManager.clear();
        assertThat(credencialDe(apoderado).getEstado()).isEqualTo("ANULADA");

        usuarioRepo.findById(apoderado.getId()).orElseThrow().getRoles()
                .add(roleRepo.findByNombre("ROLE_ASISTENTE_UNIDAD").orElseThrow());
        entityManager.flush();
        cobroService.crearPendientes();
        entityManager.clear();

        assertThat(credencialDe(apoderado).getEstado()).isEqualTo("PENDIENTE");
    }

    @Test
    void laCredencialSePagaHastaEl31DeEneroYEnAbrilNaceLaSiguiente() throws Exception {
        long alDia = inscribir("99000093-K", "Scouts", "900000031", "2027-01-10");
        long vencido = inscribir("99000094-8", "Scouts");
        Usuario dirigente = usuario("dirigente", "ROLE_ASISTENTE_UNIDAD");
        Usuario otro = usuario("otro", "ROLE_RESPONSABLE_UNIDAD");
        cobroService.crearPendientes();
        MockHttpSession sesion = como("ROLE_TESORERO");

        reloj.fijar("2027-01-31");
        pagar(sesion, alDia, credencialDe(alDia, "2026-04")).andExpect(status().isCreated());
        pagarCredencial(sesion, dirigente).andExpect(status().isCreated());

        reloj.fijar("2027-02-01");
        pagar(sesion, vencido, credencialDe(vencido, "2026-04")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La credencial de esa temporada ya venció"));
        pagarCredencial(sesion, otro).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La credencial de esa temporada ya venció"));
        anularCredencial(sesion, credencialDe(otro).getId(), "Error").andExpect(status().isConflict());
        // La cuota de enero está atrasada y sí se paga
        pagar(sesion, vencido, deuda(vencido, "Cuota mensual")).andExpect(status().isCreated());

        reloj.fijar("2027-04-01");
        cobroService.crearPendientes();
        pagar(sesion, vencido, credencialDe(vencido, "2027-04")).andExpect(status().isCreated());
        assertThat(deudas(vencido)).filteredOn(d -> d.getTipo() == Deuda.TipoDeuda.REGISTRO)
                .extracting(Deuda::getMesRef, Deuda::getEstado)
                .containsExactlyInAnyOrder(tuple("2026-04", "PENDIENTE"), tuple("2027-04", "PAGADO"));
    }

    @Test
    void cadaUnoVeSuPropiaCredencialYSiEstaPagada() throws Exception {
        Usuario dirigente = usuario("dirigente", "ROLE_ASISTENTE_UNIDAD");
        Usuario otro = usuario("otro", "ROLE_RESPONSABLE_UNIDAD");
        cobroService.crearPendientes();
        MockHttpSession sesion = entrar(dirigente, dirigente.getEmail());

        mvc.perform(get("/api/mis-deudas").session(sesion))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(credencialDe(dirigente).getId()))
                .andExpect(jsonPath("$[0].motivo").value("Credencial"))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"));
        // No hay id que cambiar: un parámetro de más no hace nada
        assertThat(texto(sesion, "/api/mis-deudas?usuarioId=" + otro.getId()))
                .isEqualTo(texto(sesion, "/api/mis-deudas"));

        enviar(como("ROLE_TESORERO"), "/api/pagos", "{\"usuarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}"
                .formatted(dirigente.getId(), credencialDe(dirigente).getId())).andExpect(status().isCreated());
        mvc.perform(get("/api/mis-deudas").session(sesion)).andExpect(jsonPath("$[0].estado").value("PAGADO"));
    }

    @Test
    void elValorNuevoLlegaALaCuotaPendienteDeUnMesQueAunNoComienza() throws Exception {
        long pendiente = inscribir("99000093-K", "Scouts", "900000031", "2027-03-20");
        long pagado = inscribir("99000094-8", "Scouts", "900000031", "2027-03-20");
        MockHttpSession sesion = como("ROLE_TESORERO");
        pagar(sesion, pagado, deuda(pagado, "Cuota mensual")).andExpect(status().isCreated());
        reloj.fijar("2027-03-28");

        valor(sesion, "8000", "2027-04").andExpect(status().isOk());
        entityManager.clear();
        cobroService.crearPendientes();

        assertThat(montos(pendiente)).containsExactly(tuple("2027-04", 8000));
        assertThat(montos(pagado)).containsExactly(tuple("2027-04", 7000));
        assertThat(registro("CAMBIAR_VALOR"))
                .containsExactly("CUOTA_MENSUAL desde 2027-04: 7000 a 8000, 1 cuotas pendientes cambiadas");
    }

    @Test
    void conDosValoresFuturosCadaUnoLlegaSoloASusMeses() throws Exception {
        long id = inscribir("99000093-K", "Scouts", "900000031", "2027-04-10");
        MockHttpSession sesion = como("ROLE_TESORERO");
        for (String mes : new String[]{"2027-05", "2027-06", "2027-07"}) {
            deudaRepo.crearDeBeneficiario(id, "CUOTA_MENSUAL", BigDecimal.valueOf(7000), mes,
                    LocalDate.parse(mes + "-15"));
        }
        valor(sesion, "9000", "2027-07").andExpect(status().isOk());
        valor(sesion, "8000", "2027-05").andExpect(status().isOk());
        entityManager.clear();

        // La de abril ya comenzó
        assertThat(montos(id)).containsExactlyInAnyOrder(tuple("2027-04", 7000), tuple("2027-05", 8000),
                tuple("2027-06", 8000), tuple("2027-07", 9000));
    }

    private long crear(MockHttpSession sesion, String motivo, String monto, String vence, String destino)
            throws Exception {
        String cuerpo = cobrar(sesion, motivo, monto, vence, destino).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private String aUnidad(String nombre) {
        return "\"unidadId\": " + unidad(nombre);
    }

    private ResultActions editar(MockHttpSession sesion, long id, String motivo, String monto, String vence)
            throws Exception {
        MockHttpServletRequestBuilder pedido = put("/api/cobros/" + id);
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\": \"%s\", \"monto\": %s, \"vence\": \"%s\"}".formatted(motivo, monto, vence)));
    }

    private ResultActions anular(MockHttpSession sesion, long id, String motivo) throws Exception {
        return enviar(sesion, "/api/cobros/" + id + "/anular", "{\"motivo\": \"%s\"}".formatted(motivo));
    }

    private ResultActions anularCredencial(MockHttpSession sesion, long deudaId, String motivo) throws Exception {
        return enviar(sesion, "/api/credenciales/" + deudaId + "/anular", "{\"motivo\": \"%s\"}".formatted(motivo));
    }

    private ResultActions agregarCredencial(MockHttpSession sesion, Usuario usuario) throws Exception {
        return enviar(sesion, "/api/credenciales", "{\"usuarioId\": %d}".formatted(usuario.getId()));
    }

    private ResultActions valor(MockHttpSession sesion, String monto, String mes) throws Exception {
        return enviar(sesion, "/api/valores",
                "{\"tipo\": \"CUOTA_MENSUAL\", \"monto\": %s, \"mes\": \"%s\"}".formatted(monto, mes));
    }

    private Long credencialDe(long beneficiarioId, String temporada) {
        return deudas(beneficiarioId).stream()
                .filter(d -> d.getTipo() == Deuda.TipoDeuda.REGISTRO && d.getMesRef().equals(temporada))
                .findFirst().orElseThrow().getId();
    }

    private ResultActions pagarCredencial(MockHttpSession sesion, Usuario usuario) throws Exception {
        return enviar(sesion, "/api/pagos", "{\"usuarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}"
                .formatted(usuario.getId(), credencialDe(usuario).getId()));
    }

    private Deuda credencialDe(Usuario usuario) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getUsuario() != null && d.getUsuario().getId().equals(usuario.getId()))
                .findFirst().orElseThrow();
    }

    private List<org.assertj.core.groups.Tuple> montos(long beneficiarioId) {
        return deudas(beneficiarioId).stream().filter(d -> d.getTipo() == Deuda.TipoDeuda.CUOTA_MENSUAL)
                .map(d -> tuple(d.getMesRef(), d.getMonto().intValue())).toList();
    }

    private List<String> registro(String accion) {
        return registroRepo.findAll().stream().filter(r -> r.getAccion().equals(accion))
                .map(RegistroCambio::getDetalle).toList();
    }

    private String texto(MockHttpSession sesion, String ruta) throws Exception {
        return mvc.perform(get(ruta).session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private long inscribir(String rut, String unidad, String telefono, String dia) {
        reloj.fijar(dia);
        return inscribir(rut, unidad, telefono);
    }

    private long inscribir(String rut, String unidad) {
        return inscribir(rut, unidad, APODERADO);
    }

    private long inscribir(String rut, String unidad, String telefono) {
        return Inscribir.completo(beneficiarioService, beneficiarioRepo, "Niño", rut, null,
                unidad(unidad), new ApoderadoRequest("Apoderado Prueba", null, telefono),
                admin.getId());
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
        Completar.alEntrar(usuarioRepo, beneficiarioRepo, con);
        return (MockHttpSession) enviar(new MockHttpSession(), "/api/sesion",
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(con, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private ResultActions cobrar(MockHttpSession sesion, String motivo, String monto, String vence, String destino)
            throws Exception {
        return enviar(sesion, "/api/cobros", "{\"motivo\": \"%s\", \"monto\": %s, \"vence\": \"%s\", %s}"
                .formatted(motivo, monto, vence, destino));
    }

    private ResultActions pagar(MockHttpSession sesion, long beneficiarioId, Long deudaId) throws Exception {
        return enviar(sesion, "/api/pagos", "{\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}"
                .formatted(beneficiarioId, deudaId));
    }

    private ResultActions ver(MockHttpSession sesion, long beneficiarioId) throws Exception {
        return mvc.perform(get("/api/beneficiarios/" + beneficiarioId + "/deudas").session(sesion));
    }

    private Long deuda(long beneficiarioId, String motivo) {
        String porTipo = motivo.equals("Cuota mensual") ? "CUOTA_MENSUAL" : "BENEFICIOS";
        return deudas(beneficiarioId).stream().filter(d -> d.getTipo().name().equals(porTipo))
                .findFirst().orElseThrow().getId();
    }

    private List<Deuda> extraordinarios(long beneficiarioId) {
        return deudas(beneficiarioId).stream().filter(d -> d.getTipo() == Deuda.TipoDeuda.BENEFICIOS).toList();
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
}
