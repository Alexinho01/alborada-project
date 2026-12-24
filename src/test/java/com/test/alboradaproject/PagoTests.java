package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Pago;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.CobroService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojDePrueba.class)
@Transactional
class PagoTests {

    private static final String CLAVE = "clave-de-prueba";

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
    private PagoRepository pagoRepo;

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

    private Usuario admin;
    private MockHttpSession sesion;

    @BeforeEach
    void entrarComoTesorero() throws Exception {
        admin = usuario("jefatura", "ROLE_ADMIN");
        sesion = entrar(usuario("tesorero", "ROLE_TESORERO"));
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void elServidorSumaElTotalEIgnoraElMontoEnviado() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        List<Long> ids = deudas(id).stream().map(Deuda::getId).sorted().toList();

        enviar(sesion, "/api/pagos", "{\"beneficiarioId\": %d, \"deudaIds\": %s, \"medio\": \"EFECTIVO\", \"monto\": 1}"
                .formatted(id, ids))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(21500.0))
                .andExpect(jsonPath("$.medio").value("EFECTIVO"))
                .andExpect(jsonPath("$.deudas.length()").value(2));

        Pago pago = pagoRepo.findAll().getFirst();
        assertThat(pago.getMonto().intValue()).isEqualTo(21500);
        assertThat(pago.getFecha()).isEqualTo(LocalDateTime.parse("2026-05-10T12:00"));
        assertThat(pago.getRegistradoPor().getNombre()).isEqualTo("tesorero");
        assertThat(deudas(id)).extracting(Deuda::getEstado, Deuda::getPago)
                .containsOnly(tuple("PAGADO", pago));
        assertThat(registro("REGISTRAR_PAGO")).containsExactly("pago " + pago.getId() + ", beneficiario " + id
                + ", deudas " + ids + ", total 21500");
    }

    @Test
    void lasCuotasVanEnOrdenYLaCredencialNoBloquea() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        crearEl("2026-06-02");

        pagar(id, "2026-06").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Primero hay que pagar la cuota de 2026-05"));
        pagar(id, "2026-04").andExpect(status().isCreated());
        pagar(id, "2026-06", "2026-05").andExpect(status().isCreated());
    }

    @Test
    void laDeudaYaPagadaSeRechaza() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        pagar(id, "2026-05").andExpect(status().isCreated());

        pagar(id, "2026-05").andExpect(status().isConflict());

        assertThat(pagoRepo.count()).isEqualTo(1);
    }

    @Test
    void laDeudaDeOtraPersonaRespondeIgualQueUnaInexistente() throws Exception {
        long uno = inscribir("2026-05-10", "99000080-8");
        long otro = inscribir("2026-05-10", "99000081-6");
        Long ajena = deuda(otro, "2026-05").getId();
        Usuario apoderado = usuario("apoderado", "ROLE_APODERADO");

        for (String persona : new String[]{"\"beneficiarioId\": " + uno, "\"usuarioId\": " + apoderado.getId()}) {
            for (long deudaId : new long[]{ajena, -1}) {
                enviar(sesion, "/api/pagos", "{%s, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}".formatted(persona, deudaId))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.detail").value("La deuda no existe"));
            }
        }
        assertThat(deudas(otro)).extracting(Deuda::getEstado).containsOnly("PENDIENTE");
    }

    @Test
    void losPedidosMalEscritosSeRechazan() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        long deudaId = deuda(id, "2026-05").getId();
        String[] malos = {
                "\"deudaIds\": [%d], \"medio\": \"EFECTIVO\"".formatted(deudaId),
                "\"beneficiarioId\": %d, \"usuarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\""
                        .formatted(id, admin.getId(), deudaId),
                "\"beneficiarioId\": %d, \"medio\": \"EFECTIVO\"".formatted(id),
                "\"beneficiarioId\": %d, \"deudaIds\": [], \"medio\": \"EFECTIVO\"".formatted(id),
                "\"beneficiarioId\": %d, \"deudaIds\": [null], \"medio\": \"EFECTIVO\"".formatted(id),
                "\"beneficiarioId\": %d, \"deudaIds\": [%d, %d], \"medio\": \"EFECTIVO\"".formatted(id, deudaId, deudaId),
                "\"beneficiarioId\": %d, \"deudaIds\": [%d]".formatted(id, deudaId),
                "\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"CHEQUE\"".formatted(id, deudaId),
                "\"beneficiarioId\": %d, \"adelantarHasta\": \"julio\", \"medio\": \"EFECTIVO\"".formatted(id),
                "\"usuarioId\": %d, \"adelantarHasta\": \"2026-07\", \"medio\": \"EFECTIVO\"".formatted(admin.getId())};
        for (String malo : malos) {
            enviar(sesion, "/api/pagos", "{" + malo + "}").andExpect(status().isBadRequest());
        }
        for (String persona : new String[]{"beneficiarioId", "usuarioId"}) {
            enviar(sesion, "/api/pagos", "{\"%s\": -1, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}".formatted(persona, deudaId))
                    .andExpect(status().isNotFound());
        }
        assertThat(pagoRepo.count()).isZero();
    }

    @Test
    void elDirigentePagaSuCredencial() throws Exception {
        reloj.fijar("2026-05-10");
        Usuario dirigente = usuario("dirigente", "ROLE_ASISTENTE_UNIDAD");
        cobroService.crearPendientes();
        Long deudaId = deudaRepo.findByUsuarioIdAndEstado(dirigente.getId(), "PENDIENTE").getFirst().getId();

        enviar(sesion, "/api/pagos", "{\"usuarioId\": %d, \"deudaIds\": [%d], \"medio\": \"TRANSFERENCIA\"}"
                .formatted(dirigente.getId(), deudaId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(14500.0));
        long pago = pagoRepo.findAll().getFirst().getId();
        anular(sesion, pago, "No era").andExpect(status().isOk());

        assertThat(deudaRepo.findByUsuarioIdAndEstado(dirigente.getId(), "PENDIENTE")).hasSize(1);
    }

    @Test
    void enDiciembreYEneroSeAdelantaHastaMarzo() throws Exception {
        long diciembre = inscribir("2026-12-10", "99000080-8");
        adelantar(diciembre, "2027-04").andExpect(status().isBadRequest());
        adelantar(diciembre, "2026-12").andExpect(status().isBadRequest());
        adelantar(diciembre, "2027-03", "2026-12").andExpect(status().isCreated())
                .andExpect(jsonPath("$.deudas.length()").value(4));

        long enero = inscribir("2027-01-10", "99000081-6");
        adelantar(enero, "2027-04").andExpect(status().isBadRequest());
        adelantar(enero, "2027-03", "2027-01").andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(21000.0));
    }

    @Test
    void enMarzoNoHayQueAdelantarYEnAbrilSeLlegaAlMarzoSiguiente() throws Exception {
        long marzo = inscribir("2027-03-10", "99000080-8");
        adelantar(marzo, "2027-03").andExpect(status().isBadRequest());
        adelantar(marzo, "2027-04").andExpect(status().isBadRequest());

        long abril = inscribir("2027-04-10", "99000081-6");
        adelantar(abril, "2028-04").andExpect(status().isBadRequest());
        adelantar(abril, "2028-03", "2027-04").andExpect(status().isCreated())
                .andExpect(jsonPath("$.deudas.length()").value(12));
    }

    @Test
    void elAdelantoCobraElValorDeCadaMes() throws Exception {
        long id = inscribir("2027-01-10", "99000080-8");
        enviar(sesion, "/api/valores", "{\"tipo\": \"CUOTA_MENSUAL\", \"monto\": 8000, \"mes\": \"2027-02\"}")
                .andExpect(status().isOk());

        adelantar(id, "2027-03", "2027-01").andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(23000.0));
    }

    @Test
    void repetirElAdelantoNoAdelantaDeMas() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        adelantar(id, "2026-07", "2026-05").andExpect(status().isCreated());

        adelantar(id, "2026-07").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La cuota de 2026-07 ya está pagada"));

        assertThat(cuotas(id)).hasSize(3);
    }

    @Test
    void elAdelantoExigeLoAtrasadoYTomaSoloLaCuotaFuturaYaCreada() throws Exception {
        long atrasado = inscribir("2026-05-10", "99000080-8");
        adelantar(atrasado, "2026-07").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Primero hay que pagar la cuota de 2026-05"));

        long despuesDel15 = inscribir("2026-05-20", "99000081-6");
        adelantar(despuesDel15, "2026-07").andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(14000.0));
    }

    @Test
    void elInactivoPagaLoQueDebePeroNoAdelanta() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        beneficiarioRepo.findById(id).orElseThrow().setActivo(false);

        adelantar(id, "2026-07", "2026-05").andExpect(status().isConflict());
        pagar(id, "2026-05").andExpect(status().isCreated());
    }

    @Test
    void lasCuotasAdelantadasNoSeVuelvenACrear() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        adelantar(id, "2026-07", "2026-05").andExpect(status().isCreated());

        crearEl("2026-08-02");

        assertThat(cuotas(id)).extracting(Deuda::getMesRef, Deuda::getEstado).containsExactlyInAnyOrder(
                tuple("2026-05", "PAGADO"), tuple("2026-06", "PAGADO"), tuple("2026-07", "PAGADO"),
                tuple("2026-08", "PENDIENTE"));
    }

    @Test
    void anularDejaLasDeudasPendientesYGuardaLaHistoria() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        pagar(id, "2026-04", "2026-05").andExpect(status().isCreated());
        long pago = pagoRepo.findAll().getFirst().getId();

        mvc.perform(get("/api/pagos").session(sesion))
                .andExpect(jsonPath("$[0].beneficiarioId").value(id))
                .andExpect(jsonPath("$[0].usuarioId").isEmpty())
                .andExpect(jsonPath("$[0].nombre").value("Niño"))
                .andExpect(jsonPath("$[0].deudas.length()").value(2));

        reloj.fijar("2026-05-12");
        anular(sesion, pago, "Se marcó al niño equivocado").andExpect(status().isOk());

        assertThat(deudas(id)).extracting(Deuda::getEstado, Deuda::getPago).containsOnly(tuple("PENDIENTE", null));
        // Un pago anulado ya no se lista
        mvc.perform(get("/api/pagos").session(sesion)).andExpect(jsonPath("$").isEmpty());
        assertThat(pagoRepo.findAll().getFirst().getAnuladoMotivo()).isEqualTo("Se marcó al niño equivocado");
        assertThat(registro("ANULAR_PAGO")).containsExactly("pago " + pago + ", deudas "
                + deudas(id).stream().map(Deuda::getId).sorted().toList() + ": Se marcó al niño equivocado");
        anular(sesion, pago, "Otra vez").andExpect(status().isConflict());
        pagar(id, "2026-04", "2026-05").andExpect(status().isCreated());
    }

    @Test
    void alAnularSoloLasCuotasFuturasTomanElValorNuevo() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        adelantar(id, "2026-07", "2026-05").andExpect(status().isCreated());
        Pago pago = pagoRepo.findAll().getFirst();
        enviar(sesion, "/api/valores", "{\"tipo\": \"CUOTA_MENSUAL\", \"monto\": 8000, \"mes\": \"2026-06\"}")
                .andExpect(status().isOk());

        anular(sesion, pago.getId(), "Error").andExpect(status().isOk());

        assertThat(cuotas(id)).extracting(Deuda::getMesRef, d -> d.getMonto().intValue()).containsExactlyInAnyOrder(
                tuple("2026-05", 7000), tuple("2026-06", 8000), tuple("2026-07", 8000));
        assertThat(pago.getMonto().intValue()).isEqualTo(21000);
        pagar(id, "2026-05", "2026-06", "2026-07").andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(23000.0));
    }

    @Test
    void sinCambioDeValorLaCuotaAnuladaQuedaIgual() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        adelantar(id, "2026-06", "2026-05").andExpect(status().isCreated());

        anular(sesion, pagoRepo.findAll().getFirst().getId(), "Error").andExpect(status().isOk());

        assertThat(cuotas(id)).extracting(d -> d.getMonto().intValue()).containsExactly(7000, 7000);
    }

    @Test
    void elHistorialSeFiltraPorMedioYTraeLaUnidadSinAnulados() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        pagar(id, "2026-05").andExpect(status().isCreated());
        enviar(sesion, "/api/pagos", "{\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"TRANSFERENCIA\"}"
                .formatted(id, deuda(id, "2026-04").getId())).andExpect(status().isCreated());

        mvc.perform(get("/api/pagos").session(sesion))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].unidad").value("Scouts"));
        mvc.perform(get("/api/pagos?medio=EFECTIVO").session(sesion))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].medio").value("EFECTIVO"))
                .andExpect(jsonPath("$[0].anuladoPor").doesNotExist());
        mvc.perform(get("/api/pagos?medio=CHEQUE").session(sesion)).andExpect(status().isBadRequest());

        anular(sesion, deuda(id, "2026-05").getPago().getId(), "Error").andExpect(status().isOk());
        mvc.perform(get("/api/pagos?medio=EFECTIVO").session(sesion)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/pagos").session(sesion)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void primeroSeAnulanLasCuotasMasNuevas() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        pagar(id, "2026-05").andExpect(status().isCreated());
        long viejo = deuda(id, "2026-05").getPago().getId();
        adelantar(id, "2026-06").andExpect(status().isCreated());
        long nuevo = deuda(id, "2026-06").getPago().getId();
        pagar(id, "2026-04").andExpect(status().isCreated());
        long credencial = deuda(id, "2026-04").getPago().getId();

        anular(sesion, viejo, "Error").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Primero anula los pagos de las cuotas más nuevas"));
        anular(sesion, credencial, "Error").andExpect(status().isOk());
        anular(sesion, nuevo, "Error").andExpect(status().isOk());
        anular(sesion, viejo, "Error").andExpect(status().isOk());
    }

    @Test
    void anularPideUnMotivoDeHasta500Letras() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        pagar(id, "2026-05").andExpect(status().isCreated());
        long pago = pagoRepo.findAll().getFirst().getId();

        anular(sesion, pago, " ").andExpect(status().isBadRequest());
        anular(sesion, pago, "x".repeat(501)).andExpect(status().isBadRequest());
        enviar(sesion, "/api/pagos/" + pago + "/anular", "{}").andExpect(status().isBadRequest());
        anular(sesion, -1, "Error").andExpect(status().isNotFound());
        anular(sesion, pago, "x".repeat(500)).andExpect(status().isOk());
    }

    @Test
    void elHistorialVaDelMasNuevoAlMasAntiguoDe50En50() throws Exception {
        for (int i = 0; i < 51; i++) {
            Pago pago = new Pago();
            pago.setFecha(LocalDateTime.parse("2026-05-01T12:00").plusMinutes(i));
            pago.setMonto(BigDecimal.valueOf(1000 + i));
            pago.setMedio(Pago.Medio.EFECTIVO);
            pago.setRegistradoPor(admin);
            pagoRepo.save(pago);
        }

        mvc.perform(get("/api/pagos").session(sesion))
                .andExpect(jsonPath("$.length()").value(50))
                .andExpect(jsonPath("$[0].total").value(1050.0));
        mvc.perform(get("/api/pagos?pagina=1").session(sesion))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].total").value(1000.0));
        mvc.perform(get("/api/pagos?pagina=-1").session(sesion)).andExpect(status().isBadRequest());
    }

    @Test
    void soloElTesoreroYElAdministradorVenYRegistranPagos() throws Exception {
        long id = inscribir("2026-05-10", "99000080-8");
        String cuerpo = "{\"beneficiarioId\": %d, \"deudaIds\": [%d], \"medio\": \"EFECTIVO\"}"
                .formatted(id, deuda(id, "2026-05").getId());
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"}) {
            MockHttpSession otra = entrar(usuario(rol.toLowerCase(), rol));
            mvc.perform(get("/api/pagos").session(otra)).andExpect(status().isForbidden());
            enviar(otra, "/api/pagos", cuerpo).andExpect(status().isForbidden());
            anular(otra, 1, "Error").andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/pagos").session(new MockHttpSession())).andExpect(status().isUnauthorized());

        MockHttpSession administrador = entrar(admin);
        enviar(administrador, "/api/pagos", cuerpo).andExpect(status().isCreated());
        mvc.perform(get("/api/pagos").session(administrador)).andExpect(status().isOk());
        anular(administrador, pagoRepo.findAll().getFirst().getId(), "Error").andExpect(status().isOk());
    }

    private ResultActions pagar(long beneficiarioId, String... meses) throws Exception {
        return enviarPago(beneficiarioId, null, meses);
    }

    private ResultActions adelantar(long beneficiarioId, String hasta, String... meses) throws Exception {
        return enviarPago(beneficiarioId, hasta, meses);
    }

    // Las deudas marcadas se nombran por su mes; si no hay cuota de ese mes, es la credencial
    private ResultActions enviarPago(long beneficiarioId, String hasta, String... meses) throws Exception {
        String ids = List.of(meses).stream().map(m -> deuda(beneficiarioId, m).getId().toString())
                .collect(Collectors.joining(", ", "[", "]"));
        return enviar(sesion, "/api/pagos",
                "{\"beneficiarioId\": %d, \"deudaIds\": %s, \"adelantarHasta\": %s, \"medio\": \"EFECTIVO\"}"
                        .formatted(beneficiarioId, ids, hasta == null ? null : "\"" + hasta + "\""));
    }

    private ResultActions anular(MockHttpSession sesion, long pagoId, String motivo) throws Exception {
        return enviar(sesion, "/api/pagos/" + pagoId + "/anular", "{\"motivo\": \"%s\"}".formatted(motivo));
    }

    private List<String> registro(String accion) {
        return registroRepo.findAll().stream().filter(r -> r.getAccion().equals(accion))
                .map(RegistroCambio::getDetalle).toList();
    }

    private Deuda deuda(long beneficiarioId, String mes) {
        return deudas(beneficiarioId).stream().filter(d -> d.getMesRef().equals(mes))
                .min(Comparator.comparing(Deuda::getTipo, Comparator.reverseOrder())).orElseThrow();
    }

    private List<Deuda> cuotas(long beneficiarioId) {
        return deudas(beneficiarioId).stream().filter(d -> d.getTipo() == TipoDeuda.CUOTA_MENSUAL).toList();
    }

    private List<Deuda> deudas(long beneficiarioId) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario() != null && d.getBeneficiario().getId() == beneficiarioId)
                .toList();
    }

    private long inscribir(String dia, String rut) {
        reloj.fijar(dia);
        return beneficiarioService.inscribirNuevo(new InscripcionRequest("Niño", rut, LocalDate.of(2015, 3, 2), null,
                        unidadRepo.findByNombre("Scouts").orElseThrow().getId(),
                        new ApoderadoRequest("Prueba", null, "900000031")),
                admin.getId(), "ROLE_ADMIN").id();
    }

    private void crearEl(String dia) {
        reloj.fijar(dia);
        cobroService.crearPendientes();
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

    private MockHttpSession entrar(Usuario usuario) throws Exception {
        return (MockHttpSession) enviar(new MockHttpSession(), "/api/sesion",
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(usuario.getEmail(), CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }
}
