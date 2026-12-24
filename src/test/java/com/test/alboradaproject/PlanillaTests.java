package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Pago;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.CobroRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.PagoRequest;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class PlanillaTests {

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
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private UnidadRepository unidadRepo;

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
    void elRepartoSumaSiempreElTotalYCuentaSoloElAnio() throws Exception {
        long ana = inscribir("Ana", "99000090-5", "Scouts");
        long beto = inscribir("Beto", "99000091-3", "Scouts");
        pagarCuota(ana, "2026-05");
        pagarCuota(beto, "2026-05");
        deudaVieja(ana, "2025-12", "PAGADO");

        String planilla = planilla("");

        List<String> unidades = JsonPath.read(planilla, "$.reparto[*].unidad");
        assertThat(unidades).containsExactly("Golondrinas", "Lobatos", "Guías", "Scouts", "Pioneros", "Caminantes");
        assertThat(reparto(planilla, "Scouts")).containsExactly(14000, 4668, 4666, 4666);
        assertThat(reparto(planilla, "Lobatos")).containsExactly(0, 0, 0, 0);
        assertThat(JsonPath.<List<Integer>>read(planilla, "$.anios")).containsExactly(2025, 2026);
        assertThat(reparto(planilla("?anio=2025"), "Scouts")).containsExactly(7000, 2334, 2333, 2333);
    }

    @Test
    void cadaPersonaVaConSuTipoYSusDeudas() throws Exception {
        long ana = inscribir("Ana", "99000090-5", "Scouts");
        long inactivo = inscribir("Inactivo", "99000091-3", "Scouts");
        long ido = inscribir("Ido", "99000092-1", "Lobatos");
        pagarCuota(ana, "2026-05");
        deudaVieja(ana, "2025-11", "PENDIENTE");
        beneficiarioRepo.findById(inactivo).orElseThrow().setActivo(false);
        beneficiarioRepo.findById(ido).orElseThrow().setActivo(false);
        deudaRepo.deleteAll(deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario() != null && d.getBeneficiario().getId() == ido).toList());
        Usuario dirigente = usuario("Dirige unidad", "ROLE_ASISTENTE_UNIDAD");
        dirigente.setUnidad(unidadRepo.findByNombre("Lobatos").orElseThrow());
        Usuario deGrupo = usuario("Dirige grupo", "ROLE_RESPONSABLE_GRUPO", "ROLE_APODERADO");
        deGrupo.setUnidad(dirigente.getUnidad());
        cobroService.crearPendientes();
        Usuario apoderado = usuario("Carla", "ROLE_APODERADO");
        cobroService.agregarCredencial(apoderado.getId(), admin.getId(), "ROLE_ADMIN");
        Usuario anulado = usuario("Sin credencial", "ROLE_APODERADO");
        cobroService.agregarCredencial(anulado.getId(), admin.getId(), "ROLE_ADMIN");
        cobroService.anularCredencial(credencialDe(anulado).getId(), "Error", admin.getId(), "ROLE_ADMIN");
        long vale = cobrar("Campamento", "2026-07-01");
        long malo = cobrar("Equivocado", "2026-06-01");
        cobroService.anular(malo, "Error", admin.getId(), "ROLE_ADMIN");

        String planilla = planilla("");

        assertThat(JsonPath.<List<String>>read(planilla, "$.personas[*].nombre"))
                .containsExactly("Ana", "Carla", "Dirige grupo", "Dirige unidad", "Inactivo");
        assertThat(JsonPath.<List<Object>>read(planilla, "$.cobros[*].id")).containsExactly((int) vale);
        assertThat(JsonPath.<List<Object>>read(planilla, "$.cobros[*].unidad")).containsExactly("Scouts");
        assertThat(planilla).doesNotContain("ANULADA", "Equivocado");

        assertThat(persona(planilla, "Ana")).containsEntry("tipo", "BENEFICIARIO").containsEntry("unidad", "Scouts")
                .containsEntry("activo", true).containsEntry("usuarioId", null);
        // La cuota de otro año suma en lo atrasado, pero no sale en la planilla de este
        assertThat(atrasado(planilla, "Ana")).isEqualTo(7000);
        assertThat(atrasado(planilla, "Inactivo")).isZero();
        assertThat(atrasado(planilla, "Carla")).isZero();
        deudaVieja(ana, "2025-10", "PENDIENTE");
        assertThat(atrasado(planilla(""), "Ana")).isEqualTo(14000);
        assertThat(deudas(planilla, "Ana")).extracting(d -> d.get("tipo") + " " + d.get("mes") + " "
                        + d.get("estado") + " " + d.get("medio") + " " + d.get("cobroId"))
                .containsExactlyInAnyOrder("CUOTA_MENSUAL 2026-05 PAGADO EFECTIVO null",
                        "REGISTRO 2026-04 PENDIENTE null null", "BENEFICIOS null PENDIENTE null " + vale);
        assertThat(persona(planilla, "Inactivo")).containsEntry("activo", false);
        assertThat(persona(planilla, "Carla")).containsEntry("tipo", "APODERADO").containsEntry("unidad", null)
                .containsEntry("beneficiarioId", null);
        assertThat(persona(planilla, "Dirige unidad")).containsEntry("tipo", "DIRIGENTE")
                .containsEntry("unidad", "Lobatos");
        assertThat(persona(planilla, "Dirige grupo")).containsEntry("tipo", "DIRIGENTE")
                .containsEntry("unidad", null);
        assertThat(planilla).doesNotContain("@", "900000031", "99000090", "2015-03-02", "Calle", "rut", "telefono");
    }

    @Test
    void unInactivoSigueMientrasDebaAlgoDeOtroAnio() throws Exception {
        long ana = inscribir("Ana", "99000090-5", "Scouts");
        beneficiarioRepo.findById(ana).orElseThrow().setActivo(false);

        assertThat(JsonPath.<List<Object>>read(planilla("?anio=2030"), "$.personas")).isEmpty();
        deudaVieja(ana, "2025-11", "PENDIENTE");
        assertThat(atrasado(planilla("?anio=2030"), "Ana")).isEqualTo(7000);
    }

    @Test
    void enEneroSigueLaCredencialAnteriorYDespuesVence() throws Exception {
        Usuario apoderado = usuario("Carla", "ROLE_APODERADO");
        cobroService.agregarCredencial(apoderado.getId(), admin.getId(), "ROLE_ADMIN");

        reloj.fijar("2027-01-10");
        String enero = planilla("");
        assertThat(JsonPath.<Integer>read(enero, "$.anio")).isEqualTo(2027);
        assertThat(JsonPath.<String>read(enero, "$.temporada")).isEqualTo("2026-04");
        assertThat(deudas(enero, "Carla")).extracting(d -> d.get("estado")).containsExactly("PENDIENTE");

        reloj.fijar("2027-02-01");
        String febrero = planilla("");
        assertThat(deudas(febrero, "Carla")).extracting(d -> d.get("estado"), d -> d.get("atrasada"))
                .containsExactly(tuple("VENCIDA", false));
        assertThat(atrasado(febrero, "Carla")).isZero();

        reloj.fijar("2027-05-10");
        assertThat(JsonPath.<String>read(planilla(""), "$.temporada")).isEqualTo("2027-04");
        assertThat(JsonPath.<String>read(planilla("?anio=2026"), "$.temporada")).isEqualTo("2026-04");
    }

    @Test
    void lasPosiblesSonApoderadosSinCargoNiCredencial() throws Exception {
        Usuario carla = usuario("Carla", "ROLE_APODERADO");
        usuario("Dirigente", "ROLE_APODERADO", "ROLE_ASISTENTE_GRUPO");
        usuario("Inactiva", "ROLE_APODERADO").setActivo(false);

        assertThat(posibles()).containsExactly("Carla");
        cobroService.agregarCredencial(carla.getId(), admin.getId(), "ROLE_ADMIN");
        assertThat(posibles()).isEmpty();
        cobroService.anularCredencial(credencialDe(carla).getId(), "Error", admin.getId(), "ROLE_ADMIN");
        entityManager.flush();
        assertThat(posibles()).containsExactly("Carla");
        reloj.fijar("2027-02-01");
        assertThat(posibles()).isEmpty();
    }

    @Test
    void soloElTesoreroYElAdministradorEntranYElAnioTieneLimites() throws Exception {
        for (String ruta : new String[]{"/api/planilla", "/api/credenciales/posibles"}) {
            for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                    "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"}) {
                mvc.perform(get(ruta).session(como(rol))).andExpect(status().isForbidden());
            }
            mvc.perform(get(ruta).session(como("ROLE_ADMIN"))).andExpect(status().isOk());
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
        for (String malo : new String[]{"2019", "2101", "x"}) {
            mvc.perform(get("/api/planilla?anio=" + malo).session(como("ROLE_TESORERO")))
                    .andExpect(status().isBadRequest());
        }
    }

    private String planilla(String parametros) throws Exception {
        entityManager.flush();
        return leer("/api/planilla" + parametros);
    }

    private List<String> posibles() throws Exception {
        return JsonPath.read(leer("/api/credenciales/posibles"), "$[*].nombre");
    }

    private String leer(String ruta) throws Exception {
        return mvc.perform(get(ruta).session(como("ROLE_TESORERO")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private List<Integer> reparto(String planilla, String unidad) {
        Map<String, Number> fila = JsonPath.<List<Map<String, Number>>>read(planilla,
                "$.reparto[?(@.unidad == '" + unidad + "')]").getFirst();
        return List.of(fila.get("total").intValue(), fila.get("grupo").intValue(), fila.get("formacion").intValue(),
                fila.get("parteUnidad").intValue());
    }

    private Map<String, Object> persona(String planilla, String nombre) {
        return JsonPath.<List<Map<String, Object>>>read(planilla, "$.personas[?(@.nombre == '" + nombre + "')]")
                .getFirst();
    }

    private int atrasado(String planilla, String nombre) {
        return ((Number) persona(planilla, nombre).get("atrasado")).intValue();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> deudas(String planilla, String nombre) {
        return (List<Map<String, Object>>) persona(planilla, nombre).get("deudas");
    }

    private long inscribir(String nombre, String rut, String unidad) {
        return beneficiarioService.inscribirNuevo(new InscripcionRequest(nombre, rut, LocalDate.of(2015, 3, 2),
                        "Calle 1", unidadRepo.findByNombre(unidad).orElseThrow().getId(),
                        new ApoderadoRequest("Prueba", null, "900000031")),
                admin.getId(), "ROLE_ADMIN").id();
    }

    private void pagarCuota(long beneficiarioId, String mes) {
        Long id = deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario() != null && d.getBeneficiario().getId() == beneficiarioId)
                .filter(d -> d.getTipo() == Deuda.TipoDeuda.CUOTA_MENSUAL && d.getMesRef().equals(mes))
                .findFirst().orElseThrow().getId();
        pagoService.registrar(new PagoRequest(beneficiarioId, null, List.of(id), null, Pago.Medio.EFECTIVO),
                admin.getId(), "ROLE_ADMIN");
    }

    private void deudaVieja(long beneficiarioId, String mes, String estado) {
        Deuda deuda = new Deuda();
        deuda.setTipo(Deuda.TipoDeuda.CUOTA_MENSUAL);
        deuda.setMonto(BigDecimal.valueOf(7000));
        deuda.setEstado(estado);
        deuda.setMesRef(mes);
        deuda.setVence(LocalDate.parse(mes + "-15"));
        deuda.setBeneficiario(beneficiarioRepo.findById(beneficiarioId).orElseThrow());
        deudaRepo.save(deuda);
    }

    private long cobrar(String motivo, String vence) {
        return cobroService.cobrar(new CobroRequest(motivo, BigDecimal.valueOf(15000), LocalDate.parse(vence),
                        unidadRepo.findByNombre("Scouts").orElseThrow().getId(), null),
                admin.getId(), "ROLE_ADMIN").id();
    }

    private Deuda credencialDe(Usuario usuario) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getUsuario() != null && d.getUsuario().getId().equals(usuario.getId()))
                .findFirst().orElseThrow();
    }

    private MockHttpSession como(String rol) throws Exception {
        Usuario u = usuarioRepo.findByEmail(rol.toLowerCase() + "@prueba.invalid")
                .orElseGet(() -> usuario(rol.toLowerCase(), rol));
        return (MockHttpSession) mvc.perform(post("/api/sesion").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(u.getEmail(), CLAVE)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private Usuario usuario(String nombre, String... roles) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(nombre.toLowerCase().replace(' ', '.') + "@prueba.invalid");
        u.setContrasena(encoder.encode(CLAVE));
        for (String rol : roles) {
            u.getRoles().add(roleRepo.findByNombre(rol).orElseThrow());
        }
        return usuarioRepo.save(u);
    }
}
