package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.UsuarioRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.EnlaceService;
import com.test.alboradaproject.services.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

// Sin @Transactional: hacen falta transacciones reales. Se limpia al final.
@SpringBootTest
class ConcurrenciaTests {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private EnlaceService enlaceService;

    @MockitoSpyBean
    private UsuarioRepository usuarioRepo;

    @MockitoSpyBean
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private EnlaceAccesoRepository enlaceRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private PlatformTransactionManager transacciones;

    private Usuario usuario;

    @BeforeEach
    void crearUsuario() {
        usuario = new Usuario();
        usuario.setNombre("Prueba");
        usuario.setEmail("simultaneo@prueba.invalid");
        usuario.setContrasena("anterior");
        usuario.getRoles().add(roleRepo.findByNombre("ROLE_APODERADO").orElseThrow());
        usuarioRepo.save(usuario);
    }

    @AfterEach
    void borrar() {
        new TransactionTemplate(transacciones).executeWithoutResult(t -> {
            var hijos = beneficiarioRepo.findAll().stream()
                    .filter(b -> b.getApoderado().getId().equals(usuario.getId())).toList();
            deudaRepo.deleteAll(deudaRepo.findAll().stream()
                    .filter(d -> hijos.contains(d.getBeneficiario())).toList());
            beneficiarioRepo.deleteAll(hijos);
            registroRepo.deleteAll(registroRepo.findAll().stream()
                    .filter(r -> r.getUsuario() != null && r.getUsuario().getId().equals(usuario.getId())).toList());
            enlaceRepo.deleteAll(enlaceRepo.findAll().stream()
                    .filter(e -> e.getUsuario().getId().equals(usuario.getId())).toList());
            usuarioRepo.deleteAll(usuarioRepo.findAll().stream()
                    .filter(u -> "+56900000077".equals(u.getTelefono())).toList());
            usuarioRepo.deleteById(usuario.getId());
        });
    }

    @Test
    void unCambioSimultaneoNoReponeLaContrasenaAnterior() {
        TransactionTemplate una = new TransactionTemplate(transacciones);
        TransactionTemplate otra = new TransactionTemplate(transacciones);
        otra.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        una.executeWithoutResult(a -> {
            Usuario leido = usuarioRepo.findById(usuario.getId()).orElseThrow();
            otra.executeWithoutResult(b ->
                    usuarioRepo.findById(usuario.getId()).orElseThrow().setContrasena("nueva"));
            leido.setUltimoRol("ROLE_APODERADO");
        });

        Usuario guardado = usuarioRepo.findById(usuario.getId()).orElseThrow();
        assertThat(guardado.getContrasena()).isEqualTo("nueva");
        assertThat(guardado.getUltimoRol()).isEqualTo("ROLE_APODERADO");
    }

    @Test
    void dosInscripcionesSimultaneasConElMismoRutDanUnaYUnConflicto() throws Exception {
        // Ambas creen que el RUT está libre, así decide la restricción de la base
        CyclicBarrier juntas = new CyclicBarrier(2);
        doAnswer(llamada -> {
            juntas.await(10, TimeUnit.SECONDS);
            return false;
        }).when(beneficiarioRepo).existsByRut("99000010-7");
        Long unidadId = unidadRepo.findByNombre("Scouts").orElseThrow().getId();

        assertThat(aLaVez(() -> {
            beneficiarioService.inscribirNuevo(new InscripcionRequest("Niño", "99000010-7", null, null),
                    unidadId, usuario.getId(), usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    @Test
    void dosCuentasSimultaneasConElMismoTelefonoDanUnaYUnConflicto() throws Exception {
        CyclicBarrier juntas = new CyclicBarrier(2);
        doAnswer(llamada -> {
            juntas.await(10, TimeUnit.SECONDS);
            return Optional.empty();
        }).when(usuarioRepo).findByTelefono("+56900000077");

        assertThat(aLaVez(() -> {
            usuarioService.crear(new UsuarioRequest("Prueba", null, "900000077", Set.of("ROLE_APODERADO"), null),
                    usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    @Test
    void elUsoSimultaneoDeUnEnlaceTieneUnSoloGanador() throws Exception {
        String codigo = enlaceService.crear(usuario).split("codigo=")[1];
        CyclicBarrier juntas = new CyclicBarrier(2);

        assertThat(aLaVez(() -> {
            juntas.await(10, TimeUnit.SECONDS);
            enlaceService.usar(codigo);
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.BAD_REQUEST);
    }

    private List<Object> aLaVez(Callable<HttpStatus> accion) throws Exception {
        Callable<Object> intento = () -> {
            try {
                return accion.call();
            } catch (ResponseStatusException e) {
                return e.getStatusCode();
            }
        };
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var uno = hilos.submit(intento);
            var dos = hilos.submit(intento);
            return List.of(uno.get(), dos.get());
        }
    }
}
