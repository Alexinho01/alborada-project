package com.test.alboradaproject;

import com.test.alboradaproject.config.TareaCobros;
import com.test.alboradaproject.domain.entities.*;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.CobroService;
import com.jayway.jsonpath.JsonPath;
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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class CambioTests {

    private static final String CLAVE = "clave-de-prueba";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RelojDePrueba.Reloj reloj;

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

    @Autowired
    private CobroService cobroService;

    @Autowired
    private TareaCobros tarea;

    private MockHttpSession tesorero;
    private MockHttpSession scouts;
    private Usuario familia;
    private long ana;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar("2026-09-10");
        familia = usuario("familia", null, "ROLE_APODERADO");
        ana = beneficiario("Ana", "99000201-0", familia);
        usuario("tesorero", null, "ROLE_TESORERO");
        usuario("jefe", "Scouts", "ROLE_RESPONSABLE_UNIDAD");
        tesorero = entrar("tesorero");
        scouts = entrar("jefe");
        cobroService.crearPendientes();
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void losMesesDelRecesoNoSeCobranAlVolver() throws Exception {
        marcar("RECESO", "2026-09-10");
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PERDONADA"));

        reloj.fijar("2027-03-20");
        tarea.cadaDia();
        marcar("VUELTA", "2027-03-10");
        tarea.cadaDia();
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PERDONADA"),
                Map.entry("2027-03", "PENDIENTE"));
    }

    @Test
    void volverElMismoMesReviveLaCuotaPerdonadaConElValorVigente() throws Exception {
        marcar("RECESO", "2026-09-01");
        marcar("VUELTA", "2026-09-10");
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PENDIENTE"));
    }

    @Test
    void volverDespuesDel15CobraDesdeElMesSiguiente() throws Exception {
        marcar("RECESO", "2026-09-01");
        reloj.fijar("2026-11-20");
        marcar("VUELTA", "2026-11-16");
        tarea.cadaDia();
        reloj.fijar("2026-12-01");
        tarea.cadaDia();
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PERDONADA"),
                Map.entry("2026-12", "PENDIENTE"));
    }

    @Test
    void volverConFechaPasadaCobraDesdeEsaFecha() throws Exception {
        marcar("RECESO", "2026-09-10");
        reloj.fijar("2027-01-10");
        marcar("VUELTA", "2026-11-05");
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PERDONADA"),
                Map.entry("2026-11", "PENDIENTE"), Map.entry("2026-12", "PENDIENTE"),
                Map.entry("2027-01", "PENDIENTE"));
    }

    @Test
    void lasCuotasAdelantadasSiguenPagadasYNoSeDuplican() throws Exception {
        enviar(tesorero, post("/api/pagos"), ("{\"beneficiarioId\": %d, \"deudaIds\": [%d],"
                + " \"adelantarHasta\": \"2026-11\", \"medio\": \"EFECTIVO\"}").formatted(ana, deuda(ana, "2026-09")))
                .andExpect(status().isCreated());
        marcar("RECESO", "2026-09-10");
        reloj.fijar("2027-01-05");
        marcar("VUELTA", "2027-01-05");
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PAGADO"), Map.entry("2026-10", "PAGADO"),
                Map.entry("2026-11", "PAGADO"), Map.entry("2027-01", "PENDIENTE"));
    }

    @Test
    void unaFechaFuturaLaAplicaLaTareaAntesDeCrearLaCuota() throws Exception {
        marcar("RECESO", "2026-10-01");
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PENDIENTE"));
        pedir(tesorero, ana, "RETIRO", "2026-09-10").andExpect(status().isConflict());
        long id = numero(leer(tesorero, "/api/beneficiarios/" + ana + "/cambios"), "$.pedido.id");
        cancelar(scouts, id).andExpect(status().isForbidden());
        cancelar(tesorero, id).andExpect(status().isNoContent());
        cancelar(tesorero, id).andExpect(status().isConflict());
        marcar("RECESO", "2026-10-01");

        // La tarea parte tarde y se repite
        reloj.fijar("2026-10-03");
        tarea.cadaDia();
        tarea.cadaDia();
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PERDONADA"));
        assertThat(registro("APLICAR_CAMBIO")).containsExactly(
                "beneficiario " + ana + ", receso desde 2026-10-01");
    }

    @Test
    void anularUnPagoDeQuienEstaEnRecesoDejaLaCuotaPendiente() throws Exception {
        long pago = id(pagar(deuda(ana, "2026-09")));
        marcar("RECESO", "2026-09-10");
        enviar(tesorero, post("/api/pagos/" + pago + "/anular"), "{\"motivo\": \"Error\"}")
                .andExpect(status().isOk());
        tarea.cadaDia();
        assertThat(cuotas(ana)).containsExactly(Map.entry("2026-09", "PENDIENTE"));
    }

    @Test
    void laCuotaPerdonadaNoSeDebeNiSePaga() throws Exception {
        long cuota = deuda(ana, "2026-09");
        reloj.fijar("2026-09-20");
        marcar("RECESO", "2026-09-20");

        pagar(cuota).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Una de las deudas está perdonada"));
        String lista = leer(tesorero, "/api/beneficiarios");
        assertThat(JsonPath.<List<Object>>read(lista, "$[?(@.id == " + ana + ")].situacion")).containsExactly("RECESO");
        assertThat(JsonPath.<List<Object>>read(lista, "$[?(@.id == " + ana + ")].desde")).containsExactly("2026-09-20");
        // Solo queda la credencial
        assertThat(JsonPath.<List<Number>>read(lista, "$[?(@.id == " + ana + ")].deudaPendiente")
                .getFirst().intValue()).isEqualTo(14500);
        assertThat(leer(tesorero, "/api/atrasados")).doesNotContain("\"Ana\"");
        String planilla = leer(tesorero, "/api/planilla");
        String persona = "$.personas[?(@.beneficiarioId == " + ana + ")]";
        assertThat(JsonPath.<List<String>>read(planilla, persona + ".deudas[?(@.mes == '2026-09' && @.tipo == 'CUOTA_MENSUAL')].estado"))
                .containsExactly("PERDONADA");
        assertThat(JsonPath.<List<Number>>read(planilla, persona + ".atrasado").getFirst().intValue()).isZero();
    }

    @Test
    void loPagadoSeQuedaEnLaUnidadAnterior() throws Exception {
        pagar(deuda(ana, "2026-09")).andExpect(status().isCreated());
        String antes = leer(tesorero, "/api/planilla");

        reloj.fijar("2026-09-20");
        long pedido = numero(texto(pedir(scouts, ana, "UNIDAD", null).andExpect(status().isCreated())), "$.id");
        responder(deGrupo(), pedido, true, null).andExpect(status().isNoContent());
        String despues = leer(tesorero, "/api/planilla");
        assertThat(JsonPath.<Object>read(despues, "$.reparto")).isEqualTo(JsonPath.read(antes, "$.reparto"));
        assertThat(JsonPath.<Object>read(despues, "$.dinero")).isEqualTo(JsonPath.read(antes, "$.dinero"));
        assertThat(total(despues, "Scouts")).isEqualTo(7000);

        reloj.fijar("2026-10-05");
        tarea.cadaDia();
        pagar(deuda(ana, "2026-10")).andExpect(status().isCreated());
        String luego = leer(tesorero, "/api/planilla");
        assertThat(total(luego, "Scouts")).isEqualTo(7000);
        assertThat(total(luego, "Pioneros")).isEqualTo(7000);
        for (String unidad : List.of("Scouts", "Pioneros")) {
            assertThat(JsonPath.<List<Integer>>read(luego, "$.dinero.unidades[?(@.unidad == '" + unidad + "')].recaudado"))
                    .isEqualTo(JsonPath.<List<Integer>>read(luego,
                            "$.reparto[?(@.unidad == '" + unidad + "')].parteUnidad").stream()
                            .map(n -> ((Number) n).intValue()).toList());
        }
    }

    @Test
    void elSaldoDeUnRetiroSumaUnaSolaVezAlGrupo() throws Exception {
        enviar(tesorero, post("/api/saldos"),
                "{\"beneficiarioId\": %d, \"monto\": 3000, \"motivo\": \"Traía\"}".formatted(ana))
                .andExpect(status().isCreated());
        long antes = numero(leer(tesorero, "/api/planilla"), "$.dinero.grupo.recaudado");
        marcar("RECESO", "2026-09-10");
        marcar("RETIRO", "2026-09-10");
        tarea.cadaDia();
        tarea.cadaDia();
        String planilla = leer(tesorero, "/api/planilla");
        assertThat(numero(planilla, "$.dinero.grupo.recaudado")).isEqualTo(antes + 3000);
        assertThat(JsonPath.<List<Number>>read(planilla, "$.personas[?(@.beneficiarioId == " + ana + ")].saldo")
                .stream().mapToInt(Number::intValue).sum()).isZero();
        enviar(tesorero, post("/api/saldos"), ("{\"beneficiarioId\": %d, \"monto\": 1,"
                + " \"motivo\": \"Retiro: queda para el grupo\"}").formatted(ana))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cadaRolPideYRespondeSoloLoSuyo() throws Exception {
        usuario("asistente", "Scouts", "ROLE_ASISTENTE_UNIDAD");
        usuario("pioneros", "Pioneros", "ROLE_RESPONSABLE_UNIDAD");
        usuario("guias", "Guías", "ROLE_RESPONSABLE_UNIDAD");
        usuario("grupo", null, "ROLE_ASISTENTE_GRUPO");
        MockHttpSession asistente = entrar("asistente");
        MockHttpSession pioneros = entrar("pioneros");
        MockHttpSession guias = entrar("guias");
        MockHttpSession grupo = entrar("grupo");
        MockHttpSession apoderado = entrar("familia");
        String ruta = "/api/beneficiarios/" + ana + "/cambios";

        for (MockHttpSession ajeno : List.of(asistente, apoderado)) {
            pedir(ajeno, ana, "RECESO", "2026-09-10").andExpect(status().isForbidden());
            enviar(ajeno, get(ruta), "").andExpect(status().isForbidden());
            enviar(ajeno, get("/api/cambios"), "").andExpect(status().isForbidden());
        }
        pedir(pioneros, ana, "RECESO", "2026-09-10").andExpect(status().isForbidden());
        pedir(pioneros, 999999, "RECESO", "2026-09-10").andExpect(status().isForbidden());
        enviar(pioneros, get(ruta), "").andExpect(status().isForbidden());
        pedir(grupo, ana, "RECESO", "2026-09-10").andExpect(status().isForbidden());
        pedir(tesorero, ana, "UNIDAD", null).andExpect(status().isForbidden());

        // El pedido de receso lo confirma solo tesorería, y el dirigente no recibe montos
        long receso = numero(texto(pedir(scouts, ana, "RECESO", "2026-09-10")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.estado").value("PENDIENTE"))), "$.id");
        String delJefe = leer(scouts, "/api/cambios");
        assertThat(JsonPath.<Object>read(delJefe, "$[0].saldo")).isNull();
        assertThat(JsonPath.<Object>read(delJefe, "$[0].monto")).isNull();
        assertThat(numero(leer(tesorero, "/api/cambios"), "$[0].monto")).isEqualTo(7000);
        assertThat(JsonPath.<List<Object>>read(leer(grupo, "/api/cambios"), "$")).isEmpty();
        assertThat(JsonPath.<List<Object>>read(leer(pioneros, "/api/cambios"), "$")).isEmpty();
        responder(scouts, receso, true, null).andExpect(status().isForbidden());
        responder(grupo, receso, true, null).andExpect(status().isForbidden());
        cancelar(pioneros, receso).andExpect(status().isForbidden());
        cancelar(pioneros, 999999).andExpect(status().isForbidden());
        responder(tesorero, receso, false, null).andExpect(status().isBadRequest());
        responder(tesorero, receso, false, "x".repeat(501)).andExpect(status().isBadRequest());
        responder(tesorero, receso, false, "Motivo de salud").andExpect(status().isNoContent());
        responder(tesorero, receso, true, null).andExpect(status().isConflict());
        assertThat(leer(scouts, ruta)).contains("Motivo de salud");
        assertThat(registroRepo.findAll()).noneMatch(r -> String.valueOf(r.getDetalle()).contains("salud"));

        // La unidad nueva ve quién es y de dónde viene, nada más
        long cambio = numero(texto(pedir(grupo, ana, "UNIDAD", null).andExpect(status().isCreated())), "$.id");
        String deLaNueva = leer(pioneros, "/api/cambios");
        assertThat(deLaNueva).contains("\"Ana\"").doesNotContain("99000201", "beneficiario");
        assertThat(JsonPath.<Object>read(deLaNueva, "$[0].pidio")).isNull();
        assertThat(JsonPath.<Boolean>read(deLaNueva, "$[0].puedeCancelar")).isFalse();
        enviar(pioneros, get("/api/beneficiarios/" + ana), "").andExpect(status().isForbidden());
        enviar(pioneros, get("/api/beneficiarios/" + ana + "/asistencia"), "").andExpect(status().isForbidden());
        assertThat(JsonPath.<List<Object>>read(leer(guias, "/api/cambios"), "$")).isEmpty();
        responder(guias, cambio, true, null).andExpect(status().isForbidden());
        cancelar(pioneros, cambio).andExpect(status().isForbidden());

        responder(pioneros, cambio, true, null).andExpect(status().isNoContent());
        enviar(pioneros, get("/api/beneficiarios/" + ana), "").andExpect(status().isOk());
        enviar(pioneros, get("/api/beneficiarios/" + ana + "/asistencia"), "").andExpect(status().isOk());
        enviar(scouts, get("/api/beneficiarios/" + ana), "").andExpect(status().isForbidden());
        enviar(scouts, get(ruta), "").andExpect(status().isForbidden());
        enviar(scouts, get("/api/beneficiarios/" + ana + "/asistencia"), "").andExpect(status().isForbidden());
    }

    @Test
    void laListaTraeALosInactivosAparte() throws Exception {
        marcar("RECESO", "2026-09-01");
        String lista = leer(scouts, "/api/lista");
        assertThat(JsonPath.<List<Object>>read(lista, "$.beneficiarios")).isEmpty();
        assertThat(JsonPath.<String>read(lista, "$.inactivos[0].situacion")).isEqualTo("RECESO");
        assertThat(JsonPath.<String>read(lista, "$.inactivos[0].desde")).isEqualTo("2026-09-01");
    }

    private MockHttpSession deGrupo() throws Exception {
        usuario("grupo", null, "ROLE_RESPONSABLE_GRUPO");
        return entrar("grupo");
    }

    private ResultActions pedir(MockHttpSession sesion, long id, String tipo, String desde) throws Exception {
        return enviar(sesion, post("/api/beneficiarios/" + id + "/cambios"), "{\"tipo\": \"%s\", \"desde\": %s}"
                .formatted(tipo, desde == null ? null : "\"" + desde + "\""));
    }

    // Lo que marca el tesorero queda aceptado
    private void marcar(String tipo, String desde) throws Exception {
        pedir(tesorero, ana, tipo, desde).andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACEPTADO"));
    }

    private ResultActions responder(MockHttpSession sesion, long id, boolean aceptar, String respuesta)
            throws Exception {
        return enviar(sesion, put("/api/cambios/" + id + "/respuesta"), "{\"aceptar\": %s, \"respuesta\": %s}"
                .formatted(aceptar, respuesta == null ? null : "\"" + respuesta + "\""));
    }

    private ResultActions cancelar(MockHttpSession sesion, long id) throws Exception {
        return enviar(sesion, post("/api/cambios/" + id + "/cancelar"), "");
    }

    private ResultActions pagar(long deuda) throws Exception {
        return enviar(tesorero, post("/api/pagos"),
                "{\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}".formatted(ana, deuda));
    }

    private long total(String planilla, String unidad) {
        return JsonPath.<List<Number>>read(planilla, "$.reparto[?(@.unidad == '" + unidad + "')].total")
                .getFirst().longValue();
    }

    private Map<String, String> cuotas(long id) {
        return deudaRepo.findByBeneficiarioId(id).stream()
                .filter(d -> d.getTipo() == Deuda.TipoDeuda.CUOTA_MENSUAL)
                .collect(Collectors.toMap(Deuda::getMesRef, Deuda::getEstado, (a, b) -> a, java.util.TreeMap::new));
    }

    private long deuda(long id, String mes) {
        return deudaRepo.findByBeneficiarioId(id).stream()
                .filter(d -> d.getTipo() == Deuda.TipoDeuda.CUOTA_MENSUAL && d.getMesRef().equals(mes))
                .findFirst().orElseThrow().getId();
    }

    // Cada petición parte sin nada en memoria, como en el servidor
    private ResultActions enviar(MockHttpSession sesion, MockHttpServletRequestBuilder pedido, String cuerpo)
            throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private String leer(MockHttpSession sesion, String ruta) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return texto(mvc.perform(get(ruta).session(sesion)).andExpect(status().isOk()));
    }

    private String texto(ResultActions respuesta) throws Exception {
        return respuesta.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private long numero(String json, String ruta) {
        return ((Number) JsonPath.read(json, ruta)).longValue();
    }

    private List<Integer> numeros(String json, String ruta) {
        return JsonPath.<List<Number>>read(json, ruta).stream().map(Number::intValue).toList();
    }

    private long id(ResultActions respuesta) throws Exception {
        return numero(texto(respuesta.andExpect(status().isCreated())), "$.id");
    }

    private List<String> registro(String accion) {
        return registroRepo.findAll().stream().filter(r -> r.getAccion().equals(accion))
                .map(RegistroCambio::getDetalle).toList();
    }

    private long beneficiario(String nombre, String rut, Usuario apoderado) {
        Beneficiario b = new Beneficiario();
        b.setNombre(nombre);
        b.setRut(rut);
        b.setFechaNacimiento(LocalDate.of(2015, 3, 2));
        b.setUnidad(unidadRepo.findByNombre("Scouts").orElseThrow());
        if (apoderado != null) {
            b.getApoderados().add(apoderado);
        }
        return beneficiarioRepo.save(b).getId();
    }

    private Usuario usuario(String nombre, String unidad, String rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(nombre + "@prueba.invalid");
        u.setContrasena(encoder.encode(CLAVE));
        u.getRoles().add(roleRepo.findByNombre(rol).orElseThrow());
        if (unidad != null) {
            u.setUnidad(unidadRepo.findByNombre(unidad).orElseThrow());
        }
        return usuarioRepo.save(u);
    }

    private MockHttpSession entrar(String nombre) throws Exception {
        return (MockHttpSession) enviar(new MockHttpSession(), post("/api/sesion"),
                "{\"usuario\": \"%s@prueba.invalid\", \"contrasena\": \"%s\"}".formatted(nombre, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }
}
