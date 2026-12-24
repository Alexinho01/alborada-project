package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
class CobroTests {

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

    @BeforeEach
    void crearAdmin() {
        admin = usuario("jefatura", "ROLE_ADMIN");
    }

    @AfterEach
    void soltarElReloj() {
        reloj.soltar();
    }

    @Test
    void enFebreroTambienHayCuota() {
        long id = inscribir("2027-01-10", "99000060-3");

        crearEl("2027-02-01");

        assertThat(cuotas(id)).extracting(Deuda::getMesRef, Deuda::getVence, d -> d.getMonto().intValue())
                .contains(tuple("2027-02", LocalDate.parse("2027-02-15"), 7000));
    }

    @Test
    void hastaEl15SeCobraElMesYDesdeEl16ElSiguiente() {
        long quince = inscribir("2026-05-15", "99000060-3");
        long dieciseis = inscribir("2026-05-16", "99000061-1");
        long diciembre = inscribir("2026-12-16", "99000062-K");

        assertThat(cuotas(quince)).extracting(Deuda::getMesRef).containsExactly("2026-05");
        assertThat(cuotas(dieciseis)).extracting(Deuda::getMesRef).containsExactly("2026-06");
        assertThat(cuotas(diciembre)).extracting(Deuda::getMesRef).containsExactly("2027-01");
    }

    @Test
    void laCredencialSeCobraEntreAbrilYEnero() {
        long abril = inscribir("2026-04-01", "99000060-3");
        long enero = inscribir("2027-01-31", "99000061-1");
        long febrero = inscribir("2027-02-01", "99000062-K");
        long marzo = inscribir("2027-03-31", "99000063-8");

        for (long id : new long[]{abril, enero}) {
            assertThat(credenciales(id))
                    .extracting(Deuda::getMesRef, Deuda::getVence, d -> d.getMonto().intValue())
                    .containsExactly(tuple("2026-04", LocalDate.parse("2027-01-31"), 14500));
        }
        assertThat(credenciales(febrero)).isEmpty();
        assertThat(credenciales(marzo)).isEmpty();

        crearEl("2027-04-01");
        assertThat(credenciales(febrero)).extracting(Deuda::getMesRef).containsExactly("2027-04");
    }

    @Test
    void unValorNuevoRigeDesdeSuMesYNoCambiaLoCreado() throws Exception {
        long id = inscribir("2027-01-10", "99000060-3");
        reloj.fijar("2027-01-20");
        guardar(entrar(admin), "CUOTA_MENSUAL", "8000", "2027-04").andExpect(status().isOk());

        crearEl("2027-04-01");

        assertThat(cuotas(id)).extracting(Deuda::getMesRef, d -> d.getMonto().intValue()).containsExactlyInAnyOrder(
                tuple("2027-01", 7000), tuple("2027-02", 7000), tuple("2027-03", 7000), tuple("2027-04", 8000));
    }

    @Test
    void trasMesesApagadaCreaLosQueFaltanYRepetirNoDuplica() {
        long id = inscribir("2026-05-10", "99000060-3");

        crearEl("2026-08-20");
        crearEl("2026-08-20");

        assertThat(cuotas(id)).extracting(Deuda::getMesRef)
                .containsExactlyInAnyOrder("2026-05", "2026-06", "2026-07", "2026-08");
        assertThat(credenciales(id)).hasSize(1);
        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().equals("CREAR_COBROS"))
                .extracting(RegistroCambio::getUsuario, RegistroCambio::getDetalle)
                .containsExactly(tuple(null, "3 cuotas, 0 credenciales"));
    }

    @Test
    void losInactivosNoRecibenYCadaDirigenteRecibeUnaSola() {
        long id = inscribir("2027-02-10", "99000060-3");
        beneficiarioRepo.findById(id).orElseThrow().setActivo(false);
        Usuario dosRoles = usuario("dos", "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_GRUPO");
        Usuario inactivo = usuario("inactivo", "ROLE_ASISTENTE_UNIDAD");
        inactivo.setActivo(false);
        Usuario tesorero = usuario("tesorero", "ROLE_TESORERO");
        Usuario apoderado = usuario("apoderado", "ROLE_APODERADO");

        crearEl("2027-04-01");
        crearEl("2027-04-02");

        assertThat(cuotas(id)).extracting(Deuda::getMesRef).containsExactly("2027-02");
        assertThat(credenciales(id)).isEmpty();
        assertThat(deudasDe(dosRoles)).extracting(Deuda::getMesRef).containsExactly("2027-04");
        for (Usuario u : new Usuario[]{inactivo, tesorero, apoderado, admin}) {
            assertThat(deudasDe(u)).isEmpty();
        }
    }

    @Test
    void soloElTesoreroYElAdministradorEntran() throws Exception {
        reloj.fijar("2026-05-10");
        Usuario otro = usuario("otro", "ROLE_APODERADO");
        for (String rol : new String[]{"ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
                "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO"}) {
            MockHttpSession sesion = entrar(usuario(rol.toLowerCase(), rol));
            mvc.perform(get("/api/valores").session(sesion)).andExpect(rol.equals("ROLE_RESPONSABLE_GRUPO")
                    ? status().isOk() : status().isForbidden());
            guardar(sesion, "CUOTA_MENSUAL", "8000", "2027-04").andExpect(status().isForbidden());
            credencial(sesion, otro.getId()).andExpect(status().isForbidden());
        }
        MockHttpSession tesorero = entrar(usuario("tesorero", "ROLE_TESORERO"));
        mvc.perform(get("/api/valores").session(tesorero)).andExpect(status().isOk());
        guardar(tesorero, "CUOTA_MENSUAL", "8000", "2027-04").andExpect(status().isOk());
        credencial(tesorero, otro.getId()).andExpect(status().isCreated());
        mvc.perform(get("/api/valores").session(new MockHttpSession())).andExpect(status().isUnauthorized());
    }

    @Test
    void elValorSeValidaSeCorrigeYQuedaAnotado() throws Exception {
        reloj.fijar("2026-05-10");
        MockHttpSession sesion = entrar(admin);
        String[][] malos = {
                {"CUOTA_MENSUAL", "0", "2027-04"}, {"CUOTA_MENSUAL", "-1", "2027-04"},
                {"CUOTA_MENSUAL", "7000.5", "2027-04"}, {"CUOTA_MENSUAL", "100000000", "2027-04"},
                {"CUOTA_MENSUAL", "8000", "2026-05"}, {"CUOTA_MENSUAL", "8000", "2025-12"},
                {"CUOTA_MENSUAL", "8000", "2027-13"}, {"CUOTA_MENSUAL", "8000", "abril"},
                {"BENEFICIOS", "8000", "2027-04"}, {"OTRO", "8000", "2027-04"}};
        for (String[] malo : malos) {
            guardar(sesion, malo[0], malo[1], malo[2]).andExpect(status().isBadRequest());
        }

        guardar(sesion, "CUOTA_MENSUAL", "8000", "2027-04").andExpect(status().isOk());
        guardar(sesion, "CUOTA_MENSUAL", "8500", "2027-04").andExpect(status().isOk());

        mvc.perform(get("/api/valores").session(sesion))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].desde").value("2027-04-01"))
                .andExpect(jsonPath("$[0].monto").value(8500.0))
                .andExpect(jsonPath("$[2].desde").value("2026-01-01"));
        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().equals("CAMBIAR_VALOR"))
                .extracting(RegistroCambio::getDetalle)
                .containsExactlyInAnyOrder("CUOTA_MENSUAL desde 2027-04: 7000 a 8000, 0 cuotas pendientes cambiadas",
                        "CUOTA_MENSUAL desde 2027-04: 8000 a 8500, 0 cuotas pendientes cambiadas");
    }

    @Test
    void laCredencialSoloCambiaDeValorEnAbril() throws Exception {
        reloj.fijar("2027-08-10");
        MockHttpSession sesion = entrar(admin);

        guardar(sesion, "REGISTRO", "16000", "2027-09").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La credencial cambia de valor en abril"));
        guardar(sesion, "REGISTRO", "16000", "2028-04").andExpect(status().isOk());
    }

    @Test
    void elRegistroDeCambiosUsaLaHoraDeChile() throws Exception {
        reloj.fijar("2026-05-10");
        entrar(admin);

        assertThat(registroRepo.findAll()).filteredOn(r -> r.getAccion().equals("ENTRAR"))
                .extracting(RegistroCambio::getFecha)
                .containsExactly(LocalDateTime.parse("2026-05-10T12:00"));
    }

    @Test
    void laCredencialSeAgregaAManoUnaVezPorTemporada() throws Exception {
        MockHttpSession sesion = entrar(admin);
        Usuario apoderado = usuario("apoderado", "ROLE_APODERADO");
        reloj.fijar("2027-03-10");
        credencial(sesion, apoderado.getId()).andExpect(status().isConflict());

        reloj.fijar("2027-04-10");
        credencial(sesion, apoderado.getId()).andExpect(status().isCreated());
        credencial(sesion, apoderado.getId()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya tiene la credencial de esta temporada"));
        credencial(sesion, -1L).andExpect(status().isNotFound());
        apoderado.setActivo(false);
        credencial(sesion, apoderado.getId()).andExpect(status().isConflict());

        assertThat(deudasDe(apoderado)).extracting(Deuda::getMesRef).containsExactly("2027-04");
        assertThat(registroRepo.findAll())
                .filteredOn(r -> r.getAccion().equals("AGREGAR_CREDENCIAL"))
                .extracting(RegistroCambio::getDetalle)
                .containsExactly("usuario " + apoderado.getId() + ", temporada 2027");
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

    private List<Deuda> cuotas(long beneficiarioId) {
        return deudas(beneficiarioId, TipoDeuda.CUOTA_MENSUAL);
    }

    private List<Deuda> credenciales(long beneficiarioId) {
        return deudas(beneficiarioId, TipoDeuda.REGISTRO);
    }

    private List<Deuda> deudas(long beneficiarioId, TipoDeuda tipo) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario() != null && d.getBeneficiario().getId() == beneficiarioId)
                .filter(d -> d.getTipo() == tipo)
                .toList();
    }

    private List<Deuda> deudasDe(Usuario usuario) {
        return deudaRepo.findAll().stream()
                .filter(d -> d.getUsuario() != null && d.getUsuario().getId().equals(usuario.getId()))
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

    private MockHttpSession entrar(Usuario usuario) throws Exception {
        return (MockHttpSession) enviar(new MockHttpSession(), "/api/sesion",
                "{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(usuario.getEmail(), CLAVE))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private ResultActions guardar(MockHttpSession sesion, String tipo, String monto, String mes) throws Exception {
        return enviar(sesion, "/api/valores",
                "{\"tipo\": \"%s\", \"monto\": %s, \"mes\": \"%s\"}".formatted(tipo, monto, mes));
    }

    private ResultActions credencial(MockHttpSession sesion, Long usuarioId) throws Exception {
        return enviar(sesion, "/api/credenciales", "{\"usuarioId\": %d}".formatted(usuarioId));
    }
}
