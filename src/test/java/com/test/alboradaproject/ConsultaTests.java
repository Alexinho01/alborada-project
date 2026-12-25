package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.ApoderadoService;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.CobroService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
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
class ConsultaTests {

    private static final String CLAVE = "clave-de-prueba";
    private static final String[] VEN_TODO = {"ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO",
            "ROLE_ASISTENTE_GRUPO"};
    private static final String[] TODOS = {"ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO",
            "ROLE_ASISTENTE_GRUPO", "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"};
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
    private ApoderadoService apoderadoService;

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
    private EntityManagerFactory fabrica;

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
    void elTesoreroCobraAUnaUnidadOATodoElGrupo() throws Exception {
        long scout = inscribir("99000090-5", "Scouts");
        long lobato = inscribir("99000091-3", "Lobatos");
        long inactivo = inscribir("99000092-1", "Scouts");
        beneficiarioRepo.findById(inactivo).orElseThrow().setActivo(false);
        MockHttpSession sesion = como("ROLE_TESORERO");

        cobrar(sesion, "  Campamento   de Verano ", "15000", "2026-05-10", "\"unidadId\": " + unidad("Scouts"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(1))
                .andExpect(jsonPath("$.total").value(15000));
        cobrar(sesion, "Polerón", "9000", "2026-06-01", "\"todoElGrupo\": true")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(2))
                .andExpect(jsonPath("$.total").value(18000));

        assertThat(extraordinarios(scout)).extracting(Deuda::getMotivo, Deuda::getMesRef)
                .containsExactlyInAnyOrder(tuple("Campamento de Verano", null), tuple("Polerón", null));
        assertThat(extraordinarios(lobato)).extracting(Deuda::getMotivo).containsExactly("Polerón");
        assertThat(extraordinarios(inactivo)).isEmpty();
        assertThat(registroRepo.findAll()).filteredOn(r -> r.getAccion().equals("CREAR_COBRO"))
                .extracting(RegistroCambio::getDetalle)
                .extracting(detalle -> detalle.toString().replaceFirst("cobro [0-9]+: ", ""))
                .containsExactlyInAnyOrder("Campamento de Verano, 15000, unidad " + unidad("Scouts") + ", 1 deudas",
                        "Polerón, 9000, todo el grupo, 2 deudas");
    }

    @Test
    void elCobroRepetidoOMalEscritoNoCreaNada() throws Exception {
        long scout = inscribir("99000090-5", "Scouts");
        MockHttpSession sesion = como("ROLE_ADMIN");
        String aScouts = "\"unidadId\": " + unidad("Scouts");
        cobrar(sesion, "Campamento", "15000", "2026-06-01", aScouts).andExpect(status().isCreated());

        cobrar(sesion, "CAMPAMENTO ", "20000", "2026-06-01", aScouts).andExpect(status().isConflict());
        cobrar(sesion, "Campamento", "15000", "2026-06-01", "\"todoElGrupo\": true").andExpect(status().isConflict());
        cobrar(sesion, "Otro", "15000", "2026-06-01", "\"unidadId\": " + unidad("Pioneros")).andExpect(status().isConflict());
        cobrar(sesion, "Otro", "15000", "2026-06-01", "\"unidadId\": -1").andExpect(status().isNotFound());
        String[][] malos = {
                {"Otro", "15000", "2026-06-01", "\"todoElGrupo\": false"},
                {"Otro", "15000", "2026-06-01", aScouts + ", \"todoElGrupo\": true"},
                {"   ", "15000", "2026-06-01", aScouts}, {"x".repeat(201), "15000", "2026-06-01", aScouts},
                {"Otro", "0", "2026-06-01", aScouts}, {"Otro", "10.5", "2026-06-01", aScouts},
                {"Otro", "100000000", "2026-06-01", aScouts}, {"Otro", "15000", "2026-05-09", aScouts},
                {"Otro", "15000", "mañana", aScouts}};
        for (String[] m : malos) {
            cobrar(sesion, m[0], m[1], m[2], m[3]).andExpect(status().isBadRequest());
        }
        enviar(sesion, "/api/cobros", "{%s, \"monto\": 1, \"vence\": \"2026-06-01\"}".formatted(aScouts))
                .andExpect(status().isBadRequest());
        assertThat(extraordinarios(scout)).hasSize(1);

        // Otro plazo sí es otro cobro
        cobrar(sesion, "Campamento", "15000", "2026-07-01", aScouts).andExpect(status().isCreated());
    }

    @Test
    void elCobroExtraordinarioSePagaYNoBloqueaLasCuotas() throws Exception {
        long id = inscribir("99000090-5", "Scouts");
        MockHttpSession sesion = como("ROLE_TESORERO");
        cobrar(sesion, "Campamento", "15000", "2026-05-10", "\"todoElGrupo\": true").andExpect(status().isCreated());
        reloj.fijar("2026-05-20");
        Long cuota = deuda(id, "Cuota mensual");
        Long extra = deuda(id, "Campamento");

        pagar(sesion, id, cuota).andExpect(status().isCreated());
        pagar(sesion, id, extra).andExpect(status().isCreated())
                .andExpect(jsonPath("$.deudas[0].motivo").value("Campamento"));
    }

    @Test
    void cadaRolVeSoloLoSuyo() throws Exception {
        long scout = inscribir("99000090-5", "Scouts");
        long lobato = inscribir("99000091-3", "Lobatos", "900000032");
        reloj.fijar("2026-05-16");

        for (String rol : VEN_TODO) {
            MockHttpSession sesion = como(rol);
            assertThat(ids(sesion, "/api/beneficiarios", "id")).containsExactlyInAnyOrder(scout, lobato);
            assertThat(ids(sesion, "/api/atrasados", "beneficiarioId")).containsExactlyInAnyOrder(scout, lobato);
            ver(sesion, scout).andExpect(status().isOk());
            ver(sesion, -1).andExpect(status().isNotFound());
        }

        MockHttpSession responsable = comoDirigente("ROLE_RESPONSABLE_UNIDAD", "Scouts");
        assertThat(ids(responsable, "/api/beneficiarios", "id")).containsExactly(scout);
        assertThat(ids(responsable, "/api/atrasados", "beneficiarioId")).containsExactly(scout);
        ver(responsable, scout).andExpect(status().isOk());

        MockHttpSession asistente = comoDirigente("ROLE_ASISTENTE_UNIDAD", "Scouts");
        mvc.perform(get("/api/beneficiarios").session(asistente))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].credencialPagada").value(false))
                .andExpect(jsonPath("$[0].deudaPendiente").isEmpty());
        ver(asistente, scout).andExpect(status().isForbidden());
        mvc.perform(get("/api/atrasados").session(asistente)).andExpect(status().isForbidden());

        MockHttpSession apoderado = entrar(cuenta(APODERADO), APODERADO);
        assertThat(ids(apoderado, "/api/beneficiarios", "id")).containsExactly(scout);
        ver(apoderado, scout).andExpect(status().isOk());
        mvc.perform(get("/api/atrasados").session(apoderado)).andExpect(status().isForbidden());

        // Cambiando el id: igual para uno ajeno que para uno que no existe
        for (MockHttpSession sesion : List.of(responsable, apoderado, asistente)) {
            for (long otro : new long[]{lobato, -1}) {
                ver(sesion, otro).andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.detail").value("No tienes permiso sobre este beneficiario"));
            }
        }

        MockHttpSession sinUnidad = como("ROLE_RESPONSABLE_UNIDAD");
        assertThat(ids(sinUnidad, "/api/beneficiarios", "id")).isEmpty();
        assertThat(ids(sinUnidad, "/api/atrasados", "beneficiarioId")).isEmpty();
        ver(sinUnidad, scout).andExpect(status().isForbidden());

        for (String ruta : new String[]{"/api/beneficiarios", "/api/beneficiarios/" + scout + "/deudas",
                "/api/atrasados", "/api/credenciales"}) {
            mvc.perform(get(ruta).session(new MockHttpSession())).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void soloElTesoreroYElAdministradorCobranYVenLasCredenciales() throws Exception {
        inscribir("99000090-5", "Scouts");
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO", "ROLE_RESPONSABLE_UNIDAD",
                "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"}) {
            MockHttpSession sesion = como(rol);
            cobrar(sesion, "Campamento", "15000", "2026-06-01", "\"todoElGrupo\": true")
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/credenciales").session(sesion)).andExpect(status().isForbidden());
        }
        Usuario dirigente = usuario("dirigente", "ROLE_ASISTENTE_UNIDAD");
        cobroService.crearPendientes();

        for (String rol : new String[]{"ROLE_TESORERO", "ROLE_ADMIN"}) {
            mvc.perform(get("/api/credenciales").session(como(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.usuarioId == %d)].estado".formatted(dirigente.getId())).value("PENDIENTE"))
                    .andExpect(jsonPath("$[?(@.usuarioId == %d)].vence".formatted(dirigente.getId())).value("2027-01-31"));
        }
        // En febrero sigue a la vista la temporada recién terminada, ya vencida
        reloj.fijar("2027-02-10");
        mvc.perform(get("/api/credenciales").session(como("ROLE_TESORERO")))
                .andExpect(jsonPath("$[?(@.usuarioId == %d)].estado".formatted(dirigente.getId())).value("VENCIDA"));
    }

    @Test
    void quienEsDirigenteYApoderadoVeSegunElRolElegido() throws Exception {
        long propio = inscribir("99000090-5", "Lobatos");
        long deSuUnidad = inscribir("99000091-3", "Scouts", "900000032");
        Usuario persona = cuenta(APODERADO);
        persona.setUnidad(unidadRepo.findByNombre("Scouts").orElseThrow());
        persona.getRoles().add(roleRepo.findByNombre("ROLE_RESPONSABLE_UNIDAD").orElseThrow());
        MockHttpSession sesion = entrar(persona, APODERADO);

        cambiarRol(sesion, "ROLE_APODERADO").andExpect(status().isOk());
        assertThat(ids(sesion, "/api/beneficiarios", "id")).containsExactly(propio);
        ver(sesion, deSuUnidad).andExpect(status().isForbidden());

        cambiarRol(sesion, "ROLE_RESPONSABLE_UNIDAD").andExpect(status().isOk());
        assertThat(ids(sesion, "/api/beneficiarios", "id")).containsExactly(deSuUnidad);
        ver(sesion, propio).andExpect(status().isForbidden());
    }

    @Test
    void elSegundoApoderadoVeLoMismoYAlQuitarloDejaDeVer() throws Exception {
        long id = inscribir("99000090-5", "Scouts");
        apoderadoService.agregar(id, new ApoderadoRequest("Apoderado Prueba", null, "900000032"), admin.getId(), "ROLE_ADMIN");
        Usuario segundo = cuenta("900000032");
        MockHttpSession uno = entrar(cuenta(APODERADO), APODERADO);
        MockHttpSession dos = entrar(segundo, "900000032");
        pagar(como("ROLE_TESORERO"), id, deuda(id, "Cuota mensual")).andExpect(status().isCreated());

        String visto = texto(ver(uno, id));
        assertThat(texto(ver(dos, id))).isEqualTo(visto);
        assertThat(visto).contains("\"estado\":\"PAGADO\"", "\"fechaPago\":\"2026-05-10T12:00:00\"");
        assertThat(texto(mvc.perform(get("/api/beneficiarios").session(dos))))
                .isEqualTo(texto(mvc.perform(get("/api/beneficiarios").session(uno))));

        apoderadoService.quitar(id, segundo.getId(), admin.getId(), "ROLE_ADMIN");

        assertThat(ids(dos, "/api/beneficiarios", "id")).isEmpty();
        ver(dos, id).andExpect(status().isForbidden());
        assertThat(usuarioRepo.findById(segundo.getId()).orElseThrow().isActivo()).isTrue();
        assertThat(ids(uno, "/api/beneficiarios", "id")).containsExactly(id);
    }

    @Test
    void ningunaRespuestaTraeDatosPrivadosNiQuienPago() throws Exception {
        long id = inscribir("99000090-5", "Scouts");
        Usuario tesorero = usuario("tesoreraoculta", "ROLE_TESORERO");
        MockHttpSession sesion = entrar(tesorero, tesorero.getEmail());
        pagar(sesion, id, deuda(id, "Cuota mensual")).andExpect(status().isCreated());
        usuario("dirigente", "ROLE_ASISTENTE_UNIDAD");
        cobroService.crearPendientes();
        reloj.fijar("2027-02-10");

        String apoderado = texto(mvc.perform(get("/api/beneficiarios").session(entrar(cuenta(APODERADO), APODERADO))))
                + texto(ver(entrar(cuenta(APODERADO), APODERADO), id));
        assertThat(apoderado).doesNotContain("tesoreraoculta", "registrad", "anulad", "medio");
        String todo = apoderado
                + texto(mvc.perform(get("/api/beneficiarios").session(sesion)))
                + texto(mvc.perform(get("/api/atrasados").session(sesion)))
                + texto(mvc.perform(get("/api/credenciales").session(sesion)));
        assertThat(todo).doesNotContain("99000090", "@prueba", APODERADO, "rut", "correo", "email", "telefono",
                "direccion", "fechaNacimiento");
    }

    @Test
    void laCuotaSeAtrasaDesdeElDia16YLaCredencialVencidaNoEsAtraso() throws Exception {
        long poco = inscribir("99000090-5", "Scouts");
        long mucho = inscribir("99000091-3", "Lobatos", "900000032");
        cobrar(como("ROLE_TESORERO"), "Campamento", "15000", "2026-05-15", "\"unidadId\": " + unidad("Lobatos"))
                .andExpect(status().isCreated());
        beneficiarioRepo.findById(mucho).orElseThrow().setActivo(false);
        Usuario dirigente = usuario("dirigente", "ROLE_ASISTENTE_UNIDAD");
        cobroService.crearPendientes();
        MockHttpSession sesion = como("ROLE_RESPONSABLE_GRUPO");

        reloj.fijar("2026-05-15");
        assertThat(ids(sesion, "/api/atrasados", "beneficiarioId")).isEmpty();
        ver(sesion, poco).andExpect(jsonPath("$[?(@.atrasada == true)]").isEmpty());

        reloj.fijar("2026-05-16");
        mvc.perform(get("/api/atrasados").session(sesion))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].beneficiarioId").value(mucho))
                .andExpect(jsonPath("$[0].unidad").value("Lobatos"))
                .andExpect(jsonPath("$[0].total").value(22000.0))
                .andExpect(jsonPath("$[0].deudas.length()").value(2))
                .andExpect(jsonPath("$[1].total").value(7000.0))
                .andExpect(jsonPath("$[1].deudas[0].motivo").value("Cuota mensual"))
                .andExpect(jsonPath("$[1].deudas[0].vence").value("2026-05-15"));
        ver(sesion, poco).andExpect(jsonPath("$[?(@.atrasada == true)].mes").value("2026-05"))
                .andExpect(jsonPath("$[?(@.atrasada == false)].motivo").value("Credencial"));

        // La credencial sin pagar vence el 1 de febrero: no es un atraso ni suma
        reloj.fijar("2027-02-01");
        assertThat(ids(sesion, "/api/atrasados", "beneficiarioId")).containsExactlyInAnyOrder(poco, mucho);
        mvc.perform(get("/api/atrasados").session(sesion))
                .andExpect(jsonPath("$[*].deudas[?(@.tipo == 'REGISTRO')]").isEmpty());
        mvc.perform(get("/api/beneficiarios").session(sesion))
                .andExpect(jsonPath("$[?(@.id == %d)].deudaPendiente".formatted(mucho)).value(22000.0))
                .andExpect(jsonPath("$[?(@.id == %d)].credencialPagada".formatted(mucho)).value(false));
        ver(sesion, poco)
                .andExpect(jsonPath("$[?(@.motivo == 'Credencial')].estado").value("VENCIDA"))
                .andExpect(jsonPath("$[?(@.motivo == 'Credencial')].atrasada").value(false));
        mvc.perform(get("/api/mis-deudas").session(entrar(dirigente, dirigente.getEmail())))
                .andExpect(jsonPath("$[0].estado").value("VENCIDA"))
                .andExpect(jsonPath("$[0].atrasada").value(false));
    }

    @Test
    void lasUnidadesSalenEnElOrdenDelGrupo() throws Exception {
        for (String rol : TODOS) {
            mvc.perform(get("/api/unidades").session(como(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].nombre").value(contains(
                            "Golondrinas", "Lobatos", "Guías", "Scouts", "Pioneros", "Caminantes")))
                    .andExpect(jsonPath("$[0].id").value(unidad("Golondrinas")));
        }
        mvc.perform(get("/api/unidades").session(new MockHttpSession())).andExpect(status().isUnauthorized());
    }

    @Test
    void elDetalleDelBeneficiarioSigueElAlcanceDeCadaRol() throws Exception {
        long scout = inscribir("99000090-5", "Scouts");
        long lobato = inscribir("99000091-3", "Lobatos", "900000032");
        List<MockHttpSession> conDatos = List.of(como("ROLE_ADMIN"), como("ROLE_RESPONSABLE_GRUPO"),
                como("ROLE_ASISTENTE_GRUPO"), comoDirigente("ROLE_RESPONSABLE_UNIDAD", "Scouts"),
                comoDirigente("ROLE_ASISTENTE_UNIDAD", "Scouts"), entrar(cuenta(APODERADO), APODERADO));
        for (MockHttpSession sesion : conDatos) {
            detalle(sesion, scout).andExpect(status().isOk())
                    .andExpect(jsonPath("$.nombre").value("Niño Completo"))
                    .andExpect(jsonPath("$.unidad.id").value(unidad("Scouts")))
                    .andExpect(jsonPath("$.unidad.nombre").value("Scouts"))
                    .andExpect(jsonPath("$.activo").value(true))
                    .andExpect(jsonPath("$.credencialPagada").value(false))
                    .andExpect(jsonPath("$.rut").value("99000090-5"))
                    .andExpect(jsonPath("$.fechaNacimiento").value("2015-03-02"))
                    .andExpect(jsonPath("$.apoderados.length()").value(1))
                    .andExpect(jsonPath("$.apoderados[0].nombre").value("Apoderado Prueba"));
            assertThat(texto(detalle(sesion, scout))).doesNotContain(APODERADO, "@", "correo", "email", "telefono");
        }

        MockHttpSession tesorero = como("ROLE_TESORERO");
        pagar(tesorero, scout, deudas(scout).stream().filter(d -> d.getTipo() == Deuda.TipoDeuda.REGISTRO)
                .findFirst().orElseThrow().getId()).andExpect(status().isCreated());
        detalle(tesorero, scout).andExpect(status().isOk())
                .andExpect(jsonPath("$.credencialPagada").value(true))
                .andExpect(jsonPath("$.rut").value(nullValue()))
                .andExpect(jsonPath("$.fechaNacimiento").value(nullValue()))
                .andExpect(jsonPath("$.direccion").value(nullValue()))
                .andExpect(jsonPath("$.apoderados[0].nombre").value("Apoderado Prueba"));
        assertThat(texto(detalle(tesorero, scout))).doesNotContain("99000090", APODERADO);

        // Cambiando el id: igual para uno ajeno que para uno que no existe
        for (MockHttpSession sesion : conDatos.subList(3, 6)) {
            for (long otro : new long[]{lobato, -1}) {
                detalle(sesion, otro).andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.detail").value("No tienes permiso sobre este beneficiario"));
            }
        }
        for (MockHttpSession sesion : List.of(conDatos.get(0), conDatos.get(1), tesorero)) {
            detalle(sesion, lobato).andExpect(status().isOk());
            detalle(sesion, -1).andExpect(status().isNotFound());
        }
        detalle(new MockHttpSession(), scout).andExpect(status().isUnauthorized());
    }

    private ResultActions detalle(MockHttpSession sesion, long id) throws Exception {
        return mvc.perform(get("/api/beneficiarios/" + id).session(sesion));
    }

    @Test
    void lasListasHacenLasMismasConsultasConMasFilas() throws Exception {
        MockHttpSession sesion = como("ROLE_TESORERO");
        long id = inscribir("99000090-5", "Scouts");
        pagar(sesion, id, deuda(id, "Cuota mensual")).andExpect(status().isCreated());
        usuario("uno", "ROLE_ASISTENTE_UNIDAD");
        cobroService.crearPendientes();
        reloj.fijar("2027-02-10");
        String[] rutas = {"/api/beneficiarios", "/api/beneficiarios/" + id + "/deudas", "/api/atrasados",
                "/api/credenciales", "/api/pagos"};
        long[] antes = new long[rutas.length];
        for (int i = 0; i < rutas.length; i++) {
            antes[i] = consultas(sesion, rutas[i]);
        }

        reloj.fijar("2026-05-10");
        for (String rut : new String[]{"99000091-3", "99000092-1"}) {
            long otro = inscribir(rut, "Lobatos", "9000000" + rut.substring(6, 8));
            pagar(sesion, otro, deuda(otro, "Cuota mensual")).andExpect(status().isCreated());
        }
        usuario("dos", "ROLE_RESPONSABLE_UNIDAD");
        cobroService.crearPendientes();
        reloj.fijar("2027-02-10");

        for (int i = 0; i < rutas.length; i++) {
            assertThat(consultas(sesion, rutas[i])).as(rutas[i]).isEqualTo(antes[i]);
        }
    }

    private long consultas(MockHttpSession sesion, String ruta) throws Exception {
        // Sin nada en memoria, para que un N+1 no quede escondido
        entityManager.flush();
        entityManager.clear();
        Statistics estadisticas = fabrica.unwrap(SessionFactory.class).getStatistics();
        estadisticas.setStatisticsEnabled(true);
        estadisticas.clear();
        mvc.perform(get(ruta).session(sesion)).andExpect(status().isOk());
        long total = estadisticas.getPrepareStatementCount();
        estadisticas.setStatisticsEnabled(false);
        assertThat(total).isPositive();
        return total;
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

    // La cuenta que dejó la inscripción, con contraseña para poder entrar
    private Usuario cuenta(String telefono) {
        Usuario u = usuarioRepo.findByTelefono("+56" + telefono).orElseThrow();
        u.setContrasena(encoder.encode(CLAVE));
        return u;
    }

    private MockHttpSession como(String rol) throws Exception {
        Usuario u = usuarioRepo.findByEmail(rol.toLowerCase() + "@prueba.invalid")
                .orElseGet(() -> usuario(rol.toLowerCase(), rol));
        return entrar(u, u.getEmail());
    }

    private MockHttpSession comoDirigente(String rol, String unidad) throws Exception {
        Usuario u = usuario(unidad.toLowerCase() + rol.toLowerCase(), rol);
        u.setUnidad(unidadRepo.findByNombre(unidad).orElseThrow());
        return entrar(u, u.getEmail());
    }

    private MockHttpSession entrar(Usuario usuario, String con) throws Exception {
        Completar.alEntrar(usuarioRepo, beneficiarioRepo, con);
        return (MockHttpSession) enviar(new MockHttpSession(), "/api/sesion",
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(con, CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private ResultActions cambiarRol(MockHttpSession sesion, String rol) throws Exception {
        return mvc.perform(put("/api/sesion/rol").session(sesion).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"rol\": \"%s\"}".formatted(rol)));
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

    private String texto(ResultActions respuesta) throws Exception {
        return respuesta.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private List<Long> ids(MockHttpSession sesion, String ruta, String campo) throws Exception {
        List<Object> valores = com.jayway.jsonpath.JsonPath.read(
                texto(mvc.perform(get(ruta).session(sesion))), "$[*]." + campo);
        return valores.stream().map(v -> v == null ? null : ((Number) v).longValue()).toList();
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
