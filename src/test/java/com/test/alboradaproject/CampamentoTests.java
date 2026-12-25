package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.*;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class CampamentoTests {

    private static final String CLAVE = "clave-de-prueba";
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};
    // Dos beneficiarios y un apoderado: el bus lo pagan los beneficiarios y la estadía todos
    private static final String COSTOS = """
            [{"nombre": "Camión", "valor": 100000, "cantidad": 1, "pagan": "BENEFICIARIOS"},
             {"nombre": "Estadía", "valor": 10000, "dias": 2, "pagan": "TODOS"}]""";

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

    private MockHttpSession tesorero;
    private long ana;
    private long beto;
    private long carla;
    private long mama;
    private long papa;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar("2026-12-20");
        Usuario apoderada = usuario("mama", null, "ROLE_APODERADO");
        mama = apoderada.getId();
        papa = usuario("papa", null, "ROLE_APODERADO").getId();
        ana = beneficiario("Ana", "99000101-1", apoderada);
        beto = beneficiario("Beto", "99000102-K", null);
        carla = beneficiario("Carla", "99000103-8", null);
        usuario("tesorero", null, "ROLE_TESORERO");
        tesorero = entrar("tesorero");
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void laHoja1DaElMismoPrecioYNoImportaElQueVengaEnLaPeticion() throws Exception {
        List<Long> van = new ArrayList<>();
        for (int i = 0; i < 65; i++) {
            van.add(beneficiario("Scout " + i, "98" + (100000 + i) + "-0", null));
        }
        String cuerpo = """
                {"nombre": "Campamento de verano", "vence": "2027-01-15", "dirigentes": 19, "precio": 1, "monto": 1,
                 "costos": [{"nombre": "Buses", "valor": 1440000, "cantidad": 1, "pagan": "TODOS"},
                            {"nombre": "Camión", "valor": 600000, "cantidad": 1, "pagan": "BENEFICIARIOS"},
                            {"nombre": "Estadía", "valor": 8000, "cantidad": 3, "dias": 7, "pagan": "TODOS"}],
                 "beneficiarioIds": %s}""".formatted(van);
        String detalle = texto(enviar(tesorero, post("/api/campamentos"), cuerpo).andExpect(status().isCreated()));

        assertThat(numero(detalle, "$.precio")).isEqualTo(103800);
        assertThat(numero(detalle, "$.costos[2].cantidad")).isEqualTo(84);
        assertThat(numero(detalle, "$.costos[2].previsto")).isEqualTo(4704000);
        assertThat(numero(detalle, "$.personas.length()")).isEqualTo(65);
        assertThat(numero(detalle, "$.personas[0].falta")).isEqualTo(103800);
        String lista = leer(tesorero, "/api/campamentos");
        assertThat(numero(lista, "$[0].beneficiarios")).isEqualTo(65);
        assertThat(numero(lista, "$[0].dirigentes")).isEqualTo(19);
    }

    @Test
    void cadaGrupoPagaSusPartesYSinNadaQuePagarNoQuedaDeuda() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        String detalle = leer(tesorero, "/api/campamentos/" + id);
        // 3 personas x 2 días x 10.000 = 60.000, entre 3; el camión solo entre los 2
        assertThat(numero(detalle, "$.precio")).isEqualTo(70000);
        assertThat(numero(detalle, "$.precioApoderado")).isEqualTo(20000);

        long otro = crear("Solo camión", "[{\"nombre\": \"Camión\", \"valor\": 100001, \"cantidad\": 1,"
                + " \"pagan\": \"BENEFICIARIOS\"}]", ids(ana, beto, carla), ids(mama));
        String sinEstadia = leer(tesorero, "/api/campamentos/" + otro);
        assertThat(numero(sinEstadia, "$.precio")).isEqualTo(33400);
        assertThat(numero(sinEstadia, "$.precioApoderado")).isZero();
        assertThat(deudaRepo.findByUsuarioIdAndEstado(mama, "PAGADO")).hasSize(1);
    }

    @Test
    void sinPagosSeRecalculaYConPagosElPrecioNoCambia() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        editar(id, COSTOS, ids(ana, beto, carla), "[]").andExpect(status().isOk());
        // 100.000 / 3 + 20.000, a la centena
        assertThat(numero(leer(tesorero, "/api/campamentos/" + id), "$.precio")).isEqualTo(53400);

        abonar(id, deuda(id, "Ana"), "1000").andExpect(status().isCreated());
        editar(id, COSTOS.replace("100000", "200000"), ids(ana, beto, carla), "[]")
                .andExpect(status().isConflict());
        editar(id, COSTOS, ids(beto, carla), "[]").andExpect(status().isConflict());
        editar(id, COSTOS, ids(ana, beto), ids(mama, papa)).andExpect(status().isOk());

        String detalle = leer(tesorero, "/api/campamentos/" + id);
        assertThat(numero(detalle, "$.precio")).isEqualTo(53400);
        assertThat(numero(detalle, "$.costos[1].cantidad")).isEqualTo(4);
        assertThat(numero(detalle, "$.personas.length()")).isEqualTo(4);
        assertThat(numeros(detalle, "$.personas[?(@.usuarioId != null)].precio")).containsExactly(20000, 20000);
        assertThat(registro("EDITAR_CAMPAMENTO")).hasSize(2);
    }

    @Test
    void losAbonosBajanLoQueSeDebeEnTodasPartesYAnularlosLoDevuelve() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        long deuda = deuda(id, "Ana");
        long primero = id(abonar(id, deuda, "10000"));
        long segundo = id(abonar(id, deuda, "20000"));
        abonar(id, deuda, "40001").andExpect(status().isConflict());
        abonar(id, deuda, "0").andExpect(status().isBadRequest());
        abonar(id, deuda, "10.5").andExpect(status().isBadRequest());

        reloj.fijar("2027-01-20");
        String ficha = leer(tesorero, "/api/beneficiarios/" + ana + "/deudas");
        assertThat(numeros(ficha, "$[?(@.motivo == 'Verano')].abonado")).containsExactly(30000);
        assertThat(numeros(leer(tesorero, "/api/atrasados"),
                "$[?(@.beneficiarioId == " + ana + ")].deudas[?(@.motivo == 'Verano')].abonado"))
                .containsExactly(30000);
        String planilla = leer(tesorero, "/api/planilla?anio=2027");
        assertThat(numeros(planilla, "$.personas[?(@.beneficiarioId == " + beto + ")].atrasado"))
                .allSatisfy(n -> assertThat(n).isGreaterThanOrEqualTo(70000));
        String lista = leer(tesorero, "/api/campamentos/" + id);
        assertThat(numeros(lista, "$.personas[?(@.deudaId == " + deuda + ")].falta")).containsExactly(40000);
        String pagos = leer(tesorero, "/api/pagos");
        assertThat(numeros(pagos, "$[?(@.id == " + primero + ")].deudas[0].monto")).containsExactly(10000);
        assertThat(JsonPath.<List<String>>read(pagos, "$[?(@.id == " + primero + ")].deudas[0].motivo"))
                .containsExactly("Parte de Verano");
        reloj.fijar("2026-12-20");

        // Completa, y después se anula el del medio
        long tercero = id(abonar(id, deuda, "40000"));
        assertThat(deudaEstado(deuda)).isEqualTo("PAGADO");
        abonar(id, deuda, "1").andExpect(status().isConflict());
        anularPago(segundo).andExpect(status().isOk());
        assertThat(deudaEstado(deuda)).isEqualTo("PENDIENTE");
        assertThat(falta(id, deuda)).isEqualTo(20000);
        anularPago(tercero).andExpect(status().isOk());
        assertThat(falta(id, deuda)).isEqualTo(60000);
        anularPago(tercero).andExpect(status().isConflict());

        // El pago normal cobra lo que falta y deja su abono
        String pagado = texto(pagar("{\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}"
                .formatted(ana, deuda)).andExpect(status().isCreated()));
        assertThat(numero(pagado, "$.total")).isEqualTo(60000);
        assertThat(falta(id, deuda)).isZero();
        assertThat(numero(leer(tesorero, "/api/campamentos/" + id), "$.juntado")).isEqualTo(70000);
        assertThat(registro("REGISTRAR_ABONO")).hasSize(3).first().asString()
                .contains("cobro " + id, "pago " + primero, "beneficiario " + ana, "deudas [" + deuda + "]");
    }

    @Test
    void tambienSePagaConSaldoYLaApoderadaLoVeEnMisDeudas() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        enviar(tesorero, post("/api/saldos"),
                "{\"beneficiarioId\": %d, \"monto\": 5000, \"motivo\": \"Traía\"}".formatted(ana))
                .andExpect(status().isCreated());
        long deuda = deuda(id, "Ana");
        abonar(id, deuda, "1000").andExpect(status().isCreated());
        assertThat(numeros(leer(entrar("mama"), "/api/beneficiarios"), "$[?(@.id == " + ana + ")].deudaPendiente"))
                .containsExactly(69000);
        String pagado = texto(pagar(("{\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\","
                + " \"saldoDe\": %1$d, \"saldoUsado\": 5000}").formatted(ana, deuda))
                .andExpect(status().isCreated()));
        assertThat(numero(pagado, "$.total")).isEqualTo(69000);

        String mias = leer(entrar("mama"), "/api/mis-deudas");
        assertThat(numeros(mias, "$[?(@.motivo == 'Verano')].monto")).containsExactly(20000);
    }

    @Test
    void losGastosSalenDeSuCajaYElGrupoPoneLaDiferenciaHastaLoQueLeQueda() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        long otro = crear("Otro", COSTOS, ids(carla), "[]");
        long camion = numero(leer(tesorero, "/api/campamentos/" + id), "$.costos[0].id");
        // Con 30.000 de cuotas pagadas, al grupo le quedan 10.000
        cuotaPagada();
        abonar(id, deuda(id, "Ana"), "15000").andExpect(status().isCreated());

        gastar(otro, camion, 1000).andExpect(status().isNotFound());
        gastar(id, camion, 25001).andExpect(status().isConflict());
        long gasto = id(gastar(id, camion, 20000));

        String detalle = leer(tesorero, "/api/campamentos/" + id);
        assertThat(numero(detalle, "$.juntado")).isEqualTo(15000);
        assertThat(numero(detalle, "$.gastado")).isEqualTo(20000);
        assertThat(numero(detalle, "$.caja")).isEqualTo(-5000);
        assertThat(numero(detalle, "$.costos[0].gastado")).isEqualTo(20000);
        assertThat(numero(leer(tesorero, "/api/gastos"), "$.grupo.queda")).isEqualTo(5000);
        mvc.perform(get("/api/boletas/" + gasto).session(tesorero)).andExpect(status().isOk());

        // Ni se anula con gastos o pagos, ni se quita o renombra el costo
        anular(id).andExpect(status().isConflict());
        editar(id, COSTOS.replace("Camión", "Bus"), ids(ana, beto), ids(mama)).andExpect(status().isConflict());
        enviar(tesorero, post("/api/gastos/" + gasto + "/anular"), "{\"motivo\": \"Era de otro\"}")
                .andExpect(status().isNoContent());
        assertThat(numero(leer(tesorero, "/api/gastos"), "$.grupo.queda")).isEqualTo(10000);
        anular(id).andExpect(status().isConflict());
    }

    @Test
    void unCampamentoSeCorrigeYAnulaSoloEnSuPantalla() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        enviar(tesorero, put("/api/cobros/" + id),
                "{\"motivo\": \"x\", \"monto\": 1, \"vence\": \"2027-01-15\"}").andExpect(status().isConflict());
        enviar(tesorero, post("/api/cobros/" + id + "/anular"), "{\"motivo\": \"x\"}")
                .andExpect(status().isConflict());

        anular(id).andExpect(status().isNoContent());
        anular(id).andExpect(status().isConflict());
        editar(id, COSTOS, ids(ana), "[]").andExpect(status().isConflict());
        assertThat(registro("CREAR_CAMPAMENTO")).hasSize(1);
        assertThat(registro("ANULAR_CAMPAMENTO")).containsExactly("cobro " + id + ": No se hace");
        assertThat(JsonPath.<List<Boolean>>read(leer(tesorero, "/api/campamentos"), "$[*].anulado"))
                .containsExactly(true);
    }

    @Test
    void laListaDeCobrosMarcaLosCampamentos() throws Exception {
        // El apoderado no tiene nada que pagar y su deuda queda PAGADO, sin que el campamento cuente como anulado
        crear("Solo camión", "[{\"nombre\": \"Camión\", \"valor\": 1000, \"cantidad\": 1,"
                + " \"pagan\": \"BENEFICIARIOS\"}]", ids(ana), ids(mama));
        enviar(tesorero, post("/api/cobros"),
                "{\"motivo\": \"Polera\", \"monto\": 5000, \"vence\": \"2027-01-15\", \"todoElGrupo\": true}")
                .andExpect(status().isCreated());

        String cobros = leer(tesorero, "/api/cobros");

        assertThat(JsonPath.<List<Boolean>>read(cobros, "$[*].campamento")).containsExactly(false, true);
        assertThat(JsonPath.<List<Boolean>>read(cobros, "$[*].anulado")).containsExactly(false, false);
    }

    @Test
    void lasFechasVienenDelEventoDelCalendario() throws Exception {
        long verano = evento("Verano en Codegua", "\"2027-01-05\"", "\"2027-01-12\"");
        long sinFecha = evento("Por definir", "null", "null");
        long unDia = evento("Salida", "\"2027-01-20\"", "null");
        String posibles = leer(tesorero, "/api/campamentos/posibles");
        assertThat(JsonPath.<List<String>>read(posibles, "$.eventos[*].nombre"))
                .containsExactly("Verano en Codegua", "Salida");

        pedirConEvento(post("/api/campamentos"), "Verano", ids(ana, beto), sinFecha)
                .andExpect(status().isBadRequest());
        pedirConEvento(post("/api/campamentos"), "Verano", ids(ana, beto), 999999)
                .andExpect(status().isBadRequest());
        long id = id(pedirConEvento(post("/api/campamentos"), "Verano", ids(ana, beto), verano));
        long otro = crear("Otro", COSTOS, ids(carla), "[]");
        pedirConEvento(put("/api/campamentos/" + otro), "Otro", ids(carla), verano)
                .andExpect(status().isConflict());
        assertThat(JsonPath.<String>read(leer(tesorero, "/api/campamentos/" + otro), "$.desde")).isNull();

        // El desglose lleva las fechas y nada más del evento
        String desglose = leer(entrar("mama"), "/api/campamentos/" + id + "/desglose");
        assertThat(JsonPath.<String>read(desglose, "$.desde")).isEqualTo("2027-01-05");
        assertThat(JsonPath.<String>read(desglose, "$.hasta")).isEqualTo("2027-01-12");
        assertThat(desglose).doesNotContain("Codegua", "Encargada", "evento");

        enviar(tesorero, put("/api/eventos/" + verano),
                cuerpoEvento("Verano en Codegua", "\"2027-01-06\"", "null")).andExpect(status().isOk());
        String lista = leer(tesorero, "/api/campamentos");
        assertThat(JsonPath.<List<String>>read(lista, "$[?(@.id == " + id + ")].desde")).containsExactly("2027-01-06");
        assertThat(JsonPath.<List<String>>read(lista, "$[?(@.id == " + id + ")].hasta")).containsExactly("2027-01-06");

        enviar(tesorero, delete("/api/eventos/" + verano), "").andExpect(status().isConflict());
        // Sin fecha, el campamento que ya lo tenía se puede seguir corrigiendo
        enviar(tesorero, put("/api/eventos/" + verano), cuerpoEvento("Verano en Codegua", "null", "null"))
                .andExpect(status().isOk());
        pedirConEvento(put("/api/campamentos/" + id), "Verano", ids(ana, beto), verano).andExpect(status().isOk());

        // Con pagos también se cambia
        abonar(id, deuda(id, "Ana"), "1000").andExpect(status().isCreated());
        pedirConEvento(put("/api/campamentos/" + id), "Verano", ids(ana, beto), unDia).andExpect(status().isOk());
        assertThat(numero(leer(tesorero, "/api/campamentos/" + id), "$.eventoId")).isEqualTo(unDia);
        enviar(tesorero, delete("/api/eventos/" + verano), "").andExpect(status().isNoContent());

        // Anulado lo suelta y otro lo puede usar
        anular(otro).andExpect(status().isNoContent());
        long tercero = id(pedirConEvento(post("/api/campamentos"), "Tercero", ids(carla),
                evento("Invierno", "\"2027-07-01\"", "null")));
        long invierno = numero(leer(tesorero, "/api/campamentos/" + tercero), "$.eventoId");
        anular(tercero).andExpect(status().isNoContent());
        assertThat(JsonPath.<String>read(leer(tesorero, "/api/campamentos/" + tercero), "$.desde")).isNull();
        pedirConEvento(post("/api/campamentos"), "Cuarto", ids(carla), invierno).andExpect(status().isCreated());
    }

    private long evento(String nombre, String fecha, String fechaFin) throws Exception {
        MockHttpSession sesion = entrar(usuarioRepo.findByEmail("rg@prueba.invalid")
                .orElseGet(() -> usuario("rg", null, "ROLE_RESPONSABLE_GRUPO")).getNombre());
        return numero(texto(enviar(sesion, post("/api/eventos"), cuerpoEvento(nombre, fecha, fechaFin))
                .andExpect(status().is2xxSuccessful())), "$.id");
    }

    private String cuerpoEvento(String nombre, String fecha, String fechaFin) {
        return ("{\"nombre\": \"%s\", \"tipo\": \"GRUPO\", \"fecha\": %s, \"fechaFin\": %s,"
                + " \"encargado\": \"Encargada\"}").formatted(nombre, fecha, fechaFin);
    }

    private ResultActions pedirConEvento(MockHttpServletRequestBuilder pedido, String nombre, String beneficiarios,
                                         long eventoId) throws Exception {
        String cuerpo = cuerpo(nombre, COSTOS, beneficiarios, "[" + (nombre.equals("Verano") ? mama : "") + "]");
        return enviar(tesorero, pedido, cuerpo.substring(0, cuerpo.length() - 1) + ", \"eventoId\": " + eventoId + "}");
    }

    @Test
    void laApoderadaRecibeElCampamentoDeSuHijoParaVerElDesglose() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        enviar(tesorero, post("/api/cobros"),
                "{\"motivo\": \"Polera\", \"monto\": 5000, \"vence\": \"2027-01-15\", \"todoElGrupo\": true}")
                .andExpect(status().isCreated());
        MockHttpSession sesion = entrar("mama");

        for (String ruta : List.of("/api/beneficiarios/" + ana + "/deudas", "/api/mis-deudas")) {
            String deudas = leer(sesion, ruta);
            assertThat(numeros(deudas, "$[?(@.motivo == 'Verano')].campamentoId")).as(ruta)
                    .containsExactly((int) id);
            assertThat(JsonPath.<List<Object>>read(deudas, "$[?(@.motivo != 'Verano')].campamentoId"))
                    .as(ruta).allMatch(java.util.Objects::isNull);
        }
        mvc.perform(get("/api/beneficiarios/" + beto + "/deudas").session(sesion))
                .andExpect(status().isForbidden());
    }

    @Test
    void elRegistroMuestraElNombreDelEventoYNoTocaLoEscrito() throws Exception {
        long verano = evento("Codegua", "\"2027-01-05\"", "null");
        String escrito = "Salida evento " + verano;
        long id = id(pedirConEvento(post("/api/campamentos"), escrito, ids(ana), verano));
        assertThat(registro("CREAR_CAMPAMENTO").getFirst())
                .startsWith("cobro " + id + ", evento " + verano + ": " + escrito);
        usuario("jefatura", null, "ROLE_ADMIN");

        String cambios = leer(entrar("jefatura"), "/api/registro-cambios?tipo=DINERO");

        assertThat(cambios).contains("evento Codegua: " + escrito);
    }

    @Test
    void noSeAceptanMontosQueDesbordenNiPersonasQueNoVan() throws Exception {
        for (String costo : List.of(
                "\"valor\": 99999999, \"cantidad\": 100000, \"pagan\": \"TODOS\"",
                "\"valor\": 99999999, \"dias\": 365, \"pagan\": \"TODOS\"",
                "\"valor\": 99999999999999999999, \"cantidad\": 1, \"pagan\": \"TODOS\"",
                "\"valor\": 10, \"cantidad\": 0, \"pagan\": \"TODOS\"",
                "\"valor\": 10, \"dias\": 0, \"pagan\": \"TODOS\"")) {
            pedirCrear("Malo", "[{\"nombre\": \"a\", " + costo + "}]", ids(ana), "[]")
                    .andExpect(status().isBadRequest());
        }
        pedirCrear("Sin gente", COSTOS, "[]", ids(mama)).andExpect(status().isBadRequest());
        pedirCrear("Ajeno", COSTOS, ids(999999), "[]").andExpect(status().isBadRequest());
        pedirCrear("Ajeno", COSTOS, ids(ana), ids(usuarioRepo.findByEmail("tesorero@prueba.invalid")
                .orElseThrow().getId())).andExpect(status().isBadRequest());
        assertThat(numero(leer(tesorero, "/api/campamentos"), "$.length()")).isZero();
    }

    @Test
    void elDesgloseLoVeQuienCorrespondeYNadaMas() throws Exception {
        long id = crear(COSTOS, ids(ana, beto), ids(mama));
        abonar(id, deuda(id, "Ana"), "1000").andExpect(status().isCreated());
        abonar(id, deuda(id, "Beto"), "2000").andExpect(status().isCreated());
        usuario("jefatura", null, "ROLE_ADMIN");
        usuario("rg", null, "ROLE_RESPONSABLE_GRUPO");
        usuario("ag", null, "ROLE_ASISTENTE_GRUPO");
        usuario("ru", "Scouts", "ROLE_RESPONSABLE_UNIDAD");
        usuario("au", "Scouts", "ROLE_ASISTENTE_UNIDAD");
        usuario("comite", null, "ROLE_COMITE");
        String ruta = "/api/campamentos/" + id + "/desglose";

        String deMama = leer(entrar("mama"), ruta);
        assertThat(deMama).doesNotContain("Ana", "Beto", "mama");
        assertThat(numeros(deMama, "$.mios[*].abonos[*].monto")).containsExactly(1000);
        assertThat(numeros(deMama, "$.mios[*].falta")).containsExactlyInAnyOrder(69000, 20000);
        assertThat(numeros(deMama, "$.costos[*].entre")).containsExactly(2, 3);
        for (String quien : List.of("tesorero", "jefatura", "rg", "ag", "ru")) {
            assertThat(numeros(leer(entrar(quien), ruta), "$.mios[*].precio")).as(quien).isEmpty();
        }
        mvc.perform(get(ruta).session(entrar("papa"))).andExpect(status().isNotFound());
        mvc.perform(get(ruta).session(entrar("au"))).andExpect(status().isForbidden());
        mvc.perform(get(ruta).session(entrar("comite"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/campamentos/999999/desglose").session(tesorero)).andExpect(status().isNotFound());

        for (String quien : List.of("mama", "rg", "ag", "ru", "au", "comite")) {
            MockHttpSession sesion = entrar(quien);
            for (String sola : List.of("", "/posibles", "/" + id)) {
                mvc.perform(get("/api/campamentos" + sola).session(sesion)).andExpect(status().isForbidden());
            }
            abonar(sesion, id, 1, "1").andExpect(status().isForbidden());
            enviar(sesion, post("/api/campamentos/" + id + "/anular"), "{\"motivo\": \"x\"}")
                    .andExpect(status().isForbidden());
        }
        // Ids cruzados: la deuda de otro campamento y un cobro que no es campamento
        long otro = crear("Otro", COSTOS, ids(carla), "[]");
        abonar(otro, deuda(id, "Ana"), "1000").andExpect(status().isNotFound());
        long cobro = id(enviar(tesorero, post("/api/cobros"),
                "{\"motivo\": \"Polera\", \"monto\": 5000, \"vence\": \"2027-01-15\", \"todoElGrupo\": true}"));
        for (String sola : List.of("", "/desglose")) {
            mvc.perform(get("/api/campamentos/" + cobro + sola).session(tesorero)).andExpect(status().isNotFound());
        }
        abonar(cobro, 1, "1").andExpect(status().isNotFound());
        assertThat(numero(leer(tesorero, "/api/campamentos/posibles"), "$.apoderados.length()")).isEqualTo(2);
    }

    private long crear(String costos, String beneficiarios, String usuarios) throws Exception {
        return crear("Verano", costos, beneficiarios, usuarios);
    }

    private long crear(String nombre, String costos, String beneficiarios, String usuarios) throws Exception {
        return id(pedirCrear(nombre, costos, beneficiarios, usuarios));
    }

    private ResultActions pedirCrear(String nombre, String costos, String beneficiarios, String usuarios)
            throws Exception {
        return enviar(tesorero, post("/api/campamentos"), cuerpo(nombre, costos, beneficiarios, usuarios));
    }

    private ResultActions editar(long id, String costos, String beneficiarios, String usuarios) throws Exception {
        return enviar(tesorero, put("/api/campamentos/" + id), cuerpo("Verano", costos, beneficiarios, usuarios));
    }

    private String cuerpo(String nombre, String costos, String beneficiarios, String usuarios) {
        return ("{\"nombre\": \"%s\", \"vence\": \"2027-01-15\", \"dirigentes\": 0, \"costos\": %s,"
                + " \"beneficiarioIds\": %s, \"usuarioIds\": %s}")
                .formatted(nombre, costos, beneficiarios, usuarios);
    }

    private String ids(long... ids) {
        return LongStream.of(ids).mapToObj(Long::toString).collect(Collectors.joining(",", "[", "]"));
    }

    private ResultActions abonar(long id, long deuda, String monto) throws Exception {
        return abonar(tesorero, id, deuda, monto);
    }

    private ResultActions abonar(MockHttpSession sesion, long id, long deuda, String monto) throws Exception {
        return enviar(sesion, post("/api/campamentos/" + id + "/abonos"),
                "{\"deudaId\": %d, \"monto\": %s, \"medio\": \"EFECTIVO\"}".formatted(deuda, monto));
    }

    private ResultActions anular(long id) throws Exception {
        return enviar(tesorero, post("/api/campamentos/" + id + "/anular"), "{\"motivo\": \"No se hace\"}");
    }

    private ResultActions pagar(String cuerpo) throws Exception {
        return enviar(tesorero, post("/api/pagos"), cuerpo);
    }

    private ResultActions anularPago(long id) throws Exception {
        return enviar(tesorero, post("/api/pagos/" + id + "/anular"), "{\"motivo\": \"Error\"}");
    }

    private ResultActions gastar(long campamento, long costo, int monto) throws Exception {
        String datos = ("{\"que\": \"Flete\", \"monto\": %d, \"fecha\": \"2026-12-10\", \"saleDe\": \"COBRO\","
                + " \"cobroId\": %d, \"costoId\": %d}").formatted(monto, campamento, costo);
        entityManager.flush();
        entityManager.clear();
        return mvc.perform(multipart("/api/gastos")
                .file(new MockMultipartFile("datos", "", MediaType.APPLICATION_JSON_VALUE,
                        datos.getBytes(StandardCharsets.UTF_8)))
                .file(new MockMultipartFile("boleta", "foto.jpg", "image/jpeg", JPG))
                .session(tesorero).with(csrf()));
    }

    private void cuotaPagada() {
        var cuota = new com.test.alboradaproject.domain.entities.Deuda();
        cuota.setBeneficiario(beneficiarioRepo.findById(carla).orElseThrow());
        cuota.setTipo(com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL);
        cuota.setMonto(java.math.BigDecimal.valueOf(30000));
        cuota.setEstado("PAGADO");
        cuota.setMesRef("2026-04");
        cuota.setVence(LocalDate.of(2026, 4, 30));
        deudaRepo.save(cuota);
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

    private long deuda(long campamento, String nombre) throws Exception {
        return numeros(leer(tesorero, "/api/campamentos/" + campamento),
                // Entrar como apoderado completa el apellido de sus beneficiarios
                "$.personas[?(@.nombre == '" + nombre + "' || @.nombre == '" + nombre + " Completo')].deudaId")
                .getFirst();
    }

    private long falta(long campamento, long deuda) throws Exception {
        return numeros(leer(tesorero, "/api/campamentos/" + campamento),
                "$.personas[?(@.deudaId == " + deuda + ")].falta").getFirst();
    }

    private String deudaEstado(long id) {
        entityManager.flush();
        entityManager.clear();
        return deudaRepo.findById(id).orElseThrow().getEstado();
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
        Completar.alEntrar(usuarioRepo, beneficiarioRepo, nombre + "@prueba.invalid");
        return (MockHttpSession) enviar(new MockHttpSession(), post("/api/sesion"),
                "{\"usuario\": \"%s@prueba.invalid\", \"contrasena\": \"%s\"}".formatted(nombre, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }
}
