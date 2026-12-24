package com.test.alboradaproject;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.UsuarioRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.ApoderadoService;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.CobroService;
import com.test.alboradaproject.services.RegistroService;
import com.test.alboradaproject.services.EnlaceService;
import com.test.alboradaproject.services.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.endsWith;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

// Sin @Transactional: hacen falta transacciones reales. Se limpia al final.
@SpringBootTest
class ConcurrenciaTests {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @Autowired
    private ApoderadoService apoderadoService;

    @Autowired
    private CobroService cobroService;

    @MockitoSpyBean
    private RegistroService registroService;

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
                    .filter(b -> b.getApoderados().stream().anyMatch(a -> nuevos().contains(a.getId()))).toList();
            deudaRepo.deleteAll(deudaRepo.findAll().stream()
                    .filter(d -> hijos.contains(d.getBeneficiario())).toList());
            beneficiarioRepo.deleteAll(hijos);
            registroRepo.deleteAll(registroRepo.findAll().stream()
                    .filter(r -> r.getUsuario() != null && r.getUsuario().getId().equals(usuario.getId())).toList());
            enlaceRepo.deleteAll(enlaceRepo.findAll().stream()
                    .filter(x -> nuevos().contains(x.getUsuario().getId())).toList());
            usuarioRepo.deleteAll(usuarioRepo.findAll().stream()
                    .filter(u -> "+56900000077".equals(u.getTelefono()) || "+56900000078".equals(u.getTelefono()))
                    .toList());
            usuarioRepo.deleteById(usuario.getId());
        });
    }

    // La cuenta de la prueba y las que la prueba creó
    private List<Long> nuevos() {
        return usuarioRepo.findAll().stream()
                .filter(u -> u.getId().equals(usuario.getId()) || "+56900000078".equals(u.getTelefono())
                        || "+56900000077".equals(u.getTelefono()))
                .map(Usuario::getId).toList();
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
        assertThat(aLaVez(() -> {
            beneficiarioService.inscribirNuevo(inscripcion("99000010-7", usuario.getEmail(), null),
                    usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    @Test
    void siFallaDespuesDeCrearLaCuentaNoQuedaNada() {
        beneficiarioService.inscribirNuevo(inscripcion("99000011-5", usuario.getEmail(), null),
                usuario.getId(), "ROLE_ADMIN");
        // Sin la consulta previa, el RUT repetido falla con la cuenta nueva ya creada
        doReturn(false).when(beneficiarioRepo).existsByRut("99000011-5");
        long enlaces = enlaceRepo.count();
        long deudas = deudaRepo.count();

        assertThatThrownBy(() -> beneficiarioService.inscribirNuevo(
                inscripcion("99000011-5", null, "900000078"), usuario.getId(), "ROLE_ADMIN"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Ya hay un beneficiario con ese RUT");

        assertThat(usuarioRepo.findByTelefono("+56900000078")).isEmpty();
        assertThat(enlaceRepo.count()).isEqualTo(enlaces);
        assertThat(deudaRepo.count()).isEqualTo(deudas);
    }

    @Test
    void dosInscripcionesSimultaneasConElMismoApoderadoNuevoNoCreanDosCuentas() throws Exception {
        CyclicBarrier juntas = new CyclicBarrier(2);
        doAnswer(llamada -> {
            juntas.await(10, TimeUnit.SECONDS);
            return Optional.empty();
        }).when(usuarioRepo).findConBloqueoByTelefono("+56900000078");
        AtomicInteger turno = new AtomicInteger();
        String[] ruts = {"99000012-3", "99000013-1"};

        assertThat(aLaVez(() -> {
            beneficiarioService.inscribirNuevo(inscripcion(ruts[turno.getAndIncrement()], null, "900000078"),
                    usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(usuarioRepo.findAll()).filteredOn(u -> "+56900000078".equals(u.getTelefono())).hasSize(1);
    }

    @Test
    void dosAltasSimultaneasDejanComoMaximoDosApoderados() throws Exception {
        Long id = beneficiarioService.inscribirNuevo(inscripcion("99000014-K", usuario.getEmail(), null),
                usuario.getId(), "ROLE_ADMIN").id();
        demorarElRegistro();
        String[] telefonos = {"900000077", "900000078"};
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            apoderadoService.agregar(id, new ApoderadoRequest("Prueba", null, telefonos[turno.getAndIncrement()]),
                    usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(apoderados(id)).hasSize(2);
    }

    @Test
    void dosBajasSimultaneasDejanUnApoderado() throws Exception {
        Long id = beneficiarioService.inscribirNuevo(inscripcion("99000015-8", usuario.getEmail(), null),
                usuario.getId(), "ROLE_ADMIN").id();
        Long otro = apoderadoService.agregar(id, new ApoderadoRequest("Prueba", null, "900000078"),
                usuario.getId(), "ROLE_ADMIN").id();
        demorarElRegistro();
        Long[] quitados = {usuario.getId(), otro};
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            apoderadoService.quitar(id, quitados[turno.getAndIncrement()], usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(apoderados(id)).hasSize(1);
    }

    // Alarga la transacción después de contar apoderados, para que las dos se crucen
    private void demorarElRegistro() {
        doAnswer(llamada -> {
            Thread.sleep(500);
            return llamada.callRealMethod();
        }).when(registroService).registrar(any(), any(), endsWith("_APODERADO"), any());
    }

    private List<Long> apoderados(Long beneficiarioId) {
        return new TransactionTemplate(transacciones).execute(t -> beneficiarioRepo.findById(beneficiarioId)
                .orElseThrow().getApoderados().stream().map(Usuario::getId).toList());
    }

    private InscripcionRequest inscripcion(String rut, String correo, String telefono) {
        return new InscripcionRequest("Niño", rut, LocalDate.of(2015, 3, 2), null,
                unidadRepo.findByNombre("Scouts").orElseThrow().getId(),
                new ApoderadoRequest("Prueba", correo, telefono));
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

    @Test
    void generarUnEnlaceMientrasSeUsaElAnteriorDejaUnoSoloVivo() throws Exception {
        // Varias vueltas porque el cruce depende de los tiempos; un interbloqueo haría fallar la llamada
        for (int i = 0; i < 20; i++) {
            String anterior = enlaceService.crear(usuario).split("codigo=")[1];
            CyclicBarrier juntas = new CyclicBarrier(2);
            AtomicInteger turno = new AtomicInteger();

            assertThat(aLaVez(() -> {
                boolean usa = turno.getAndIncrement() == 0;
                juntas.await(10, TimeUnit.SECONDS);
                if (usa) {
                    enlaceService.usar(anterior);
                } else {
                    usuarioService.crearEnlace(usuario.getId(), usuario.getId(), "ROLE_ADMIN");
                }
                return HttpStatus.OK;
            })).contains(HttpStatus.OK).isSubsetOf(HttpStatus.OK, HttpStatus.BAD_REQUEST);
            assertThat(enlaceRepo.findByUsuarioAndUsadoFalse(usuario)).hasSize(1);
        }
    }

    @Test
    void otraRestriccionDeLaBaseNoSeConfundeConElRutRepetido() {
        doThrow(new DataIntegrityViolationException("otra restricción"))
                .when(beneficiarioRepo).saveAndFlush(any());

        assertThatThrownBy(() -> beneficiarioService.inscribirNuevo(
                inscripcion("99000016-6", usuario.getEmail(), null), usuario.getId(), "ROLE_ADMIN"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void dosCreacionesSimultaneasYUnaInscripcionNoDuplicanNiFallan() throws Exception {
        Long id = beneficiarioService.inscribirNuevo(inscripcion("99000070-0", usuario.getEmail(), null),
                usuario.getId(), "ROLE_ADMIN").id();
        deudaRepo.deleteAll(deudasDe(id));
        CyclicBarrier juntas = new CyclicBarrier(3);
        AtomicInteger turno = new AtomicInteger();
        long ultimoRegistro = registroRepo.findAll().stream().mapToLong(r -> r.getId()).max().orElse(0);

        try (var hilos = Executors.newFixedThreadPool(3)) {
            Callable<Object> tarea = () -> {
                int mio = turno.getAndIncrement();
                juntas.await(10, TimeUnit.SECONDS);
                if (mio == 0) {
                    beneficiarioService.inscribirNuevo(inscripcion("99000071-9", usuario.getEmail(), null),
                            usuario.getId(), "ROLE_ADMIN");
                } else {
                    cobroService.crearPendientes();
                }
                return null;
            };
            for (var resultado : hilos.invokeAll(List.of(tarea, tarea, tarea))) {
                resultado.get();
            }
        } finally {
            registroRepo.deleteAll(registroRepo.findAll().stream()
                    .filter(r -> r.getId() > ultimoRegistro && r.getAccion().equals("CREAR_COBROS")).toList());
        }

        assertThat(deudasDe(id)).extracting(d -> d.getTipo() + " " + d.getMesRef())
                .isNotEmpty().doesNotHaveDuplicates();
    }

    private List<Deuda> deudasDe(Long beneficiarioId) {
        return new TransactionTemplate(transacciones).execute(t -> deudaRepo.findAll().stream()
                .filter(d -> d.getBeneficiario() != null && d.getBeneficiario().getId().equals(beneficiarioId))
                .toList());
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
