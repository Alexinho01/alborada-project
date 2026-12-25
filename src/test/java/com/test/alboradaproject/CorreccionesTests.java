package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Deuda;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class CorreccionesTests {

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

    private MockHttpSession tesorero;
    private long ana;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar("2026-12-20");
        ana = beneficiario("Ana", "99000201-0", null);
        usuario("tesorero", null, "ROLE_TESORERO");
        tesorero = entrar("tesorero");
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void cadaAnuladoDiceDeQuienEraYQuePagaba() throws Exception {
        long cuota = cuota(ana, "2026-12");
        long deCuota = id(pagar("\"beneficiarioId\": " + ana, cuota, ""));
        long jefe = usuario("jefe", "Scouts", "ROLE_RESPONSABLE_UNIDAD").getId();
        enviar(tesorero, post("/api/credenciales"), "{\"usuarioId\": " + jefe + "}").andExpect(status().isCreated());
        long credencial = deudaRepo.findByUsuarioIdAndEstado(jefe, "PENDIENTE").getFirst().getId();
        long deCredencial = id(pagar("\"usuarioId\": " + jefe, credencial, ""));

        // Con obligatorias la venta crea un pago; sin ellas solo deja saldo y no hay pago que anular
        long rifa = beneficio("Rifa", 2);
        vender(rifa, 3);
        long deVenta = numero(leer(tesorero, "/api/pagos"), "$[0].id");
        enviar(tesorero, post("/api/beneficios/" + rifa + "/ventas/" + ana + "/anular"), motivo("Se arrepintió"))
                .andExpect(status().isOk());
        long bingo = beneficio("Bingo", 0);
        vender(bingo, 5);
        enviar(tesorero, post("/api/beneficios/" + bingo + "/ventas/" + ana + "/anular"), motivo("Error"))
                .andExpect(status().isOk());

        long campamento = id(enviar(tesorero, post("/api/campamentos"), ("{\"nombre\": \"Verano\","
                + " \"vence\": \"2027-01-15\", \"costos\": [{\"nombre\": \"Bus\", \"valor\": 10000,"
                + " \"cantidad\": 1, \"pagan\": \"TODOS\"}], \"beneficiarioIds\": [%d]}").formatted(ana)));
        long deudaCampamento = numero(leer(tesorero, "/api/campamentos/" + campamento), "$.personas[0].deudaId");
        long deAbono = id(enviar(tesorero, post("/api/campamentos/" + campamento + "/abonos"),
                "{\"deudaId\": %d, \"monto\": 4000, \"medio\": \"EFECTIVO\"}".formatted(deudaCampamento)));

        enviar(tesorero, post("/api/saldos"),
                "{\"beneficiarioId\": %d, \"monto\": 1000, \"motivo\": \"Traía\"}".formatted(ana))
                .andExpect(status().isCreated());
        long otraCuota = cuota(ana, "2027-01");
        long conSaldo = id(pagar("\"beneficiarioId\": " + ana, otraCuota,
                ", \"saldoDe\": %d, \"saldoUsado\": 1000".formatted(ana)));

        assertThat(numero(leer(tesorero, "/api/pagos/anulados"), "$.length()")).isEqualTo(1);
        // El motivo imita el formato del registro y nombra otra deuda: no se lee
        anular(conSaldo, "x, deudas [" + credencial + "]: deudas [1]");
        anular(deCuota, "pago " + deCredencial + ", deudas [" + credencial + "]:");
        anular(deCredencial, "Error");
        anular(deAbono, "Error");

        String anulados = leer(tesorero, "/api/pagos/anulados");
        assertThat(numero(anulados, "$.length()")).isEqualTo(5);
        assertThat(uno(anulados, deCuota, "nombre")).isEqualTo("Ana");
        assertThat(uno(anulados, deCuota, "unidad")).isEqualTo("Scouts");
        assertThat(uno(anulados, deCuota, "deudas[*].id")).isEqualTo(List.of((int) cuota));
        assertThat(uno(anulados, conSaldo, "deudas[*].id")).isEqualTo(List.of((int) otraCuota));
        assertThat(uno(anulados, deCredencial, "nombre")).isEqualTo("jefe");
        assertThat(uno(anulados, deCredencial, "usuarioId")).isEqualTo((int) jefe);
        assertThat(uno(anulados, deCredencial, "deudas[*].motivo")).isEqualTo(List.of("Credencial"));
        assertThat(uno(anulados, deVenta, "deudas[*].motivo")).isEqualTo(List.of("Rifa"));
        assertThat(uno(anulados, deVenta, "motivo")).isEqualTo("Se arrepintió");
        assertThat(uno(anulados, deAbono, "deudas[*].motivo")).isEqualTo(List.of("Parte de Verano"));
        assertThat(uno(anulados, deAbono, "anuladoPor")).isEqualTo("tesorero");
        // La lista normal sigue sin ellos
        assertThat(numero(leer(tesorero, "/api/pagos"), "$.length()")).isZero();
        assertThat(numero(leer(tesorero, "/api/pagos/anulados?pagina=1"), "$.length()")).isZero();
    }

    @Test
    void losAnuladosSoloLosVenTesoreroYAdministrador() throws Exception {
        usuario("jefatura", null, "ROLE_ADMIN");
        leer(entrar("jefatura"), "/api/pagos/anulados");
        for (String rol : List.of("ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO", "ROLE_RESPONSABLE_UNIDAD",
                "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO", "ROLE_COMITE")) {
            usuario(rol.toLowerCase(), "Scouts", rol);
            mvc.perform(get("/api/pagos/anulados").session(entrar(rol.toLowerCase()))).andExpect(status().isForbidden());
        }
    }

    @Test
    void seCorrigenLosDatosYElRegistroDiceCualesSinSusValores() throws Exception {
        usuario("jefatura", null, "ROLE_ADMIN");
        MockHttpSession admin = entrar("jefatura");
        corregir(admin, ana, "Ana", "99.000.201-0", "2015-03-02", null).andExpect(status().isNoContent());
        assertThat(registro("EDITAR_BENEFICIARIO")).isEmpty();

        Beneficiario inactiva = beneficiarioRepo.findById(ana).orElseThrow();
        inactiva.setActivo(false);
        corregir(admin, ana, " Ana María ", "99000202-9", "2015-04-02", "Calle 1").andExpect(status().isNoContent());

        String ficha = leer(admin, "/api/beneficiarios/" + ana);
        assertThat(JsonPath.<String>read(ficha, "$.nombre")).isEqualTo("Ana María");
        assertThat(JsonPath.<String>read(ficha, "$.rut")).isEqualTo("99000202-9");
        assertThat(registro("EDITAR_BENEFICIARIO"))
                .containsExactly("beneficiario " + ana + ": nombre, RUT, fecha de nacimiento, dirección");

        beneficiario("Beto", "99000203-7", null);
        corregir(admin, ana, "Ana María", "99000203-7", "2015-04-02", "Calle 1").andExpect(status().isConflict());
        corregir(admin, ana, "Ana María", "99000203-1", "2015-04-02", null).andExpect(status().isBadRequest());
        corregir(admin, ana, " ", "99000202-9", "2015-04-02", null).andExpect(status().isBadRequest());
        corregir(admin, ana, "Ana", "99000202-9", "2027-01-01", null).andExpect(status().isBadRequest());
        corregir(admin, 999999, "Ana", "99000204-5", "2015-04-02", null).andExpect(status().isNotFound());
    }

    @Test
    void cadaRolCorrigeSoloLoQueLeToca() throws Exception {
        long lobato = beneficiario("Lalo", "99000204-5", null);
        beneficiarioRepo.findById(lobato).orElseThrow()
                .setUnidad(unidadRepo.findByNombre("Lobatos").orElseThrow());
        for (String rol : List.of("ROLE_ADMIN", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_TESORERO", "ROLE_APODERADO",
                "ROLE_COMITE")) {
            usuario(rol.toLowerCase(), "Scouts", rol);
            MockHttpSession sesion = entrar(rol.toLowerCase());
            boolean grupo = rol.endsWith("ADMIN") || rol.endsWith("GRUPO");
            boolean unidad = rol.endsWith("UNIDAD");
            corregir(sesion, ana, "Ana " + rol, "99000201-0", "2015-03-02", null)
                    .andExpect(status().is(grupo || unidad ? 204 : 403));
            corregir(sesion, lobato, "Lalo " + rol, "99000204-5", "2015-03-02", null)
                    .andExpect(status().is(grupo ? 204 : 403));
        }
    }

    private ResultActions corregir(MockHttpSession sesion, long id, String nombre, String rut, String nacimiento,
                                   String direccion) throws Exception {
        return enviar(sesion, put("/api/beneficiarios/" + id), ("{\"nombre\": \"%s\", \"rut\": \"%s\","
                + " \"fechaNacimiento\": %s, \"direccion\": %s}").formatted(nombre, rut,
                nacimiento == null ? null : "\"" + nacimiento + "\"",
                direccion == null ? null : "\"" + direccion + "\""));
    }

    @Test
    void sinRutNiFechaSeCorrigeElNombreSeVeYSeCambiaDeUnidad() throws Exception {
        Beneficiario nuevo = beneficiarioRepo.findById(ana).orElseThrow();
        nuevo.setRut(null);
        nuevo.setFechaNacimiento(null);
        usuario("jefatura", null, "ROLE_ADMIN");
        MockHttpSession admin = entrar("jefatura");

        corregir(admin, ana, "Ana Prueba", "", null, null).andExpect(status().isNoContent());
        assertThat(registro("EDITAR_BENEFICIARIO")).containsExactly("beneficiario " + ana + ": nombre");
        for (String ruta : List.of("/api/beneficiarios", "/api/beneficiarios/" + ana, "/api/lista?unidadId="
                + unidadRepo.findByNombre("Scouts").orElseThrow().getId())) {
            leer(admin, ruta);
        }
        enviar(admin, post("/api/beneficiarios/" + ana + "/cambios"), "{\"tipo\": \"UNIDAD\"}")
                .andExpect(status().isCreated());
        leer(admin, "/api/cambios");
        leer(admin, "/api/planilla");

        corregir(admin, ana, "Ana Prueba", "99000202-9", "2015-03-02", null).andExpect(status().isNoContent());
        corregir(admin, ana, "Ana Prueba", "", "2015-03-02", null).andExpect(status().isBadRequest());
        corregir(admin, ana, "Ana Prueba", "99000202-9", null, null).andExpect(status().isBadRequest());
    }

    private long cuota(long beneficiarioId, String mes) {
        Deuda cuota = new Deuda();
        cuota.setBeneficiario(beneficiarioRepo.findById(beneficiarioId).orElseThrow());
        cuota.setTipo(Deuda.TipoDeuda.CUOTA_MENSUAL);
        cuota.setMonto(BigDecimal.valueOf(5000));
        cuota.setEstado("PENDIENTE");
        cuota.setMesRef(mes);
        cuota.setVence(LocalDate.of(2027, 1, 31));
        return deudaRepo.save(cuota).getId();
    }

    private ResultActions pagar(String quien, long deuda, String saldo) throws Exception {
        return enviar(tesorero, post("/api/pagos"),
                "{%s, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"%s}".formatted(quien, deuda, saldo));
    }

    private void anular(long pago, String motivo) throws Exception {
        enviar(tesorero, post("/api/pagos/" + pago + "/anular"), motivo(motivo)).andExpect(status().isOk());
    }

    private String motivo(String motivo) {
        return "{\"motivo\": \"" + motivo + "\"}";
    }

    private long beneficio(String nombre, int obligatorias) throws Exception {
        return id(enviar(tesorero, post("/api/beneficios"), ("{\"nombre\": \"%s\", \"valorVenta\": 1000,"
                + " \"obligatorias\": %d, \"vence\": \"2027-01-15\", \"todoElGrupo\": true}")
                .formatted(nombre, obligatorias)));
    }

    private void vender(long beneficio, int vendidas) throws Exception {
        enviar(tesorero, post("/api/beneficios/" + beneficio + "/ventas"),
                "{\"beneficiarioId\": %d, \"vendidas\": %d, \"medio\": \"EFECTIVO\"}".formatted(ana, vendidas))
                .andExpect(status().is2xxSuccessful());
    }

    private Object uno(String json, long pago, String campo) {
        List<Object> hallados = JsonPath.read(json, "$[?(@.id == " + pago + ")]." + campo);
        return campo.contains("[*]") ? hallados : hallados.getFirst();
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
