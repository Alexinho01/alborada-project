package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.CobroRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.PagoRequest;
import com.test.alboradaproject.domain.entities.Pago.Medio;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.CobroService;
import com.test.alboradaproject.services.PagoService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class DirigenteTests {

    private static final String CLAVE = "clave-de-prueba";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RelojDePrueba.Reloj reloj;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private CobroService cobroService;

    @Autowired
    private PagoService pagoService;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private AsistenciaRepository asistenciaRepo;

    @Autowired
    private ReunionRepository reunionRepo;

    @Autowired
    private PatrullaRepository patrullaRepo;

    @Autowired
    private EventoRepository eventoRepo;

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
    // Ana y Beto son de Scouts; Lía, de Lobatos
    private long ana;
    private long beto;
    private long lia;
    private MockHttpSession scouts;
    private MockHttpSession lobatos;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar("2026-05-10");
        admin = usuario("jefatura", "ROLE_ADMIN");
        ana = inscribir("Ana", "99000090-5", "Scouts", "900000031");
        beto = inscribir("Beto", "99000091-3", "Scouts", "900000031");
        lia = inscribir("Lía", "99000092-1", "Lobatos", "900000032");
        scouts = dirigente("ROLE_RESPONSABLE_UNIDAD", "Scouts");
        lobatos = dirigente("ROLE_RESPONSABLE_UNIDAD", "Lobatos");
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void laListaTraeLoDeCadaUnoYLosCobrosDeSuUnidad() throws Exception {
        Long campamento = cobrar("Campamento", "2026-07-01", "Scouts");
        Long grupo = cobrar("Cuota de grupo", "2027-03-31", null);
        cobrar("De lobatos", "2026-07-01", "Lobatos");
        cobrar("Otra temporada", "2027-04-01", null);
        Long anulado = cobrar("Anulado", "2026-08-01", "Scouts");
        cobroService.anular(anulado, "Error", admin.getId(), "ROLE_ADMIN");
        pagar(ana, deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario().getId() == ana && "Campamento".equals(d.getMotivo()))
                .findFirst().orElseThrow().getId());
        pagar(ana, deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario().getId() == ana && d.getTipo().name().equals("REGISTRO"))
                .findFirst().orElseThrow().getId());
        long inactivo = inscribir("Ido", "99000093-K", "Scouts", "900000031");
        beneficiarioRepo.findById(inactivo).orElseThrow().setActivo(false);
        reloj.fijar("2026-05-20");

        String lista = leer(scouts, "/api/lista?unidadId=" + unidad("Lobatos"));

        assertThat(JsonPath.<List<String>>read(lista, "$.beneficiarios[*].nombre")).containsExactly("Ana", "Beto");
        assertThat(JsonPath.<List<String>>read(lista, "$.cobros[*].motivo"))
                .containsExactly("Campamento", "Cuota de grupo");
        assertThat(JsonPath.<List<Double>>read(lista, "$.cobros[*].monto")).containsExactly(15000.0, 15000.0);
        Map<String, Object> fila = fila(lista, "Ana");
        assertThat(fila).containsEntry("unidad", "Scouts").containsEntry("rut", "99000090-5")
                .containsEntry("fechaNacimiento", "2015-03-02").containsEntry("edad", 11)
                .containsEntry("direccion", "Calle 1").containsEntry("patrulla", null)
                .containsEntry("etapa", null).containsEntry("etapaCorresponde", "Cernícalo")
                .containsEntry("credencialPagada", true).containsEntry("fichaMedica", false)
                .containsEntry("autorizaImagen", false).containsEntry("contacto", null)
                .containsEntry("atrasado", 7000.0);
        assertThat(JsonPath.<List<Boolean>>read(lista, "$.beneficiarios[0].pagos[*].pagado"))
                .containsExactly(true, false);
        assertThat(JsonPath.<List<Integer>>read(lista, "$.beneficiarios[0].pagos[*].cobroId"))
                .containsExactly(campamento.intValue(), grupo.intValue());
        assertThat(fila(lista, "Beto")).containsEntry("credencialPagada", false);

        // Sin montos para el asistente, pero sí quién pagó
        String asistente = leer(dirigente("ROLE_ASISTENTE_UNIDAD", "Scouts"), "/api/lista");
        assertThat(JsonPath.<List<Object>>read(asistente, "$.cobros[*].monto")).containsOnlyNulls();
        assertThat(JsonPath.<List<Object>>read(asistente, "$.beneficiarios[*].atrasado")).containsOnlyNulls();
        assertThat(JsonPath.<List<Boolean>>read(asistente, "$.beneficiarios[0].pagos[*].pagado"))
                .containsExactly(true, false);

        // Grupo y administrador ven todas, y a cada uno solo los cobros que alcanzan a su unidad
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO", "ROLE_ADMIN"}) {
            String todas = leer(como(rol), "/api/lista");
            assertThat(JsonPath.<List<String>>read(todas, "$.beneficiarios[*].nombre"))
                    .containsExactly("Lía", "Ana", "Beto");
            assertThat(JsonPath.<List<Object>>read(todas, "$.beneficiarios[0].pagos")).hasSize(2);
            assertThat(JsonPath.<List<String>>read(
                    leer(como(rol), "/api/lista?unidadId=" + unidad("Lobatos")), "$.beneficiarios[*].nombre"))
                    .containsExactly("Lía");
        }
        mvc.perform(get("/api/lista?unidadId=-1").session(como("ROLE_ADMIN"))).andExpect(status().isNotFound());
    }

    @Test
    void elContactoVaCompletoONoVa() throws Exception {
        for (String malo : new String[]{
                "\"nombre\": \"Rosa\"", "\"telefono\": \"912345678\"",
                "\"nombre\": \"Rosa\", \"telefono\": \"123\"",
                "\"nombre\": \"" + "x".repeat(101) + "\", \"telefono\": \"912345678\""}) {
            contacto(scouts, ana, "{" + malo + "}").andExpect(status().isBadRequest());
        }
        contacto(scouts, ana, "{\"nombre\": \" Rosa \", \"telefono\": \"9 1234 5678\"}").andExpect(status().isOk());
        assertThat(leer(scouts, "/api/lista"))
                .contains("\"contacto\":{\"nombre\":\"Rosa\",\"telefono\":\"+56912345678\"}");
        contacto(como("ROLE_ADMIN"), ana, "{\"nombre\": \"\", \"telefono\": \" \"}").andExpect(status().isOk());
        assertThat(fila(leer(scouts, "/api/lista"), "Ana")).containsEntry("contacto", null);

        assertThat(registro("EDITAR_CONTACTO")).containsExactly("beneficiario " + ana, "beneficiario " + ana);
    }

    @Test
    void laProgresionSoloUsaPatrullaYEtapaDeSuUnidad() throws Exception {
        long puma = patrulla(scouts, "Puma", unidad("Scouts"));
        long ajena = patrulla(dirigente("ROLE_RESPONSABLE_UNIDAD", "Guías"), "Lince", null);

        progresion(scouts, ana, ajena, "Halcón").andExpect(status().isBadRequest());
        progresion(scouts, ana, -1L, "Halcón").andExpect(status().isBadRequest());
        progresion(scouts, ana, puma, "Lobezno").andExpect(status().isBadRequest());
        enviar(scouts, put("/api/beneficiarios/" + ana + "/progresion"), "{}").andExpect(status().isBadRequest());
        progresion(scouts, ana, puma, "Halcón").andExpect(status().isOk());

        Map<String, Object> fila = fila(leer(scouts, "/api/lista"), "Ana");
        assertThat(fila).containsEntry("etapa", "Halcón").containsEntry("fichaMedica", true)
                .containsEntry("autorizaImagen", false);
        assertThat(fila.get("patrulla")).isEqualTo(Map.of("id", (int) puma, "nombre", "Puma", "color", "VERDE"));

        // Vacíos los borra
        progresion(como("ROLE_ADMIN"), ana, null, null).andExpect(status().isOk());
        assertThat(fila(leer(scouts, "/api/lista"), "Ana")).containsEntry("patrulla", null)
                .containsEntry("etapa", null);
        assertThat(registro("EDITAR_PROGRESION")).contains("beneficiario " + ana + ": patrulla " + puma
                + ", etapa Halcón, ficha médica sí, autoriza imagen no");
    }

    @Test
    void lasPatrullasSonDeScoutsYGuiasSinNombresRepetidos() throws Exception {
        long puma = patrulla(scouts, "Puma", null);
        patrulla(scouts, "Zorro", null);
        crearPatrulla(scouts, " puma ", null).andExpect(status().isConflict());
        crearPatrulla(scouts, "x".repeat(41), null).andExpect(status().isBadRequest());
        crearPatrulla(scouts, " ", null).andExpect(status().isBadRequest());
        crearPatrulla(scouts, "Otra", unidad("Lobatos")).andExpect(status().isForbidden());
        crearPatrulla(lobatos, "Otra", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Solo Scouts y Guías usan patrullas"));
        crearPatrulla(como("ROLE_ADMIN"), "Otra", null).andExpect(status().isBadRequest());
        crearPatrulla(como("ROLE_ADMIN"), "Puma", unidad("Guías")).andExpect(status().isCreated());
        enviar(scouts, put("/api/patrullas/" + puma), "{\"nombre\": \"Zorro\", \"color\": \"ROJO\"}")
                .andExpect(status().isConflict());
        enviar(scouts, put("/api/patrullas/" + puma), "{\"nombre\": \"PUMA\", \"color\": \"ROJO\"}")
                .andExpect(status().isOk());
        enviar(scouts, put("/api/patrullas/" + puma), "{\"nombre\": \"x\", \"color\": \"NEGRO\"}")
                .andExpect(status().isBadRequest());

        progresion(scouts, ana, puma, null).andExpect(status().isOk());
        mvc.perform(get("/api/patrullas").session(scouts))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombre").value("PUMA"))
                .andExpect(jsonPath("$[0].color").value("ROJO"))
                .andExpect(jsonPath("$[0].total").value(1));
        enviar(scouts, delete("/api/patrullas/" + puma), "").andExpect(status().isConflict());
        beneficiarioRepo.findById(ana).orElseThrow().setActivo(false);
        enviar(scouts, delete("/api/patrullas/" + puma), "").andExpect(status().isNoContent());
        entityManager.flush();
        assertThat(patrullaRepo.findById(puma)).isEmpty();
        assertThat(beneficiarioRepo.findById(ana).orElseThrow().getPatrulla()).isNull();
    }

    @Test
    void pasarListaExigeATodosYRepetirCorrige() throws Exception {
        LocalDate dia = LocalDate.of(2026, 5, 2);
        for (String malo : new String[]{
                marcas(ana + ":VINO"),
                marcas(ana + ":VINO", ana + ":FALTO"),
                marcas(ana + ":VINO", beto + ":VINO", lia + ":VINO"),
                marcas(ana + ":VINO", beto + ":TARDE"),
                "{\"huboActividad\": false, \"marcas\": [{\"beneficiarioId\": %d, \"marca\": \"VINO\"}]}".formatted(ana),
                "{}"}) {
            pasar(scouts, dia, malo).andExpect(status().isBadRequest());
        }
        pasar(scouts, LocalDate.of(2026, 5, 11), marcas(ana + ":VINO", beto + ":VINO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No se pasa lista de una fecha futura"));
        assertThat(reunionRepo.count()).isZero();

        pasar(scouts, dia, marcas(ana + ":VINO", beto + ":FALTO")).andExpect(status().isOk());
        pasar(dirigente("ROLE_ASISTENTE_UNIDAD", "Scouts"), dia, marcas(ana + ":VINO", beto + ":JUSTIFICO"))
                .andExpect(status().isOk());
        pasar(scouts, dia.plusDays(7), marcas(ana + ":FALTO", beto + ":VINO")).andExpect(status().isOk());
        pasar(scouts, dia.minusDays(7), "{\"huboActividad\": false}").andExpect(status().isOk());
        entityManager.flush();
        assertThat(reunionRepo.count()).isEqualTo(3);
        assertThat(asistenciaRepo.count()).isEqualTo(4);

        // Quien entra después no baja por lo anterior
        long cata = inscribir("Cata", "99000093-K", "Scouts", "900000031");
        pasar(scouts, dia.plusDays(8), marcas(ana + ":FALTO", beto + ":VINO", cata + ":VINO"))
                .andExpect(status().isOk());

        String ver = leer(scouts, "/api/asistencia");
        assertThat(JsonPath.<List<String>>read(ver, "$.reuniones[*].fecha"))
                .containsExactly("2026-04-25", "2026-05-02", "2026-05-09", "2026-05-10");
        assertThat(JsonPath.<List<Boolean>>read(ver, "$.reuniones[*].huboActividad"))
                .containsExactly(false, true, true, true);
        assertThat(JsonPath.<List<String>>read(ver, "$.beneficiarios[*].nombre")).containsExactly("Ana", "Beto", "Cata");
        assertThat(JsonPath.<List<Integer>>read(ver, "$.beneficiarios[*].total")).containsExactly(1, 2, 1);
        assertThat(JsonPath.<List<Integer>>read(ver, "$.beneficiarios[*].porcentaje")).containsExactly(33, 67, 100);
        assertThat(JsonPath.<List<String>>read(ver, "$.beneficiarios[1].marcas[*].marca"))
                .containsExactly("JUSTIFICO", "VINO", "VINO");
        assertThat(leer(scouts, "/api/asistencia?desde=2026-05-09&hasta=2026-05-09")).doesNotContain("2026-05-02");

        // Cambiar a "sin actividad" quita las marcas
        pasar(scouts, dia, "{\"huboActividad\": false, \"marcas\": []}").andExpect(status().isOk());
        entityManager.flush();
        assertThat(asistenciaRepo.count()).isEqualTo(5);

        mvc.perform(get("/api/asistencia?desde=2025-01-01&hasta=2026-05-01").session(scouts))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/asistencia").session(como("ROLE_RESPONSABLE_GRUPO"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/asistencia?unidadId=" + unidad("Scouts")).session(como("ROLE_ASISTENTE_GRUPO")))
                .andExpect(status().isOk());
        // Grupo y administrador miran, no pasan lista
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ADMIN"}) {
            pasar(como(rol), dia, "{\"huboActividad\": false}").andExpect(status().isForbidden());
        }
        assertThat(registro("PASAR_LISTA")).contains("unidad " + unidad("Scouts") + ", 2026-04-25, sin actividad",
                "unidad " + unidad("Scouts") + ", 2026-05-02, 2 marcas");
    }

    @Test
    void corregirUnaListaAntiguaNoExigeAQuienEntroDespues() throws Exception {
        LocalDate dia = LocalDate.of(2026, 5, 2);
        pasar(scouts, dia, marcas(ana + ":VINO", beto + ":FALTO")).andExpect(status().isOk());
        pasar(scouts, dia.plusDays(7), "{\"huboActividad\": false}").andExpect(status().isOk());
        long cata = inscribir("Cata", "99000093-K", "Scouts", "900000031");

        pasar(scouts, dia, marcas(ana + ":VINO", cata + ":VINO")).andExpect(status().isBadRequest());
        pasar(scouts, dia, marcas(ana + ":VINO", beto + ":VINO", lia + ":VINO")).andExpect(status().isBadRequest());
        pasar(scouts, dia, marcas(ana + ":VINO", beto + ":VINO")).andExpect(status().isOk());
        assertThat(JsonPath.<List<Integer>>read(leer(scouts, "/api/asistencia"), "$.beneficiarios[*].porcentaje"))
                .containsExactly(100, 100, null);

        // Se puede agregar a mano, y un día que no tenía marcas exige a todos
        pasar(scouts, dia, marcas(ana + ":VINO", beto + ":VINO", cata + ":VINO")).andExpect(status().isOk());
        pasar(scouts, dia.plusDays(7), marcas(ana + ":VINO", beto + ":VINO")).andExpect(status().isBadRequest());
    }

    @Test
    void cadaQuienCreaSusEventos() throws Exception {
        evento(scouts, "Campamento", "UNIDAD", "2026-06-01", "2026-06-03", null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.unidad").value("Scouts"))
                .andExpect(jsonPath("$.puedeCorregir").value(true));
        evento(scouts, "Distrital", "DISTRITO", null, null, unidad("Scouts")).andExpect(status().isCreated());
        evento(scouts, "Ajeno", "UNIDAD", null, null, unidad("Lobatos")).andExpect(status().isForbidden());
        evento(scouts, "Grupo", "GRUPO", null, null, null).andExpect(status().isForbidden());
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO", "ROLE_TESORERO",
                "ROLE_COMITE"}) {
            evento(como(rol), "De " + rol, "GRUPO", null, null, null).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.unidadId").isEmpty());
            evento(como(rol), "x", "UNIDAD", null, null, unidad("Scouts")).andExpect(status().isForbidden());
            evento(como(rol), "x", "GRUPO", null, null, unidad("Scouts")).andExpect(status().isForbidden());
            evento(como(rol), "x", "DISTRITO", null, null, null).andExpect(status().isBadRequest());
        }
        MockHttpSession jefe = como("ROLE_ADMIN");
        evento(jefe, "Del administrador", "UNIDAD", null, null, unidad("Guías")).andExpect(status().isCreated());
        evento(jefe, "x", "GRUPO", null, null, unidad("Guías")).andExpect(status().isBadRequest());
        evento(jefe, "x", "UNIDAD", null, null, -1L).andExpect(status().isNotFound());
        evento(como("ROLE_APODERADO"), "x", "GRUPO", null, null, null).andExpect(status().isForbidden());

        for (String malo : new String[]{
                "\"nombre\": \" \"", "\"nombre\": \"" + "x".repeat(201) + "\"",
                "\"nombre\": \"x\", \"encargado\": \"" + "x".repeat(101) + "\"",
                "\"nombre\": \"x\", \"fechaFin\": \"2026-06-01\"",
                "\"nombre\": \"x\", \"fecha\": \"2026-06-02\", \"fechaFin\": \"2026-06-01\"",
                "\"nombre\": \"x\", \"valor\": 0", "\"nombre\": \"x\", \"valor\": -5"}) {
            enviar(scouts, post("/api/eventos"), "{%s, \"tipo\": \"UNIDAD\"}".formatted(malo))
                    .andExpect(status().isBadRequest());
        }
        enviar(scouts, post("/api/eventos"), "{\"nombre\": \"x\"}").andExpect(status().isBadRequest());
    }

    @Test
    void cadaEventoLoCambiaQuienPuedeYQuitarloDejaElNombre() throws Exception {
        long propio = id(evento(scouts, "Campamento", "UNIDAD", "2026-06-01", null, null));
        long grupal = id(evento(como("ROLE_COMITE"), "Bingo", "GRUPO", "2026-07-01", null, null));
        String cambio = "{\"nombre\": \"Cambiado\", \"tipo\": \"%s\"}";

        for (MockHttpSession otro : new MockHttpSession[]{lobatos, como("ROLE_RESPONSABLE_GRUPO"),
                como("ROLE_TESORERO"), como("ROLE_COMITE"), como("ROLE_APODERADO")}) {
            enviar(otro, put("/api/eventos/" + propio), cambio.formatted("GRUPO")).andExpect(status().isForbidden());
            enviar(otro, delete("/api/eventos/" + propio), "").andExpect(status().isForbidden());
        }
        enviar(scouts, put("/api/eventos/" + grupal), cambio.formatted("UNIDAD")).andExpect(status().isForbidden());
        enviar(scouts, delete("/api/eventos/" + grupal), "").andExpect(status().isForbidden());
        // La unidad no puede convertirlo en uno del grupo
        enviar(scouts, put("/api/eventos/" + propio), cambio.formatted("GRUPO")).andExpect(status().isForbidden());

        enviar(scouts, put("/api/eventos/" + propio), cambio.formatted("DISTRITO")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Cambiado"))
                .andExpect(jsonPath("$.fecha").isEmpty());
        enviar(como("ROLE_TESORERO"), delete("/api/eventos/" + grupal), "").andExpect(status().isNoContent());
        enviar(como("ROLE_ADMIN"), delete("/api/eventos/" + propio), "").andExpect(status().isNoContent());
        enviar(como("ROLE_ADMIN"), delete("/api/eventos/" + propio), "").andExpect(status().isNotFound());
        entityManager.flush();
        assertThat(eventoRepo.count()).isZero();
        assertThat(registro("QUITAR_EVENTO")).anyMatch(d -> d.contains("Bingo"));
    }

    @Test
    void elCalendarioMuestraCoincidenciasYAlApoderadoSoloLoSuyo() throws Exception {
        evento(scouts, "Pasado", "UNIDAD", "2026-05-01", null, null);
        evento(scouts, "En curso", "UNIDAD", "2026-05-09", "2026-05-12", null);
        evento(lobatos, "Lobos", "UNIDAD", "2026-05-12", null, null);
        enviar(como("ROLE_COMITE"), post("/api/eventos"),
                "{\"nombre\": \"Bingo\", \"tipo\": \"GRUPO\", \"fecha\": \"2026-06-01\", \"valor\": 2000}");
        evento(como("ROLE_TESORERO"), "Sin fecha", "GRUPO", null, null, null);
        evento(dirigente("ROLE_RESPONSABLE_UNIDAD", "Guías"), "Guías", "UNIDAD", "2026-06-20", null, null);

        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO", "ROLE_TESORERO",
                "ROLE_COMITE", "ROLE_ADMIN"}) {
            assertThat(nombres(como(rol), "")).containsExactly("En curso", "Lobos", "Bingo", "Guías", "Sin fecha");
        }
        String proximos = leer(scouts, "/api/eventos");
        assertThat(JsonPath.<List<Boolean>>read(proximos, "$[*].puedeCorregir"))
                .containsExactly(true, false, false, false, false);
        assertThat(JsonPath.<List<String>>read(proximos, "$[0].coincide[*].nombre")).containsExactly("Lobos");
        assertThat(JsonPath.<List<String>>read(proximos, "$[1].coincide[*].unidad")).containsExactly("Scouts");
        assertThat(JsonPath.<List<Object>>read(proximos, "$[2].coincide")).isEmpty();
        assertThat(nombres(scouts, "?desde=2026-05-01&hasta=2026-05-09")).containsExactly("Pasado", "En curso");
        // Coincide aunque el otro quede fuera del período pedido
        assertThat(JsonPath.<List<String>>read(leer(scouts, "/api/eventos?desde=2026-05-09&hasta=2026-05-09"),
                "$[0].coincide[*].nombre")).containsExactly("Lobos");

        MockHttpSession apoderado = entrar("900000031");
        String suyos = leer(apoderado, "/api/eventos");
        assertThat(JsonPath.<List<String>>read(suyos, "$[*].nombre")).containsExactly("En curso", "Bingo");
        assertThat(JsonPath.<Integer>read(suyos, "$[1].valor")).isEqualTo(2000);
        assertThat(JsonPath.<List<Object>>read(suyos, "$[*].coincide[*]")).isEmpty();
        assertThat(JsonPath.<List<Boolean>>read(suyos, "$[*].puedeCorregir")).containsExactly(false, false);
        assertThat(nombres(apoderado, "?desde=2026-05-01&hasta=2026-06-30"))
                .containsExactly("Pasado", "En curso", "Bingo");
        // Sin beneficiarios activos solo queda lo del grupo
        beneficiarioRepo.findById(ana).orElseThrow().setActivo(false);
        beneficiarioRepo.findById(beto).orElseThrow().setActivo(false);
        assertThat(nombres(apoderado, "")).containsExactly("Bingo");

        for (String malo : new String[]{"?desde=2026-01-01", "?desde=2026-02-01&hasta=2026-01-01",
                "?desde=2026-01-01&hasta=2027-01-02", "?desde=x&hasta=2026-01-01"}) {
            mvc.perform(get("/api/eventos" + malo).session(scouts)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void elComiteSoloEntraALosEventosSuSesionYSuCredencial() throws Exception {
        MockHttpSession comite = como("ROLE_COMITE");
        for (String ruta : new String[]{"/api/beneficiarios", "/api/beneficiarios/" + ana,
                "/api/beneficiarios/" + ana + "/deudas", "/api/beneficiarios/" + ana + "/saldo", "/api/unidades",
                "/api/noticias", "/api/atrasados", "/api/lista", "/api/patrullas", "/api/asistencia", "/api/planilla",
                "/api/pagos", "/api/cobros", "/api/valores", "/api/credenciales", "/api/beneficios", "/api/saldos",
                "/api/usuarios", "/api/registro-cambios"}) {
            mvc.perform(get(ruta).session(comite)).andExpect(status().isForbidden());
        }
        for (MockHttpServletRequestBuilder pedido : List.of(post("/api/beneficiarios/inscribir"),
                post("/api/beneficiarios/" + ana + "/apoderados"), delete("/api/beneficiarios/" + ana + "/apoderados/1"),
                post("/api/noticias"), put("/api/noticias/1"), delete("/api/noticias/1"),
                put("/api/beneficiarios/" + ana + "/progresion"), put("/api/beneficiarios/" + ana + "/contacto"),
                post("/api/patrullas"), put("/api/asistencia/2026-05-02"), put("/api/usuarios/1/comite"))) {
            enviar(comite, pedido, "{}").andExpect(status().isForbidden());
        }
        for (String ruta : new String[]{"/api/eventos", "/api/sesion", "/api/mis-deudas"}) {
            mvc.perform(get(ruta).session(comite)).andExpect(status().isOk());
        }
        enviar(comite, delete("/api/sesion"), "").andExpect(status().isNoContent());
    }

    @Test
    void elAdministradorDaYQuitaElComiteYElPermisoSeCortaAlTiro() throws Exception {
        Usuario rosa = usuario("rosa", "ROLE_APODERADO");
        MockHttpSession jefe = como("ROLE_ADMIN");
        String ruta = "/api/usuarios/" + rosa.getId() + "/comite";
        for (String rol : new String[]{"ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_RESPONSABLE_UNIDAD"}) {
            enviar(como(rol), put(ruta), "").andExpect(status().isForbidden());
            enviar(como(rol), delete(ruta), "").andExpect(status().isForbidden());
        }
        enviar(jefe, put(ruta), "").andExpect(status().isNoContent());
        enviar(jefe, put(ruta), "").andExpect(status().isNoContent());
        assertThat(rosa.getRoles()).hasSize(2);
        assertThat(registro("AGREGAR_ROL")).containsExactly("usuario " + rosa.getId() + ", rol ROLE_COMITE");

        MockHttpSession sesion = entrar(rosa.getEmail());
        // No le cambia con qué rol entraba
        mvc.perform(get("/api/sesion").session(sesion)).andExpect(jsonPath("$.rol").value("ROLE_APODERADO"));
        enviar(sesion, put("/api/sesion/rol"), "{\"rol\": \"ROLE_COMITE\"}").andExpect(status().isOk());
        evento(sesion, "Bingo", "GRUPO", null, null, null).andExpect(status().isCreated());

        enviar(jefe, delete(ruta), "").andExpect(status().isNoContent());
        enviar(jefe, delete(ruta), "").andExpect(status().isNoContent());
        evento(sesion, "Otro", "GRUPO", null, null, null).andExpect(status().isUnauthorized());
        assertThat(registro("QUITAR_ROL")).hasSize(1);

        Usuario solo = usuario("solo", "ROLE_COMITE");
        enviar(jefe, delete("/api/usuarios/" + solo.getId() + "/comite"), "").andExpect(status().isConflict());
        enviar(jefe, put("/api/usuarios/-1/comite"), "").andExpect(status().isNotFound());
    }

    @Test
    void unaSesionQueSigueConElRolQuitadoNoSirve() throws Exception {
        Usuario rosa = usuario("rosa", "ROLE_COMITE", "ROLE_APODERADO");
        rosa.setUltimoRol("ROLE_COMITE");
        MockHttpSession sesion = entrar(rosa.getEmail());

        // Como si la sesión se hubiera abierto mientras se quitaba el rol
        rosa.getRoles().removeIf(r -> r.getNombre().equals("ROLE_COMITE"));

        mvc.perform(get("/api/eventos").session(sesion)).andExpect(status().isForbidden());
        evento(sesion, "Bingo", "GRUPO", null, null, null).andExpect(status().isForbidden());
    }

    @Test
    void cambiarElIdNoDejaVerNiTocarLoDeOtraUnidad() throws Exception {
        contacto(scouts, ana, "{\"nombre\": \"Rosa\", \"telefono\": \"912345678\"}").andExpect(status().isOk());
        long puma = patrulla(scouts, "Puma", null);
        pasar(scouts, LocalDate.of(2026, 5, 2), marcas(ana + ":VINO", beto + ":VINO")).andExpect(status().isOk());
        String idAjeno = "?unidadId=" + unidad("Scouts");

        MockHttpSession sinUnidad = como("ROLE_RESPONSABLE_UNIDAD");
        MockHttpSession guias = dirigente("ROLE_RESPONSABLE_UNIDAD", "Guías");
        for (MockHttpSession otro : new MockHttpSession[]{lobatos, guias}) {
            for (String ruta : new String[]{"/api/lista", "/api/patrullas", "/api/asistencia"}) {
                assertThat(leer(otro, ruta + idAjeno)).doesNotContain("Ana", "Beto", "Rosa", "Puma");
            }
        }
        for (MockHttpSession otro : new MockHttpSession[]{lobatos, guias, sinUnidad, como("ROLE_TESORERO"),
                como("ROLE_APODERADO"), entrar("900000031"), como("ROLE_RESPONSABLE_GRUPO")}) {
            for (long id : new long[]{ana, -1}) {
                progresion(otro, id, null, null).andExpect(status().isForbidden());
                contacto(otro, id, "{}").andExpect(status().isForbidden());
            }
            for (long id : new long[]{puma, -1}) {
                enviar(otro, put("/api/patrullas/" + id), "{\"nombre\": \"x\", \"color\": \"ROJO\"}")
                        .andExpect(status().isForbidden());
                enviar(otro, delete("/api/patrullas/" + id), "").andExpect(status().isForbidden());
            }
        }
        for (MockHttpSession otro : new MockHttpSession[]{sinUnidad, como("ROLE_TESORERO"), como("ROLE_COMITE"),
                como("ROLE_APODERADO"), entrar("900000031")}) {
            for (String ruta : new String[]{"/api/lista", "/api/patrullas", "/api/asistencia"}) {
                mvc.perform(get(ruta + idAjeno).session(otro)).andExpect(status().isForbidden());
            }
        }
        progresion(como("ROLE_ADMIN"), -1, null, null).andExpect(status().isNotFound());

        for (String ruta : new String[]{"/api/lista", "/api/patrullas", "/api/asistencia", "/api/eventos"}) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
        MockHttpSession nadie = new MockHttpSession();
        for (MockHttpServletRequestBuilder pedido : cambios()) {
            enviar(nadie, pedido, "{}").andExpect(status().isUnauthorized());
        }
        // Sin el token CSRF no se cambia nada
        for (MockHttpServletRequestBuilder pedido : cambios()) {
            mvc.perform(pedido.session(como("ROLE_ADMIN")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void elRegistroNoGuardaNombresTelefonosNiRut() throws Exception {
        contacto(scouts, ana, "{\"nombre\": \"Rosa\", \"telefono\": \"912345678\"}");
        progresion(scouts, ana, null, "Halcón");
        pasar(scouts, LocalDate.of(2026, 5, 2), marcas(ana + ":VINO", beto + ":VINO"));

        assertThat(registroRepo.findAll()).extracting(RegistroCambio::getDetalle)
                .filteredOn(d -> d != null)
                .noneMatch(d -> d.contains("Rosa") || d.contains("912345678") || d.contains("99000090"));
    }

    private List<MockHttpServletRequestBuilder> cambios() {
        return List.of(put("/api/beneficiarios/" + ana + "/progresion"), put("/api/beneficiarios/" + ana + "/contacto"),
                post("/api/patrullas"), put("/api/patrullas/1"), delete("/api/patrullas/1"),
                put("/api/asistencia/2026-05-02"), post("/api/eventos"), put("/api/eventos/1"),
                delete("/api/eventos/1"), put("/api/usuarios/1/comite"), delete("/api/usuarios/1/comite"));
    }

    private ResultActions contacto(MockHttpSession sesion, long id, String cuerpo) throws Exception {
        return enviar(sesion, put("/api/beneficiarios/" + id + "/contacto"), cuerpo);
    }

    private ResultActions progresion(MockHttpSession sesion, long id, Long patrullaId, String etapa) throws Exception {
        return enviar(sesion, put("/api/beneficiarios/" + id + "/progresion"),
                "{\"patrullaId\": %d, \"etapa\": %s, \"fichaMedica\": true, \"autorizaImagen\": false}"
                        .formatted(patrullaId, etapa == null ? null : "\"" + etapa + "\""));
    }

    private ResultActions crearPatrulla(MockHttpSession sesion, String nombre, Long unidadId) throws Exception {
        return enviar(sesion, post("/api/patrullas"),
                "{\"nombre\": \"%s\", \"color\": \"VERDE\", \"unidadId\": %d}".formatted(nombre, unidadId));
    }

    private long patrulla(MockHttpSession sesion, String nombre, Long unidadId) throws Exception {
        return id(crearPatrulla(sesion, nombre, unidadId));
    }

    private String marcas(String... filas) {
        return "{\"huboActividad\": true, \"marcas\": [" + String.join(", ", java.util.Arrays.stream(filas)
                .map(f -> "{\"beneficiarioId\": %s, \"marca\": \"%s\"}".formatted((Object[]) f.split(":")))
                .toList()) + "]}";
    }

    private ResultActions pasar(MockHttpSession sesion, LocalDate fecha, String cuerpo) throws Exception {
        return enviar(sesion, put("/api/asistencia/" + fecha), cuerpo);
    }

    private ResultActions evento(MockHttpSession sesion, String nombre, String tipo, String fecha, String fin,
                                 Long unidadId) throws Exception {
        return enviar(sesion, post("/api/eventos"),
                "{\"nombre\": \"%s\", \"tipo\": \"%s\", \"fecha\": %s, \"fechaFin\": %s, \"unidadId\": %d}"
                        .formatted(nombre, tipo, fecha == null ? null : "\"" + fecha + "\"",
                                fin == null ? null : "\"" + fin + "\"", unidadId));
    }

    private List<String> nombres(MockHttpSession sesion, String parametros) throws Exception {
        return JsonPath.read(leer(sesion, "/api/eventos" + parametros), "$[*].nombre");
    }

    private long id(ResultActions respuesta) throws Exception {
        String cuerpo = respuesta.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private ResultActions enviar(MockHttpSession sesion, MockHttpServletRequestBuilder pedido, String cuerpo)
            throws Exception {
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private String leer(MockHttpSession sesion, String ruta) throws Exception {
        entityManager.flush();
        return mvc.perform(get(ruta).session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Map<String, Object> fila(String lista, String nombre) {
        return JsonPath.<List<Map<String, Object>>>read(lista, "$.beneficiarios[?(@.nombre == '" + nombre + "')]")
                .getFirst();
    }

    private List<String> registro(String accion) {
        return registroRepo.findAll().stream().filter(r -> r.getAccion().equals(accion))
                .map(RegistroCambio::getDetalle).toList();
    }

    private Long cobrar(String motivo, String vence, String unidad) {
        return cobroService.cobrar(new CobroRequest(motivo, BigDecimal.valueOf(15000), LocalDate.parse(vence),
                        unidad == null ? null : unidad(unidad), unidad == null),
                admin.getId(), "ROLE_ADMIN").id();
    }

    private void pagar(long beneficiarioId, Long deudaId) {
        pagoService.registrar(new PagoRequest(beneficiarioId, null, List.of(deudaId), null, Medio.EFECTIVO),
                admin.getId(), "ROLE_ADMIN");
    }

    private long inscribir(String nombre, String rut, String unidad, String telefono) {
        return Inscribir.completo(beneficiarioService, beneficiarioRepo, nombre, rut, "Calle 1",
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

    private MockHttpSession dirigente(String rol, String unidad) throws Exception {
        String nombre = rol.toLowerCase() + "." + unidadRepo.findByNombre(unidad).orElseThrow().getId();
        Usuario u = usuarioRepo.findByEmail(nombre + "@prueba.invalid").orElseGet(() -> usuario(nombre, rol));
        u.setUnidad(unidadRepo.findByNombre(unidad).orElseThrow());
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
