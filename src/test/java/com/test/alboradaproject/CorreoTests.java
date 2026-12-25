package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.CorreoService;
import com.test.alboradaproject.services.RegistroService;
import com.jayway.jsonpath.JsonPath;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sin transacción de prueba: cada petición guarda de verdad, como en el servidor
@SpringBootTest(properties = "spring.mail.host=correo.invalid")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class CorreoTests {

    private static final String CLAVE = "clave-de-prueba";
    private static final String NINO = "Niño Del Correo";

    @Autowired
    private MockMvc mvc;

    // El envío es simulado: send nunca llega a un servidor
    @MockitoSpyBean
    private JavaMailSenderImpl correo;

    @MockitoSpyBean
    private RegistroService registroService;

    @Autowired
    private CorreoService correoService;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private EnlaceAccesoRepository enlaceRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private PlatformTransactionManager transacciones;

    private MockHttpSession admin;

    @BeforeEach
    void preparar() throws Exception {
        doNothing().when(correo).send(any(MimeMessage.class));
        usuario("correo-admin", "correo-admin@prueba.invalid", "ROLE_ADMIN");
        admin = entrar("correo-admin@prueba.invalid");
    }

    @AfterEach
    void borrar() {
        new TransactionTemplate(transacciones).executeWithoutResult(t -> {
            List<Usuario> mios = usuarioRepo.findAll().stream()
                    .filter(u -> u.getEmail() != null && u.getEmail().startsWith("correo-")
                            || "+56900000066".equals(u.getTelefono())).toList();
            beneficiarioRepo.findAll().stream().filter(b -> b.getNombre().equals(NINO)).forEach(b -> {
                deudaRepo.deleteAll(deudaRepo.findByBeneficiarioId(b.getId()));
                beneficiarioRepo.delete(b);
            });
            List<Long> ids = mios.stream().map(Usuario::getId).toList();
            registroRepo.deleteAll(registroRepo.findAll().stream()
                    .filter(r -> r.getUsuario() != null && ids.contains(r.getUsuario().getId())).toList());
            enlaceRepo.deleteAll(enlaceRepo.findAll().stream()
                    .filter(e -> ids.contains(e.getUsuario().getId())).toList());
            usuarioRepo.deleteAll(mios);
        });
    }

    @Test
    void elEnlaceDelAdministradorSaleDespuesDeGuardarse() throws Exception {
        Long id = usuario("Rosa\r\nBcc: otro@prueba.invalid", "correo-rosa@prueba.invalid", "ROLE_APODERADO");
        doAnswer(envio -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(enlaceRepo.findAll()).anyMatch(e -> e.getUsuario().getId().equals(id) && !e.isUsado());
            return null;
        }).when(correo).send(any(MimeMessage.class));

        String respuesta = pedir(admin, post("/api/usuarios/" + id + "/enlace"), "", HttpStatus.OK);

        assertThat(JsonPath.<String>read(respuesta, "$.correo")).isEqualTo("ENVIADO");
        MimeMessage mensaje = enviado();
        assertThat(mensaje.getRecipients(Message.RecipientType.TO))
                .containsExactly(new InternetAddress("correo-rosa@prueba.invalid"));
        assertThat(mensaje.getAllRecipients()).hasSize(1);
        mensaje.saveChanges();
        assertThat(mensaje.getHeader("Bcc")).isNull();
        InternetAddress de = (InternetAddress) mensaje.getFrom()[0];
        assertThat(de.getAddress()).isEqualTo("noresponder@ggsalborada.cl");
        assertThat(de.getPersonal()).isEqualTo("Guías y Scouts Alborada");
        assertThat(mensaje.getSubject()).isEqualTo("Crea tu contraseña de Alborada");
        assertThat(mensaje.getContentType()).containsIgnoringCase("text/plain").containsIgnoringCase("UTF-8");
        assertThat((String) mensaje.getContent()).contains("Hola Rosa Bcc: otro@prueba.invalid:",
                JsonPath.<String>read(respuesta, "$.enlace"));
    }

    @Test
    void inscribirYAgregarAlSegundoApoderadoTambienEnvian() throws Exception {
        String inscrito = pedir(admin, post("/api/beneficiarios/inscribir"), inscripcion("correo-mama@prueba.invalid"),
                HttpStatus.CREATED);
        assertThat(JsonPath.<String>read(inscrito, "$.apoderado.correo")).isEqualTo("ENVIADO");
        assertThat((String) enviado().getContent()).contains(JsonPath.<String>read(inscrito, "$.apoderado.enlace"));

        clearInvocations(correo);
        long id = ((Number) JsonPath.read(inscrito, "$.id")).longValue();
        String segundo = pedir(admin, post("/api/beneficiarios/" + id + "/apoderados"),
                "{\"nombre\": \"Papá\", \"correo\": \"correo-papa@prueba.invalid\"}", HttpStatus.CREATED);
        assertThat(JsonPath.<String>read(segundo, "$.correo")).isEqualTo("ENVIADO");
        assertThat(enviado().getAllRecipients()).containsExactly(new InternetAddress("correo-papa@prueba.invalid"));
    }

    @Test
    void siElEnvioFallaTodoQuedaGuardadoYElEnlaceSirve(CapturedOutput salida) throws Exception {
        doThrow(new MailSendException("fallo con correo-mama@prueba.invalid"))
                .when(correo).send(any(MimeMessage.class));

        String inscrito = pedir(admin, post("/api/beneficiarios/inscribir"), inscripcion("correo-mama@prueba.invalid"),
                HttpStatus.CREATED);

        assertThat(JsonPath.<String>read(inscrito, "$.apoderado.correo")).isEqualTo("FALLO");
        assertThat(beneficiarioRepo.findAll().stream().anyMatch(b -> b.getNombre().equals(NINO))).isTrue();
        String enlace = JsonPath.read(inscrito, "$.apoderado.enlace");
        pedir(new MockHttpSession(), post("/api/contrasena"), "{\"codigo\": \"%s\", \"contrasena\": \"%s\"}"
                .formatted(enlace.substring(enlace.indexOf('=') + 1), CLAVE), HttpStatus.NO_CONTENT);
        assertThat(salida.getAll()).contains("cuenta " + JsonPath.read(inscrito, "$.apoderado.id")
                + ": MailSendException").doesNotContain("fallo con", enlace);
    }

    @Test
    void sinCorreoOSinServidorNoSeEnviaNada() throws Exception {
        Long sinCorreo = usuario("Telma", null, "ROLE_APODERADO");
        String respuesta = pedir(admin, post("/api/usuarios/" + sinCorreo + "/enlace"), "", HttpStatus.OK);
        assertThat(JsonPath.<Object>read(respuesta, "$.correo")).isNull();

        Long conCorreo = usuario("Rosa", "correo-rosa@prueba.invalid", "ROLE_APODERADO");
        Object servidor = ReflectionTestUtils.getField(correoService, "servidor");
        ReflectionTestUtils.setField(correoService, "servidor", "");
        try {
            respuesta = pedir(admin, post("/api/usuarios/" + conCorreo + "/enlace"), "", HttpStatus.OK);
        } finally {
            ReflectionTestUtils.setField(correoService, "servidor", servidor);
        }
        assertThat(JsonPath.<Object>read(respuesta, "$.correo")).isNull();
        verify(correo, never()).send(any(MimeMessage.class));
    }

    @Test
    void siLaTransaccionSeDeshaceNoSaleNingunCorreo() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT)).when(registroService)
                .registrar(any(), any(), eq("GENERAR_ENLACE"), any());

        pedir(admin, post("/api/beneficiarios/inscribir"), inscripcion("correo-mama@prueba.invalid"),
                HttpStatus.CONFLICT);

        assertThat(beneficiarioRepo.findAll().stream().anyMatch(b -> b.getNombre().equals(NINO))).isFalse();
        verify(correo, never()).send(any(MimeMessage.class));
    }

    @Test
    void quienNoPuedeCrearEnlacesNoProvocaUnEnvio() throws Exception {
        Long rosa = usuario("Rosa", "correo-rosa@prueba.invalid", "ROLE_APODERADO");
        usuario("jefa", "correo-jefa@prueba.invalid", "ROLE_RESPONSABLE_GRUPO");
        MockHttpSession jefa = entrar("correo-jefa@prueba.invalid");

        pedir(jefa, post("/api/usuarios/" + rosa + "/enlace"), "", HttpStatus.FORBIDDEN);
        pedir(jefa, post("/api/beneficiarios/999999/apoderados"),
                "{\"nombre\": \"Papá\", \"correo\": \"correo-papa@prueba.invalid\"}", HttpStatus.FORBIDDEN);

        verify(correo, never()).send(any(MimeMessage.class));
    }

    @Test
    void laConexionExigeCifradoYNoEsperaMasDeCincoSegundos() {
        assertThat(correo.getJavaMailProperties())
                .containsEntry("mail.smtp.starttls.required", "true")
                .containsEntry("mail.smtp.ssl.checkserveridentity", "true")
                .containsEntry("mail.smtp.connectiontimeout", "5000")
                .containsEntry("mail.smtp.timeout", "5000")
                .containsEntry("mail.smtp.writetimeout", "5000");
    }

    private MimeMessage enviado() {
        ArgumentCaptor<MimeMessage> mensaje = ArgumentCaptor.forClass(MimeMessage.class);
        verify(correo).send(mensaje.capture());
        return mensaje.getValue();
    }

    private String inscripcion(String correoApoderado) {
        return ("{\"nombre\": \"%s\", \"unidadId\": %d,"
                + " \"apoderado\": {\"nombre\": \"Mamá Ficticia\", \"correo\": \"%s\"}}")
                .formatted(NINO, unidadRepo.findByNombre("Scouts").orElseThrow().getId(), correoApoderado);
    }

    private String pedir(MockHttpSession sesion, MockHttpServletRequestBuilder pedido, String cuerpo,
                         HttpStatus esperado) throws Exception {
        return mvc.perform(pedido.session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is(esperado.value()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Long usuario(String nombre, String email, String rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(email);
        u.setTelefono(email == null ? "+56900000066" : null);
        u.setContrasena(encoder.encode(CLAVE));
        u.getRoles().add(roleRepo.findByNombre(rol).orElseThrow());
        return usuarioRepo.save(u).getId();
    }

    private MockHttpSession entrar(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/sesion").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(email, CLAVE)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }
}
