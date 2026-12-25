package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.BeneficiarioService;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class BeneficioTests {

    private static final String CLAVE = "clave-de-prueba";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RelojDePrueba.Reloj reloj;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private PagoRepository pagoRepo;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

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
    private MockHttpSession tesorero;
    // Ana y Beto son hermanos en Scouts; Carla es de otra familia, en Lobatos
    private long ana;
    private long beto;
    private long carla;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar("2026-05-10");
        admin = usuario("jefatura", "ROLE_ADMIN");
        ana = inscribir("Ana", "99000090-5", "Scouts", "900000031");
        beto = inscribir("Beto", "99000091-3", "Scouts", "900000031");
        carla = inscribir("Carla", "99000092-1", "Lobatos", "900000032");
        tesorero = como("ROLE_TESORERO");
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void lasVentasPaganLoObligatorioYElRestoQuedaDeSaldo() throws Exception {
        long rifa = crear("Rifa", 2500, 2, "Scouts");

        vender(rifa, ana, 6, "EFECTIVO").andExpect(status().isCreated())
                .andExpect(jsonPath("$.alGrupo").value(5000.0))
                .andExpect(jsonPath("$.alSaldo").value(10000));
        // Vender menos igual paga todo lo obligatorio
        vender(rifa, beto, 1, "TRANSFERENCIA").andExpect(status().isCreated())
                .andExpect(jsonPath("$.alGrupo").value(5000.0))
                .andExpect(jsonPath("$.alSaldo").value(0));

        assertThat(saldo(ana)).isEqualTo(10000);
        assertThat(saldo(beto)).isZero();
        String ventas = leer("/api/beneficios/" + rifa + "/ventas");
        assertThat(JsonPath.<List<String>>read(ventas, "$.personas[*].nombre")).containsExactly("Ana", "Beto");
        assertThat(persona(ventas, "Ana")).containsEntry("pagado", true).containsEntry("vendidas", 6)
                .containsEntry("medio", "EFECTIVO").containsEntry("fecha", "2026-05-10T12:00:00");
        assertThat(persona(ventas, "Beto")).containsEntry("vendidas", null).containsEntry("medio", "TRANSFERENCIA");
        mvc.perform(get("/api/beneficios").session(tesorero))
                .andExpect(jsonPath("$[0].nombre").value("Rifa"))
                .andExpect(jsonPath("$[0].unidad").value("Scouts"))
                .andExpect(jsonPath("$[0].personas").value(2))
                .andExpect(jsonPath("$[0].pagaron").value(2))
                .andExpect(jsonPath("$[0].alGrupo").value(10000.0))
                .andExpect(jsonPath("$[0].aSaldos").value(10000.0))
                .andExpect(jsonPath("$[0].anulado").value(false));
        assertThat(motivos(ana)).containsExactly("Rifa: vendió 4 de más, en efectivo");

        vender(rifa, ana, 7, "EFECTIVO").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya anotaste su venta. Anúlala para corregirla"));
        vender(rifa, beto, 2, "EFECTIVO").andExpect(status().isConflict());
        vender(rifa, beto, 3, "EFECTIVO").andExpect(status().isCreated())
                .andExpect(jsonPath("$.alGrupo").value(0))
                .andExpect(jsonPath("$.alSaldo").value(2500));
        vender(rifa, carla, 3, "EFECTIVO").andExpect(status().isConflict());
        vender(rifa, -1, 3, "EFECTIVO").andExpect(status().isNotFound());
        vender(-1, ana, 3, "EFECTIVO").andExpect(status().isNotFound());
        for (String malo : new String[]{"0", "10001", "null"}) {
            enviar(tesorero, post("/api/beneficios/" + rifa + "/ventas"),
                    "{\"beneficiarioId\": %d, \"vendidas\": %s, \"medio\": \"EFECTIVO\"}".formatted(ana, malo))
                    .andExpect(status().isBadRequest());
        }
        vender(rifa, ana, 3, "SALDO").andExpect(status().isBadRequest());
        assertThat(registro("ANOTAR_VENTA")).hasSize(3).allMatch(d -> !d.contains("Ana") && !d.contains("Beto"));
    }

    @Test
    void sinObligatoriasNadieDebeYTodoVaASaldos() throws Exception {
        long lota = crear("Lota", 1000, 0, null);

        assertThat(deudaRepo.findAll()).noneMatch(d -> d.getTipo() == Deuda.TipoDeuda.BENEFICIOS);
        mvc.perform(get("/api/beneficios").session(tesorero))
                .andExpect(jsonPath("$[0].personas").value(3))
                .andExpect(jsonPath("$[0].pagaron").value(0))
                .andExpect(jsonPath("$[0].anulado").value(false));
        mvc.perform(get("/api/cobros").session(tesorero))
                .andExpect(jsonPath("$[0].beneficio").value(true))
                .andExpect(jsonPath("$[0].anulado").value(false))
                .andExpect(jsonPath("$[0].deudas").value(0));
        // Nadie lo debe, así que no ocupa una columna de la planilla
        assertThat(JsonPath.<List<Boolean>>read(leer("/api/planilla"), "$.cobros[*].beneficio")).isEmpty();

        vender(lota, carla, 4, "EFECTIVO").andExpect(status().isCreated())
                .andExpect(jsonPath("$.alGrupo").value(0))
                .andExpect(jsonPath("$.alSaldo").value(4000));
        assertThat(motivos(carla)).containsExactly("Lota: vendió 4, en efectivo");
        assertThat(persona(leer("/api/beneficios/" + lota + "/ventas"), "Carla"))
                .containsEntry("pagado", false).containsEntry("vendidas", 4);

        // Con ventas, aunque estén anuladas, ya no se elimina
        anular(lota, "Error").andExpect(status().isConflict());
        anularVenta(lota, carla, "Error").andExpect(status().isOk());
        assertThat(saldo(carla)).isZero();
        anularVenta(lota, carla, "Error").andExpect(status().isConflict());
        anular(lota, "Error").andExpect(status().isConflict());

        long otra = crear("Otra lota", 1000, 0, "Scouts");
        anular(otra, "Me equivoqué").andExpect(status().isOk());
        mvc.perform(get("/api/beneficios").session(tesorero)).andExpect(jsonPath("$.length()").value(1));
        assertThat(registro("ANULAR_BENEFICIO")).containsExactly("cobro " + otra + ": Otra lota: Me equivoqué");
    }

    @Test
    void crearCorregirYAnularSiguenLasReglasDeUnCobro() throws Exception {
        for (String malo : new String[]{
                "\"nombre\": \" \", \"valorVenta\": 100, \"obligatorias\": 1, \"vence\": \"2026-07-01\"",
                "\"nombre\": \"x\", \"valorVenta\": 0, \"obligatorias\": 1, \"vence\": \"2026-07-01\"",
                "\"nombre\": \"x\", \"valorVenta\": 10.5, \"obligatorias\": 0, \"vence\": \"2026-07-01\"",
                "\"nombre\": \"x\", \"valorVenta\": 100, \"obligatorias\": -1, \"vence\": \"2026-07-01\"",
                "\"nombre\": \"x\", \"valorVenta\": 100, \"obligatorias\": 101, \"vence\": \"2026-07-01\"",
                "\"nombre\": \"x\", \"valorVenta\": 100, \"obligatorias\": 0, \"vence\": \"2026-05-09\""}) {
            enviar(tesorero, post("/api/beneficios"), "{%s, \"todoElGrupo\": true}".formatted(malo))
                    .andExpect(status().isBadRequest());
        }
        long rifa = crear("Rifa", 2500, 2, "Scouts");
        long lota = crear("Lota", 1000, 0, null);
        crearPedido("Rifa", 100, 1, "Scouts").andExpect(status().isConflict());
        crearPedido("Rifa", 100, 0, "Scouts").andExpect(status().isConflict());
        crearPedido("lota", 100, 0, "Scouts").andExpect(status().isConflict());

        for (long id : new long[]{rifa, lota}) {
            enviar(tesorero, put("/api/cobros/" + id), "{\"motivo\": \"y\", \"monto\": 1, \"vence\": \"2026-07-01\"}")
                    .andExpect(status().isConflict());
            enviar(tesorero, post("/api/cobros/" + id + "/anular"), "{\"motivo\": \"y\"}")
                    .andExpect(status().isConflict());
        }
        editar(rifa, "Rifa de invierno", "2026-08-01").andExpect(status().isOk());
        editar(lota, "Lota de invierno", "2026-08-01").andExpect(status().isOk());
        editar(lota, "Rifa de invierno", "2026-08-01").andExpect(status().isConflict());
        editar(-1, "x", "2026-08-01").andExpect(status().isNotFound());
        entityManager.flush();
        mvc.perform(get("/api/beneficios").session(tesorero))
                .andExpect(jsonPath("$[0].nombre").value("Lota de invierno"))
                .andExpect(jsonPath("$[0].vence").value("2026-08-01"))
                .andExpect(jsonPath("$[1].nombre").value("Rifa de invierno"))
                .andExpect(jsonPath("$[1].valorVenta").value(2500.0));

        vender(rifa, ana, 2, "EFECTIVO").andExpect(status().isCreated());
        anular(rifa, "Error").andExpect(status().isConflict());
        anularVenta(rifa, ana, "Error").andExpect(status().isOk());
        anular(rifa, "Error").andExpect(status().isOk());
        entityManager.flush();
        mvc.perform(get("/api/beneficios").session(tesorero)).andExpect(jsonPath("$[1].anulado").value(true));
        vender(rifa, ana, 2, "EFECTIVO").andExpect(status().isConflict());
    }

    @Test
    void anularUnaVentaAnulaSuPagoYSoloSuSaldo() throws Exception {
        long rifa = crear("Rifa", 2500, 2, "Scouts");
        vender(rifa, ana, 4, "EFECTIVO").andExpect(status().isCreated());

        anularVenta(rifa, ana, "Eran otras").andExpect(status().isOk());
        entityManager.flush();
        assertThat(saldo(ana)).isZero();
        assertThat(deuda(ana, "BENEFICIOS").getEstado()).isEqualTo("PENDIENTE");
        // El apoderado ve sus movimientos: el motivo escrito queda solo en el registro
        assertThat(motivos(ana)).contains("Se anuló el pago").noneMatch(m -> m.contains("Eran otras"));

        // Lo obligatorio pagado en Pagos y lo de más anotado aparte: solo se quita el saldo
        pagar(ana, "\"medio\": \"EFECTIVO\"", deuda(ana, "BENEFICIOS")).andExpect(status().isCreated());
        vender(rifa, ana, 3, "EFECTIVO").andExpect(status().isCreated());
        anularVenta(rifa, ana, "Error").andExpect(status().isOk());
        assertThat(saldo(ana)).isZero();
        assertThat(deuda(ana, "BENEFICIOS").getEstado()).isEqualTo("PAGADO");
        assertThat(registro("ANULAR_VENTA")).hasSize(2);

        // Un pago con otras deudas se anula en Pagos
        pagar(beto, "\"medio\": \"EFECTIVO\"", deuda(beto, "BENEFICIOS"), deuda(beto, "CUOTA_MENSUAL"))
                .andExpect(status().isCreated());
        anularVenta(rifa, beto, "Error").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ese pago incluye otras deudas: anúlalo en Pagos"));
    }

    @Test
    void noSeAnulaUnaVentaCuyoSaldoYaSeUso() throws Exception {
        long rifa = crear("Rifa", 2500, 2, "Scouts");
        vender(rifa, ana, 6, "EFECTIVO").andExpect(status().isCreated());
        long venta = deuda(ana, "BENEFICIOS").getPago().getId();
        pagar(ana, "\"saldoDe\": %d, \"saldoUsado\": 7000".formatted(ana), deuda(ana, "CUOTA_MENSUAL"))
                .andExpect(status().isCreated());

        anularPago(venta).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ese saldo ya se usó. Primero anula el pago donde se usó"));
    }

    @Test
    void elSaldoPagaTodoOUnaParteYAlAnularVuelve() throws Exception {
        cargar(ana, 10000).andExpect(status().isCreated());

        pagar(ana, "\"saldoDe\": %d, \"saldoUsado\": 7000".formatted(ana), deuda(ana, "CUOTA_MENSUAL"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.medio").value("SALDO"));
        assertThat(saldo(ana)).isEqualTo(3000);
        // La credencial, en un pago mixto
        pagar(ana, "\"saldoDe\": %d, \"saldoUsado\": 3000".formatted(ana), deuda(ana, "REGISTRO"))
                .andExpect(status().isBadRequest());
        pagar(ana, "\"medio\": \"EFECTIVO\", \"saldoDe\": %d, \"saldoUsado\": 3000".formatted(ana),
                deuda(ana, "REGISTRO")).andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(14500.0));
        assertThat(saldo(ana)).isZero();
        assertThat(motivos(ana)).contains("Pagó la cuota de mayo", "Pagó la credencial");
        entityManager.flush();
        mvc.perform(get("/api/pagos?medio=SALDO").session(tesorero))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].saldoUsado").value(7000.0));
        mvc.perform(get("/api/pagos?medio=EFECTIVO").session(tesorero))
                .andExpect(jsonPath("$[0].saldoUsado").value(3000.0));
        assertThat(persona(leer("/api/planilla"), "Ana")).containsEntry("saldo", 0.0);

        anularPago(deuda(ana, "REGISTRO").getPago().getId()).andExpect(status().isOk());
        entityManager.flush();
        assertThat(saldo(ana)).isEqualTo(3000);
        assertThat(deuda(ana, "REGISTRO").getEstado()).isEqualTo("PENDIENTE");
        anularPago(deuda(ana, "CUOTA_MENSUAL").getPago().getId()).andExpect(status().isOk());
        entityManager.flush();
        assertThat(saldo(ana)).isEqualTo(10000);
    }

    @Test
    void laCredencialSePagaConSaldoYAlAnularQuedaPendiente() throws Exception {
        cargar(ana, 14500).andExpect(status().isCreated());

        pagar(ana, "\"saldoDe\": %d, \"saldoUsado\": 14500".formatted(ana), deuda(ana, "REGISTRO"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.medio").value("SALDO"));
        assertThat(saldo(ana)).isZero();

        anularPago(deuda(ana, "REGISTRO").getPago().getId()).andExpect(status().isOk());
        entityManager.flush();
        assertThat(saldo(ana)).isEqualTo(14500);
        assertThat(deuda(ana, "REGISTRO").getEstado()).isEqualTo("PENDIENTE");
    }

    @Test
    void elUsoDelSaldoTieneLimites() throws Exception {
        cargar(ana, 5000).andExpect(status().isCreated());
        Deuda cuota = deuda(ana, "CUOTA_MENSUAL");
        for (String malo : new String[]{"\"saldoDe\": %d", "\"saldoUsado\": 100",
                "\"saldoDe\": %d, \"saldoUsado\": 0", "\"saldoDe\": %d, \"saldoUsado\": -1"}) {
            pagar(ana, "\"medio\": \"EFECTIVO\", " + malo.formatted(ana), cuota).andExpect(status().isBadRequest());
        }
        pagar(ana, "\"medio\": \"SALDO\"", cuota).andExpect(status().isBadRequest());
        pagar(ana, "\"medio\": \"EFECTIVO\", \"saldoDe\": %d, \"saldoUsado\": 8000".formatted(ana), cuota)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("El saldo usado es más que el total"));
        pagar(ana, "\"medio\": \"EFECTIVO\", \"saldoDe\": %d, \"saldoUsado\": 6000".formatted(ana), cuota)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("El saldo no alcanza"));
    }

    @Test
    void sinApoderadoVinculadoTambienUsaSuPropioSaldo() throws Exception {
        cargar(ana, 7000).andExpect(status().isCreated());
        cargar(beto, 7000).andExpect(status().isCreated());
        entityManager.createNativeQuery("delete from beneficiarios_apoderados where beneficiario_id = " + ana)
                .executeUpdate();
        entityManager.clear();

        mvc.perform(get("/api/saldos/disponibles?beneficiarioId=" + ana).session(tesorero))
                .andExpect(jsonPath("$[*].nombre").value(org.hamcrest.Matchers.contains("Ana")));
    }

    @Test
    void elSaldoDeUnHermanoSirveYElDeUnAjenoNo() throws Exception {
        cargar(beto, 7000).andExpect(status().isCreated());
        cargar(ana, 1000).andExpect(status().isCreated());
        cargar(carla, 9000).andExpect(status().isCreated());
        mvc.perform(get("/api/saldos/disponibles?beneficiarioId=" + ana).session(tesorero))
                .andExpect(jsonPath("$[*].nombre").value(org.hamcrest.Matchers.contains("Ana", "Beto")));
        mvc.perform(get("/api/saldos").session(tesorero))
                .andExpect(jsonPath("$[*].nombre").value(org.hamcrest.Matchers.contains("Carla", "Beto", "Ana")))
                .andExpect(jsonPath("$[0].unidad").value("Lobatos"));

        pagar(ana, "\"saldoDe\": %d, \"saldoUsado\": 7000".formatted(carla), deuda(ana, "CUOTA_MENSUAL"))
                .andExpect(status().isConflict());
        pagar(ana, "\"saldoDe\": %d, \"saldoUsado\": 7000".formatted(beto), deuda(ana, "CUOTA_MENSUAL"))
                .andExpect(status().isCreated());
        assertThat(saldo(beto)).isZero();
        assertThat(saldo(ana)).isEqualTo(1000);
        assertThat(motivos(beto)).contains("Pagó la cuota de mayo de un hermano o hermana")
                .allMatch(m -> !m.contains("Ana"));
        anularPago(deuda(ana, "CUOTA_MENSUAL").getPago().getId()).andExpect(status().isOk());
        assertThat(saldo(beto)).isEqualTo(7000);
    }

    @Test
    void cargarCorrigeSinBajarDeCeroYElInactivoConSaldoSigueEnLaPlanilla() throws Exception {
        cargar(carla, 13000).andExpect(status().isCreated());
        cargar(carla, -13001).andExpect(status().isConflict());
        cargar(carla, -3000).andExpect(status().isCreated());
        cargar(carla, 0).andExpect(status().isBadRequest());
        cargar(-1, 100).andExpect(status().isNotFound());
        assertThat(saldo(carla)).isEqualTo(10000);
        assertThat(registro("CARGAR_SALDO")).contains("beneficiario " + carla + ", -3000: Excel 2025");

        beneficiarioRepo.findById(carla).orElseThrow().setActivo(false);
        deudaRepo.deleteAll(deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario().getId() == carla).toList());
        entityManager.flush();
        assertThat(persona(leer("/api/planilla"), "Carla")).containsEntry("saldo", 10000.0);
    }

    @Test
    void elApoderadoVeSoloElSaldoDeSusBeneficiarios() throws Exception {
        cargar(ana, 100).andExpect(status().isCreated());
        cargar(ana, 200).andExpect(status().isCreated());
        MockHttpSession apoderado = entrar("900000031");

        mvc.perform(get("/api/beneficiarios/" + ana + "/saldo").session(apoderado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(300.0))
                .andExpect(jsonPath("$.movimientos[0].monto").value(200.0))
                .andExpect(jsonPath("$.movimientos[0].motivo").value("Excel 2025"));
        mvc.perform(get("/api/beneficiarios/" + carla + "/saldo").session(apoderado)).andExpect(status().isForbidden());
        mvc.perform(get("/api/beneficiarios/-1/saldo").session(apoderado)).andExpect(status().isForbidden());
        mvc.perform(get("/api/beneficiarios/" + ana + "/saldo").session(como("ROLE_ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/api/beneficiarios/-1/saldo").session(tesorero)).andExpect(status().isNotFound());
        mvc.perform(get("/api/beneficiarios/" + ana + "/saldo")).andExpect(status().isUnauthorized());
    }

    @Test
    void soloElTesoreroYElAdministradorEntranYNadaTraeDatosPersonales() throws Exception {
        long rifa = crear("Rifa", 2500, 2, "Scouts");
        vender(rifa, ana, 6, "EFECTIVO").andExpect(status().isCreated());
        String venta = "/api/beneficios/" + rifa + "/ventas";
        List<String> lecturas = List.of("/api/beneficios", venta, "/api/saldos",
                "/api/saldos/disponibles?beneficiarioId=" + ana);
        for (String ruta : lecturas) {
            assertThat(leer(ruta)).doesNotContain("@", "900000031", "99000090", "2015-03-02", "rut", "telefono");
        }

        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"}) {
            MockHttpSession otro = como(rol);
            for (String ruta : lecturas) {
                mvc.perform(get(ruta).session(otro)).andExpect(status().isForbidden());
            }
            for (MockHttpServletRequestBuilder pedido : cambios(rifa)) {
                enviar(otro, pedido, "{}").andExpect(status().isForbidden());
            }
            if (!rol.equals("ROLE_APODERADO")) {
                mvc.perform(get("/api/beneficiarios/" + ana + "/saldo").session(otro)).andExpect(status().isForbidden());
            }
        }
        for (String ruta : lecturas) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
        for (MockHttpServletRequestBuilder pedido : cambios(rifa)) {
            enviar(new MockHttpSession(), pedido, "{}").andExpect(status().isUnauthorized());
        }
    }

    private List<MockHttpServletRequestBuilder> cambios(long id) {
        return List.of(post("/api/beneficios"), put("/api/beneficios/" + id), post("/api/beneficios/" + id + "/anular"),
                post("/api/beneficios/" + id + "/ventas"), post("/api/beneficios/" + id + "/ventas/1/anular"),
                post("/api/saldos"));
    }

    private ResultActions crearPedido(String nombre, int valor, int obligatorias, String unidad) throws Exception {
        return enviar(tesorero, post("/api/beneficios"), """
                {"nombre": "%s", "valorVenta": %d, "obligatorias": %d, "vence": "2026-07-01", "unidadId": %s,
                 "todoElGrupo": %s}""".formatted(nombre, valor, obligatorias,
                unidad == null ? null : unidad(unidad), unidad == null));
    }

    private long crear(String nombre, int valor, int obligatorias, String unidad) throws Exception {
        String cuerpo = crearPedido(nombre, valor, obligatorias, unidad).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private ResultActions editar(long id, String nombre, String vence) throws Exception {
        return enviar(tesorero, put("/api/beneficios/" + id),
                "{\"nombre\": \"%s\", \"vence\": \"%s\"}".formatted(nombre, vence));
    }

    private ResultActions anular(long id, String motivo) throws Exception {
        return enviar(tesorero, post("/api/beneficios/" + id + "/anular"), "{\"motivo\": \"%s\"}".formatted(motivo));
    }

    private ResultActions vender(long id, long beneficiarioId, int vendidas, String medio) throws Exception {
        return enviar(tesorero, post("/api/beneficios/" + id + "/ventas"),
                "{\"beneficiarioId\": %d, \"vendidas\": %d, \"medio\": \"%s\"}".formatted(beneficiarioId, vendidas, medio));
    }

    private ResultActions anularVenta(long id, long beneficiarioId, String motivo) throws Exception {
        return enviar(tesorero, post("/api/beneficios/" + id + "/ventas/" + beneficiarioId + "/anular"),
                "{\"motivo\": \"%s\"}".formatted(motivo));
    }

    private ResultActions cargar(long beneficiarioId, int monto) throws Exception {
        return enviar(tesorero, post("/api/saldos"),
                "{\"beneficiarioId\": %d, \"monto\": %d, \"motivo\": \"Excel 2025\"}".formatted(beneficiarioId, monto));
    }

    private ResultActions pagar(long beneficiarioId, String resto, Deuda... deudas) throws Exception {
        List<Long> ids = List.of(deudas).stream().map(Deuda::getId).toList();
        return enviar(tesorero, post("/api/pagos"),
                "{\"beneficiarioId\": %d, \"deudaIds\": %s, %s}".formatted(beneficiarioId, ids, resto));
    }

    private ResultActions anularPago(long pagoId) throws Exception {
        return enviar(tesorero, post("/api/pagos/" + pagoId + "/anular"), "{\"motivo\": \"Error\"}");
    }

    private ResultActions enviar(MockHttpSession sesion, MockHttpServletRequestBuilder pedido, String cuerpo)
            throws Exception {
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private String leer(String ruta) throws Exception {
        entityManager.flush();
        return mvc.perform(get(ruta).session(tesorero)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Map<String, Object> persona(String cuerpo, String nombre) {
        return JsonPath.<List<Map<String, Object>>>read(cuerpo, "$.personas[?(@.nombre == '" + nombre + "')]")
                .getFirst();
    }

    private int saldo(long beneficiarioId) {
        return movimientoRepo.saldo(beneficiarioId).intValue();
    }

    private List<String> motivos(long beneficiarioId) {
        return movimientoRepo.deBeneficiario(beneficiarioId).stream().map(m -> m.motivo()).toList();
    }

    private List<String> registro(String accion) {
        return registroRepo.findAll().stream().filter(r -> r.getAccion().equals(accion))
                .map(RegistroCambio::getDetalle).toList();
    }

    private Deuda deuda(long beneficiarioId, String tipo) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario() != null && d.getBeneficiario().getId() == beneficiarioId)
                .filter(d -> d.getTipo().name().equals(tipo) && !d.getEstado().equals("ANULADA"))
                .findFirst().orElseThrow();
    }

    private long inscribir(String nombre, String rut, String unidad, String telefono) {
        return Inscribir.completo(beneficiarioService, beneficiarioRepo, nombre, rut, null,
                unidad(unidad), new ApoderadoRequest("Apoderado Prueba", null, telefono),
                admin.getId());
    }

    private Long unidad(String nombre) {
        return unidadRepo.findByNombre(nombre).orElseThrow().getId();
    }

    private MockHttpSession como(String rol) throws Exception {
        Usuario u = usuarioRepo.findByEmail(rol.toLowerCase() + "@prueba.invalid")
                .orElseGet(() -> usuario(rol.toLowerCase(), rol));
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
