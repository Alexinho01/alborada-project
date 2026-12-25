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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class RendicionTests {

    private static final String CLAVE = "clave-de-prueba";
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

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
    private GastoRepository gastoRepo;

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
    // Responsable y asistente de Scouts, y responsable de Lobatos
    private MockHttpSession scouts;
    private MockHttpSession asistente;
    private MockHttpSession lobatos;
    private Usuario responsable;
    private Long unidadScouts;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar("2026-12-20");
        unidadScouts = unidad("Scouts");
        long nino = beneficiarioService.inscribirNuevo(new InscripcionRequest("Ana", "99000090-5",
                        LocalDate.of(2015, 3, 2), null, unidadScouts,
                        new ApoderadoRequest("Prueba", null, "900000031")),
                usuario("jefatura", null, "ROLE_ADMIN").getId(), "ROLE_ADMIN").id();
        // Cuotas pagadas por 30.000: 10.000 para la unidad, para el grupo y para formación
        Deuda pagada = new Deuda();
        pagada.setBeneficiario(beneficiarioRepo.findById(nino).orElseThrow());
        pagada.setTipo(Deuda.TipoDeuda.CUOTA_MENSUAL);
        pagada.setMonto(BigDecimal.valueOf(30000));
        pagada.setEstado("PAGADO");
        pagada.setMesRef("2026-04");
        pagada.setVence(LocalDate.of(2026, 4, 30));
        deudaRepo.save(pagada);

        responsable = usuario("responsable", "Scouts", "ROLE_RESPONSABLE_UNIDAD");
        usuario("asistente", "Scouts", "ROLE_ASISTENTE_UNIDAD");
        usuario("lobo", "Lobatos", "ROLE_RESPONSABLE_UNIDAD");
        usuario("tesorero", null, "ROLE_TESORERO");
        tesorero = entrar("tesorero");
        scouts = entrar("responsable");
        asistente = entrar("asistente");
        lobatos = entrar("lobo");
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void unaCompraSeSubeConSuBoletaYElAsistenteNoVeLosSaldos() throws Exception {
        long id = id(comprar(asistente, "Cuerdas", 4000, "2026-12-05", JPG));
        comprar(scouts, "Carpas", 2000, "2026-12-06", JPG).andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("POR_REVISAR"))
                .andExpect(jsonPath("$.subidaPor").value("responsable"));

        String vista = leer(scouts, "/api/rendiciones/unidad?mes=2026-12");
        assertThat(JsonPath.<List<String>>read(vista, "$.compras[*].que")).containsExactly("Cuerdas", "Carpas");
        assertThat(JsonPath.<Integer>read(vista, "$.total")).isEqualTo(6000);
        assertThat(JsonPath.<Integer>read(vista, "$.recaudado")).isEqualTo(10000);
        assertThat(JsonPath.<Integer>read(vista, "$.gastado")).isZero();
        assertThat(JsonPath.<Integer>read(vista, "$.queda")).isEqualTo(10000);
        assertThat(JsonPath.<String>read(vista, "$.plazo")).isEqualTo("2027-01-07");
        assertThat(JsonPath.<List<String>>read(vista, "$.dirigentes[*].nombre"))
                .containsExactly("asistente", "responsable");
        assertThat(vista).doesNotContain("archivo");

        String suya = leer(asistente, "/api/rendiciones/unidad");
        assertThat(suya).contains("\"recaudado\":null", "\"gastado\":null", "\"queda\":null", "\"dirigentes\":[]");
        assertThat(registro("ENVIAR_COMPRA")).contains(
                "gasto " + id + ", unidad " + unidadScouts + ", 4000: Cuerdas");
    }

    @Test
    void laCompraSeValida() throws Exception {
        for (String malo : new String[]{
                datos(" ", "x", "100", "2026-12-05"), datos("x".repeat(201), "x", "100", "2026-12-05"),
                datos("x", "", "100", "2026-12-05"), datos("x", "x".repeat(301), "100", "2026-12-05"),
                datos("x", "x", "0", "2026-12-05"), datos("x", "x", "-5", "2026-12-05"),
                datos("x", "x", "10.5", "2026-12-05"), datos("x", "x", "null", "2026-12-05"),
                datos("x", "x", "100", "2026-12-21")}) {
            subir(scouts, "/api/rendiciones/compras", malo, JPG).andExpect(status().isBadRequest());
        }
        subir(scouts, "/api/rendiciones/compras", datos("x", "x", "100", "2026-12-05"), null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Agrega la foto de la boleta"));
    }

    @Test
    void elMesAnteriorSeRindeHastaElDiaSieteAunqueCambieElAno() throws Exception {
        comprar(scouts, "Noviembre", 100, "2026-11-30", JPG).andExpect(status().isBadRequest());
        reloj.fijar("2027-01-07");
        comprar(scouts, "Diciembre", 100, "2026-12-31", JPG).andExpect(status().isCreated());
        reloj.fijar("2027-01-08");
        comprar(scouts, "Tarde", 100, "2026-12-31", JPG).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Ya pasó el plazo para rendir ese mes"));
        comprar(scouts, "Enero", 100, "2027-01-02", JPG).andExpect(status().isCreated());
    }

    @Test
    void laBoletaSeReconocePorSuContenido() throws Exception {
        for (byte[] falsa : new byte[][]{
                "<!DOCTYPE html><script>alert(1)</script>".getBytes(),
                "<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\"/>".getBytes(),
                {(byte) 0xFF, (byte) 0xD8}, "RIFF1234WAVE".getBytes()}) {
            // El nombre y el tipo dicen que es una imagen
            comprar(scouts, "x", 100, "2026-12-05", falsa).andExpect(status().isBadRequest());
        }
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(JPG, 0, grande, 0, JPG.length);
        comprar(scouts, "x", 100, "2026-12-05", grande).andExpect(status().is(413))
                .andExpect(jsonPath("$.detail").value("La boleta puede pesar hasta 5 MB"));
        entityManager.clear();

        for (var caso : new Object[][]{
                {JPG, "image/jpeg", "jpeg"},
                {new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0}, "image/png", "png"},
                {"RIFF1234WEBPVP8 ".getBytes(), "image/webp", "webp"},
                {"%PDF-1.7 ...".getBytes(), "application/pdf", "pdf"}}) {
            long id = id(comprar(scouts, "x", 100, "2026-12-05", (byte[]) caso[0]));
            entityManager.flush();
            mvc.perform(get("/api/boletas/" + id).session(tesorero)).andExpect(status().isOk())
                    .andExpect(content().contentType((String) caso[1]))
                    .andExpect(content().bytes((byte[]) caso[0]))
                    .andExpect(header().string("Content-Disposition",
                            "attachment; filename=\"boleta-" + id + "." + caso[2] + "\""))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("Content-Security-Policy", "default-src 'none'; sandbox"))
                    .andExpect(header().string("Cache-Control", "no-store"));
        }
    }

    @Test
    void elTesoreroDeUnidadEsUnDirigenteActivoDeLaUnidad() throws Exception {
        for (Usuario malo : new Usuario[]{usuarioRepo.findByEmail("lobo@prueba.invalid").orElseThrow(),
                usuarioRepo.findByEmail("tesorero@prueba.invalid").orElseThrow()}) {
            elegir(scouts, malo.getId()).andExpect(status().isBadRequest());
        }
        elegir(asistente, responsable.getId()).andExpect(status().isForbidden());
        elegir(tesorero, responsable.getId()).andExpect(status().isForbidden());
        elegir(scouts, responsable.getId()).andExpect(status().isNoContent());
        assertThat(leer(scouts, "/api/rendiciones/unidad")).contains("\"vigente\":true");

        long id = id(comprar(scouts, "Cuerdas", 4000, "2026-12-05", JPG));
        revisar(id, true, null).andExpect(status().isNoContent());
        reloj.fijar("2027-01-08");
        responsable.setActivo(false);
        transferir("2026-12").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La unidad debe elegir a su tesorero de unidad"));
        assertThat(leer(tesorero, "/api/rendiciones/" + unidadScouts + "/2026-12")).contains("\"vigente\":false");
        responsable.setActivo(true);
        responsable.setUnidad(unidadRepo.findByNombre("Guías").orElseThrow());
        transferir("2026-12").andExpect(status().isConflict());
        assertThat(registro("ELEGIR_TESORERO_UNIDAD"))
                .containsExactly("unidad " + unidadScouts + ", usuario " + responsable.getId());
    }

    @Test
    void seRevisaYSeTransfiereUnaVezDesdeElDiaOcho() throws Exception {
        elegir(scouts, responsable.getId());
        long cuerdas = id(comprar(scouts, "Cuerdas", 4000, "2026-12-05", JPG));
        long dulces = id(comprar(scouts, "Dulces", 9000, "2026-12-06", JPG));

        revisar(cuerdas, true, null).andExpect(status().isNoContent());
        revisar(dulces, false, " ").andExpect(status().isBadRequest());
        reloj.fijar("2027-01-07");
        transferir("2026-12").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El mes se transfiere desde el día 8 del mes siguiente"));
        reloj.fijar("2027-01-08");
        transferir("2026-12").andExpect(jsonPath("$.detail").value("Quedan compras por revisar"));
        revisar(dulces, true, null).andExpect(status().isNoContent());
        transferir("2026-12").andExpect(jsonPath("$.detail").value("Supera lo que queda de la unidad"));
        revisar(dulces, false, "No corresponde").andExpect(status().isNoContent());

        enviar(tesorero, post("/api/rendiciones/" + unidadScouts + "/2026-12/transferencia"),
                "{\"fecha\": \"2027-01-09\"}").andExpect(status().isBadRequest());
        transferir("2026-12").andExpect(status().isCreated())
                .andExpect(jsonPath("$.monto").value(4000))
                .andExpect(jsonPath("$.fecha").value("2027-01-08"))
                .andExpect(jsonPath("$.recibe").value("responsable"));
        transferir("2026-12").andExpect(status().isConflict());
        revisar(cuerdas, false, "Tarde").andExpect(status().isConflict());

        String vista = leer(scouts, "/api/rendiciones/unidad?mes=2026-12");
        assertThat(JsonPath.<Integer>read(vista, "$.gastado")).isEqualTo(4000);
        assertThat(JsonPath.<Integer>read(vista, "$.queda")).isEqualTo(6000);
        assertThat(JsonPath.<List<String>>read(vista, "$.compras[*].estado"))
                .containsExactly("ACEPTADO", "RECHAZADO");
        String todas = leer(tesorero, "/api/rendiciones?mes=2026-12");
        assertThat(JsonPath.<List<Object>>read(todas, "$")).hasSize(6);
        assertThat(JsonPath.<List<Integer>>read(todas, "$[?(@.unidad == 'Scouts')].transferencia.monto"))
                .containsExactly(4000);

        // Sin compras se cierra en cero, sin necesitar tesorero de unidad
        enviar(tesorero, post("/api/rendiciones/" + unidad("Lobatos") + "/2026-12/transferencia"), "")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.monto").value(0));
        assertThat(registro("TRANSFERIR_RENDICION")).contains(
                "unidad " + unidadScouts + ", mes 2026-12, 4000, usuario " + responsable.getId());
        assertThat(registro("RECHAZAR_COMPRA"))
                .containsExactly("gasto " + dulces + ", unidad " + unidadScouts + ": No corresponde");
        // El registro lo muestra con nombres
        String cambios = leer(entrar("jefatura"), "/api/registro-cambios?tipo=DINERO");
        assertThat(JsonPath.<List<String>>read(cambios, "$[*].detalle")).contains(
                "gasto Dulces, unidad Scouts: No corresponde", "unidad Scouts, mes 2026-12, 4000, responsable");
    }

    @Test
    void lasPendientesSonLosMesesSinTransferirDelMasAntiguoAlMasNuevo() throws Exception {
        long vieja = id(comprar(lobatos, "Pinturas", 700, "2026-12-03", JPG));
        revisar(vieja, false, "No corresponde");
        comprar(scouts, "Cuerdas", 4000, "2026-12-05", JPG);
        reloj.fijar("2027-01-02");
        comprar(scouts, "Carpas", 2000, "2027-01-02", JPG);
        long dulces = id(comprar(scouts, "Dulces", 500, "2027-01-02", JPG));
        revisar(dulces, false, "No");

        String lista = leer(tesorero, "/api/rendiciones/pendientes");
        assertThat(JsonPath.<List<String>>read(lista, "$[*].mes")).containsExactly("2026-12", "2026-12", "2027-01");
        assertThat(JsonPath.<List<String>>read(lista, "$[*].unidad")).containsExactly("Lobatos", "Scouts", "Scouts");
        assertThat(JsonPath.<List<Integer>>read(lista, "$[*].compras")).containsExactly(1, 1, 2);
        // Lo rechazado no suma, pero el mes queda pendiente hasta cerrarlo
        assertThat(JsonPath.<List<Integer>>read(lista, "$[*].total")).containsExactly(0, 4000, 2000);
        assertThat(JsonPath.<List<Integer>>read(lista, "$[*].porRevisar")).containsExactly(0, 1, 1);
        assertThat(JsonPath.<String>read(lista, "$[0].plazo")).isEqualTo("2027-01-07");
        assertThat(JsonPath.<String>read(lista, "$[0].seTransfiereDesde")).isEqualTo("2027-01-08");

        reloj.fijar("2027-01-08");
        enviar(tesorero, post("/api/rendiciones/" + unidad("Lobatos") + "/2026-12/transferencia"), "")
                .andExpect(status().isCreated());
        assertThat(JsonPath.<List<String>>read(leer(entrar("jefatura"), "/api/rendiciones/pendientes"), "$[*].mes"))
                .containsExactly("2026-12", "2027-01");

        for (MockHttpSession no : new MockHttpSession[]{scouts, asistente, lobatos,
                entrar(usuario("apoderada", null, "ROLE_APODERADO")),
                entrar(usuario("presidenta", null, "ROLE_COMITE")),
                entrar(usuario("grupo", null, "ROLE_RESPONSABLE_GRUPO"))}) {
            mvc.perform(get("/api/rendiciones/pendientes").session(no)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/rendiciones/pendientes")).andExpect(status().isUnauthorized());
    }

    @Test
    void losGastosNoPasanLoQueQuedaYSeAnulan() throws Exception {
        for (String malo : new String[]{gasto("UNIDAD", "100", null), gasto("COBRO", "100", null),
                gasto("GRUPO", "100", 1L), gasto(null, "100", null)}) {
            subir(tesorero, "/api/gastos", malo, JPG).andExpect(status().isBadRequest());
        }
        subir(tesorero, "/api/gastos", gasto("GRUPO", "100", null), null).andExpect(status().isBadRequest());
        subir(tesorero, "/api/gastos", gasto("GRUPO", "10001", null), JPG).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Supera lo que queda: 10000"));
        long curso = id(subir(tesorero, "/api/gastos", gasto("FORMACION", "7000", null), JPG));
        subir(tesorero, "/api/gastos", gasto("FORMACION", "3001", null), JPG).andExpect(status().isConflict());
        long aseo = id(subir(tesorero, "/api/gastos", gasto("GRUPO", "2000", null), JPG));

        String antes = leer(tesorero, "/api/gastos");
        assertThat(JsonPath.<Integer>read(antes, "$.grupo.queda")).isEqualTo(8000);
        assertThat(JsonPath.<Integer>read(antes, "$.formacion.gastado")).isEqualTo(7000);
        assertThat(JsonPath.<List<Integer>>read(antes, "$.gastos[*].id"))
                .containsExactly((int) aseo, (int) curso);
        // Inicio ve lo mismo, sin cambiar lo que ya traía
        String planilla = leer(tesorero, "/api/planilla");
        assertThat(JsonPath.<Integer>read(planilla, "$.dinero.formacion.queda")).isEqualTo(3000);
        assertThat(JsonPath.<Integer>read(planilla, "$.dinero.grupo.queda")).isEqualTo(8000);
        assertThat(JsonPath.<List<Integer>>read(planilla, "$.dinero.unidades[?(@.unidad == 'Scouts')].queda"))
                .containsExactly(10000);
        assertThat(JsonPath.<List<Object>>read(planilla, "$.reparto")).hasSize(6);

        anular(curso, " ").andExpect(status().isBadRequest());
        anular(curso, "Se suspendió").andExpect(status().isNoContent());
        anular(curso, "Otra vez").andExpect(status().isConflict());
        assertThat(JsonPath.<Integer>read(leer(tesorero, "/api/gastos"), "$.formacion.queda")).isEqualTo(10000);
        // Las compras de unidad no se anulan, ni un gasto del grupo se revisa
        long compra = id(comprar(scouts, "Cuerdas", 4000, "2026-12-05", JPG));
        anular(compra, "x").andExpect(status().isNotFound());
        revisar(aseo, true, null).andExpect(status().isNotFound());
        assertThat(registro("ANOTAR_GASTO")).contains("gasto " + curso + ", 7000, sale de formación: Curso");
        assertThat(registro("ANULAR_GASTO")).containsExactly("gasto " + curso + ": Se suspendió");
    }

    @Test
    void cambiarElIdNoDejaEntrarALoDeOtros() throws Exception {
        long compra = id(comprar(scouts, "Cuerdas", 4000, "2026-12-05", JPG));
        long delGrupo = id(subir(tesorero, "/api/gastos", gasto("GRUPO", "100", null), JPG));
        entityManager.flush();
        MockHttpSession apoderado = entrar(usuario("apoderada", null, "ROLE_APODERADO"));
        MockHttpSession comite = entrar(usuario("presidenta", null, "ROLE_COMITE"));
        MockHttpSession grupo = entrar(usuario("grupo", null, "ROLE_RESPONSABLE_GRUPO"));
        MockHttpSession sinUnidad = entrar(usuario("suelto", null, "ROLE_RESPONSABLE_UNIDAD"));
        MockHttpSession admin = entrar("jefatura");

        for (MockHttpSession si : new MockHttpSession[]{scouts, asistente, tesorero, admin}) {
            mvc.perform(get("/api/boletas/" + compra).session(si)).andExpect(status().isOk());
        }
        for (long id : new long[]{compra, delGrupo, -1}) {
            for (MockHttpSession no : new MockHttpSession[]{lobatos, sinUnidad}) {
                mvc.perform(get("/api/boletas/" + id).session(no)).andExpect(status().isNotFound());
            }
            for (MockHttpSession no : new MockHttpSession[]{apoderado, comite, grupo}) {
                mvc.perform(get("/api/boletas/" + id).session(no)).andExpect(status().isForbidden());
            }
        }
        mvc.perform(get("/api/boletas/" + delGrupo).session(scouts)).andExpect(status().isNotFound());

        // Otra unidad ve solo lo suyo
        assertThat(leer(lobatos, "/api/rendiciones/unidad?mes=2026-12&unidadId=" + unidadScouts))
                .doesNotContain("Cuerdas", "Scouts");
        for (MockHttpSession no : new MockHttpSession[]{apoderado, comite, grupo, scouts, lobatos, asistente}) {
            for (String ruta : new String[]{"/api/rendiciones", "/api/rendiciones/" + unidadScouts + "/2026-12",
                    "/api/gastos"}) {
                mvc.perform(get(ruta).session(no)).andExpect(status().isForbidden());
            }
            revisar(no, compra, true, null).andExpect(status().isForbidden());
            enviar(no, post("/api/rendiciones/" + unidadScouts + "/2026-12/transferencia"), "")
                    .andExpect(status().isForbidden());
            enviar(no, post("/api/gastos/" + delGrupo + "/anular"), "{\"motivo\": \"x\"}")
                    .andExpect(status().isForbidden());
            subir(no, "/api/gastos", gasto("GRUPO", "100", null), JPG).andExpect(status().isForbidden());
        }
        for (MockHttpSession no : new MockHttpSession[]{apoderado, comite, grupo, tesorero, admin}) {
            mvc.perform(get("/api/rendiciones/unidad").session(no)).andExpect(status().isForbidden());
            comprar(no, "x", 100, "2026-12-05", JPG).andExpect(status().isForbidden());
            elegir(no, responsable.getId()).andExpect(status().isForbidden());
        }
        comprar(sinUnidad, "x", 100, "2026-12-05", JPG).andExpect(status().isForbidden());

        for (String ruta : new String[]{"/api/boletas/" + compra, "/api/rendiciones/unidad", "/api/gastos"}) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
        // Sin el token CSRF no se cambia nada
        for (MockHttpServletRequestBuilder pedido : List.of(put("/api/gastos/1/revision"), post("/api/gastos"),
                post("/api/gastos/1/anular"), post("/api/rendiciones/1/2026-12/transferencia"))) {
            mvc.perform(pedido.session(tesorero)).andExpect(status().isForbidden());
        }
        assertThat(gastoRepo.count()).isEqualTo(2);
    }

    @Test
    void elGrupoPoneLoQueFaltaYLaTransferenciaLoUsa() throws Exception {
        elegir(scouts, responsable.getId());
        comprar(scouts, "Carpas", 12000, "2026-12-05", JPG);
        long compra = gastoRepo.findAll().getFirst().getId();
        long rechazada = id(comprar(scouts, "Dulces", 900, "2026-12-05", JPG));
        revisar(rechazada, false, "No");
        long pedido = id(pedir(scouts, "5000", "Campamento"));

        String antes = leer(tesorero, "/api/solicitudes");
        assertThat(JsonPath.<Integer>read(antes, "$[0].tiene")).isEqualTo(10000);
        assertThat(JsonPath.<Integer>read(antes, "$[0].comprado")).isEqualTo(12000);
        assertThat(JsonPath.<Integer>read(antes, "$[0].falta")).isEqualTo(7000);
        revisar(compra, true, null);
        reloj.fijar("2027-01-08");
        transferir("2026-12").andExpect(jsonPath("$.detail").value("Supera lo que queda de la unidad"));

        responder(tesorero, pedido, true, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"))
                .andExpect(jsonPath("$.aporte").value(7000));
        responder(tesorero, pedido, true, null).andExpect(status().isConflict());
        responder(tesorero, pedido, false, "No").andExpect(status().isConflict());

        String planilla = leer(tesorero, "/api/planilla");
        assertThat(JsonPath.<Integer>read(planilla, "$.dinero.grupo.aportes")).isEqualTo(7000);
        assertThat(JsonPath.<Integer>read(planilla, "$.dinero.grupo.gastado")).isEqualTo(7000);
        assertThat(JsonPath.<Integer>read(planilla, "$.dinero.grupo.queda")).isEqualTo(3000);
        assertThat(JsonPath.<Integer>read(planilla, "$.dinero.formacion.aportes")).isZero();
        // El gasto del grupo ya no puede usar lo aportado
        subir(tesorero, "/api/gastos", gasto("GRUPO", "3001", null), JPG).andExpect(status().isConflict());

        transferir("2026-12").andExpect(status().isCreated()).andExpect(jsonPath("$.monto").value(12000));
        String vista = leer(scouts, "/api/rendiciones/unidad?mes=2026-12");
        assertThat(JsonPath.<Integer>read(vista, "$.aporte")).isEqualTo(7000);
        assertThat(JsonPath.<Integer>read(vista, "$.queda")).isEqualTo(5000);
        assertThat(leer(asistente, "/api/rendiciones/unidad?mes=2026-12")).contains("\"aporte\":null");
        assertThat(leer(scouts, "/api/solicitudes/unidad")).contains("\"aporte\":7000", "\"tiene\":null");

        assertThat(registro("PEDIR_DINERO")).containsExactly("unidad " + unidadScouts + ", 5000: Campamento");
        assertThat(registro("ACEPTAR_SOLICITUD"))
                .containsExactly("unidad " + unidadScouts + ", 5000, pone el grupo 7000");
        assertThat(JsonPath.<List<String>>read(leer(entrar("jefatura"), "/api/registro-cambios?tipo=DINERO"),
                "$[*].detalle")).contains("unidad Scouts, 5000: Campamento");
    }

    @Test
    void siAlcanzaNoPoneNadaYSiElGrupoNoTieneNoSeAcepta() throws Exception {
        long alcanza = id(pedir(scouts, "4000", "Sogas"));
        long mucho = id(pedir(scouts, "20001", "Bus"));
        responder(tesorero, alcanza, true, null).andExpect(jsonPath("$.aporte").value(0));
        responder(tesorero, mucho, true, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El grupo no tiene lo que falta: 10001"));
        responder(tesorero, mucho, false, " ").andExpect(status().isBadRequest());
        responder(tesorero, mucho, false, "No hay").andExpect(status().isOk())
                .andExpect(jsonPath("$.aporte").isEmpty());
        responder(tesorero, -1, true, null).andExpect(status().isNotFound());
        // La unidad lee por qué se rechazó; la aceptada va sin respuesta
        String suyas = leer(scouts, "/api/solicitudes/unidad");
        assertThat(JsonPath.<List<String>>read(suyas, "$[*].respuesta")).containsExactly("No hay", null);
        assertThat(registro("RECHAZAR_SOLICITUD"))
                .containsExactly("unidad " + unidadScouts + ", 20001: No hay");
    }

    @Test
    void laSolicitudSeValidaYCadaUnoVeLoSuyo() throws Exception {
        for (String[] mala : new String[][]{{"0", "x"}, {"-1", "x"}, {"1.5", "x"}, {"null", "x"},
                {"100", " "}, {"100", "x".repeat(301)}}) {
            pedir(scouts, mala[0], mala[1]).andExpect(status().isBadRequest());
        }
        long pedido = id(pedir(scouts, "4000", "Sogas"));
        pedir(scouts, "4000", " Sogas ").andExpect(status().isConflict());
        pedir(scouts, "4001", "Sogas").andExpect(status().isCreated());

        assertThat(leer(lobatos, "/api/solicitudes/unidad?unidadId=" + unidadScouts)).isEqualTo("[]");
        MockHttpSession sinUnidad = entrar(usuario("suelto", null, "ROLE_RESPONSABLE_UNIDAD"));
        pedir(sinUnidad, "1", "x").andExpect(status().isForbidden());
        mvc.perform(get("/api/solicitudes/unidad").session(sinUnidad)).andExpect(status().isForbidden());

        for (MockHttpSession no : new MockHttpSession[]{asistente, entrar("jefatura"), tesorero,
                entrar(usuario("apoderada", null, "ROLE_APODERADO")),
                entrar(usuario("presidenta", null, "ROLE_COMITE")),
                entrar(usuario("grupo", null, "ROLE_RESPONSABLE_GRUPO"))}) {
            pedir(no, "1", "x").andExpect(status().isForbidden());
            mvc.perform(get("/api/solicitudes/unidad").session(no)).andExpect(status().isForbidden());
        }
        for (MockHttpSession no : new MockHttpSession[]{scouts, asistente, lobatos,
                entrar(usuario("apoderada2", null, "ROLE_APODERADO")),
                entrar(usuario("presidenta2", null, "ROLE_COMITE")),
                entrar(usuario("grupo2", null, "ROLE_ASISTENTE_GRUPO"))}) {
            mvc.perform(get("/api/solicitudes").session(no)).andExpect(status().isForbidden());
            responder(no, pedido, true, null).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/solicitudes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/solicitudes/unidad")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/solicitudes").session(scouts)).andExpect(status().isForbidden());
        mvc.perform(put("/api/solicitudes/" + pedido + "/respuesta").session(tesorero))
                .andExpect(status().isForbidden());
    }

    @Test
    void cadaDirigenteVeAQuienesLlevanSuUnidadYNadaMas() throws Exception {
        Usuario abel = usuario("abel", "Scouts", "ROLE_ASISTENTE_UNIDAD");
        abel.getRoles().add(roleRepo.findByNombre("ROLE_APODERADO").orElseThrow());
        usuario("baja", "Scouts", "ROLE_ASISTENTE_UNIDAD").setActivo(false);
        usuario("apoderada", "Scouts", "ROLE_APODERADO");
        elegir(scouts, abel.getId()).andExpect(status().isNoContent());

        String deScouts = leer(asistente, "/api/unidad/dirigentes");

        assertThat(JsonPath.<List<String>>read(deScouts, "$[*].nombre"))
                .containsExactly("responsable", "abel", "asistente");
        assertThat(JsonPath.<List<String>>read(deScouts, "$[1].roles")).containsExactly("ROLE_ASISTENTE_UNIDAD");
        assertThat(JsonPath.<List<Boolean>>read(deScouts, "$[*].tesorero")).containsExactly(false, true, false);
        assertThat(JsonPath.<java.util.Map<String, Object>>read(deScouts, "$[0]"))
                .containsOnlyKeys("nombre", "roles", "tesorero");
        assertThat(JsonPath.<List<String>>read(leer(lobatos, "/api/unidad/dirigentes"), "$[*].nombre"))
                .containsExactly("lobo");
        usuario("suelto", null, "ROLE_RESPONSABLE_UNIDAD");
        assertThat(leer(entrar("suelto"), "/api/unidad/dirigentes")).isEqualTo("[]");

        for (String rol : List.of("ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_APODERADO", "ROLE_COMITE")) {
            usuario(rol.toLowerCase(), "Scouts", rol);
            mvc.perform(get("/api/unidad/dirigentes").session(entrar(rol.toLowerCase())))
                    .andExpect(status().isForbidden());
        }
    }

    private ResultActions pedir(MockHttpSession sesion, String monto, String motivo) throws Exception {
        return enviar(sesion, post("/api/solicitudes"),
                "{\"monto\": %s, \"motivo\": \"%s\"}".formatted(monto, motivo));
    }

    private ResultActions responder(MockHttpSession sesion, long id, boolean aceptar, String motivo)
            throws Exception {
        return enviar(sesion, put("/api/solicitudes/" + id + "/respuesta"), "{\"aceptar\": %s, \"motivo\": %s}"
                .formatted(aceptar, motivo == null ? null : "\"" + motivo + "\""));
    }

    private ResultActions comprar(MockHttpSession sesion, String que, int monto, String fecha, byte[] boleta)
            throws Exception {
        return subir(sesion, "/api/rendiciones/compras", datos(que, "Para la unidad", "" + monto, fecha), boleta);
    }

    private String datos(String que, String paraQue, String monto, String fecha) {
        return "{\"que\": \"%s\", \"paraQue\": \"%s\", \"monto\": %s, \"fecha\": \"%s\"}"
                .formatted(que, paraQue, monto, fecha);
    }

    private String gasto(String saleDe, String monto, Long cobroId) {
        return "{\"que\": \"Curso\", \"monto\": %s, \"fecha\": \"2026-12-10\", \"saleDe\": %s, \"cobroId\": %d}"
                .formatted(monto, saleDe == null ? null : "\"" + saleDe + "\"", cobroId);
    }

    private ResultActions subir(MockHttpSession sesion, String ruta, String datos, byte[] boleta) throws Exception {
        var pedido = multipart(ruta).file(new MockMultipartFile("datos", "", MediaType.APPLICATION_JSON_VALUE,
                datos.getBytes(StandardCharsets.UTF_8)));
        if (boleta != null) {
            pedido.file(new MockMultipartFile("boleta", "foto.jpg", "image/jpeg", boleta));
        }
        return mvc.perform(pedido.session(sesion).with(csrf()));
    }

    private ResultActions elegir(MockHttpSession sesion, Long usuarioId) throws Exception {
        return enviar(sesion, put("/api/rendiciones/tesorero-unidad"), "{\"usuarioId\": " + usuarioId + "}");
    }

    private ResultActions revisar(long id, boolean aceptar, String motivo) throws Exception {
        return revisar(tesorero, id, aceptar, motivo);
    }

    private ResultActions revisar(MockHttpSession sesion, long id, boolean aceptar, String motivo) throws Exception {
        return enviar(sesion, put("/api/gastos/" + id + "/revision"), "{\"aceptar\": %s, \"motivo\": %s}"
                .formatted(aceptar, motivo == null ? null : "\"" + motivo + "\""));
    }

    private ResultActions transferir(String mes) throws Exception {
        return enviar(tesorero, post("/api/rendiciones/" + unidadScouts + "/" + mes + "/transferencia"), "");
    }

    private ResultActions anular(long id, String motivo) throws Exception {
        return enviar(tesorero, post("/api/gastos/" + id + "/anular"), "{\"motivo\": \"" + motivo + "\"}");
    }

    private ResultActions enviar(MockHttpSession sesion, MockHttpServletRequestBuilder pedido, String cuerpo)
            throws Exception {
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private long id(ResultActions respuesta) throws Exception {
        String cuerpo = respuesta.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private String leer(MockHttpSession sesion, String ruta) throws Exception {
        entityManager.flush();
        return mvc.perform(get(ruta).session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private List<String> registro(String accion) {
        return registroRepo.findAll().stream().filter(r -> r.getAccion().equals(accion))
                .map(RegistroCambio::getDetalle).toList();
    }

    private Long unidad(String nombre) {
        return unidadRepo.findByNombre(nombre).orElseThrow().getId();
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

    private MockHttpSession entrar(Usuario usuario) throws Exception {
        return entrar(usuario.getNombre());
    }

    private MockHttpSession entrar(String nombre) throws Exception {
        return (MockHttpSession) enviar(new MockHttpSession(), post("/api/sesion"),
                "{\"usuario\": \"%s@prueba.invalid\", \"contrasena\": \"%s\"}".formatted(nombre, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }
}
