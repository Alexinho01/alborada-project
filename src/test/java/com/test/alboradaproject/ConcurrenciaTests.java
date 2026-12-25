package com.test.alboradaproject;

import com.test.alboradaproject.dto.MisDatosRequest;
import com.test.alboradaproject.services.MisDatosService;
import java.util.concurrent.atomic.AtomicInteger;
import com.test.alboradaproject.dto.RespuestaCambioRequest;
import com.test.alboradaproject.dto.CambioRequest;
import com.test.alboradaproject.domain.entities.Cambio;
import com.test.alboradaproject.services.CambioService;
import com.test.alboradaproject.domain.entities.Costo;
import com.test.alboradaproject.dto.AbonoRequest;
import com.test.alboradaproject.dto.CorreccionRequest;
import com.test.alboradaproject.dto.CampamentoRequest;
import com.test.alboradaproject.services.CampamentoService;
import com.test.alboradaproject.domain.entities.Solicitud;
import com.test.alboradaproject.dto.SolicitudRequest;
import com.test.alboradaproject.repositories.SolicitudRepository;
import com.test.alboradaproject.services.SolicitudService;
import com.test.alboradaproject.domain.entities.Gasto;
import com.test.alboradaproject.dto.CompraRequest;
import com.test.alboradaproject.dto.GastoRequest;
import com.test.alboradaproject.dto.RevisionRequest;
import com.test.alboradaproject.services.RendicionService;
import com.test.alboradaproject.services.GastoService;
import org.springframework.mock.web.MockMultipartFile;
import com.test.alboradaproject.domain.entities.Asistencia;
import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Patrulla;
import com.test.alboradaproject.domain.entities.Pago.Medio;
import com.test.alboradaproject.domain.entities.Pago;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.ApoderadoRequest;
import com.test.alboradaproject.dto.AsistenciaRequest;
import com.test.alboradaproject.dto.PatrullaRequest;
import com.test.alboradaproject.dto.VentaRequest;
import com.test.alboradaproject.dto.SaldoRequest;
import com.test.alboradaproject.dto.BeneficioRequest;
import com.test.alboradaproject.dto.CobroEdicionRequest;
import com.test.alboradaproject.dto.CobroRequest;
import com.test.alboradaproject.dto.InscripcionRequest;
import com.test.alboradaproject.dto.NoticiaRequest;
import com.test.alboradaproject.dto.PagoRequest;
import com.test.alboradaproject.dto.UsuarioRequest;
import com.test.alboradaproject.dto.ValorRequest;
import com.test.alboradaproject.repositories.*;
import com.test.alboradaproject.services.ApoderadoService;
import com.test.alboradaproject.services.AsistenciaService;
import com.test.alboradaproject.services.BeneficiarioService;
import com.test.alboradaproject.services.PatrullaService;
import com.test.alboradaproject.services.BeneficioService;
import com.test.alboradaproject.services.SaldoService;
import com.test.alboradaproject.services.CobroService;
import com.test.alboradaproject.services.RegistroService;
import com.test.alboradaproject.services.EnlaceService;
import com.test.alboradaproject.services.NoticiaService;
import com.test.alboradaproject.services.PagoService;
import com.test.alboradaproject.services.ValorService;
import com.test.alboradaproject.services.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.endsWith;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

// Sin @Transactional: hacen falta transacciones reales. Se limpia al final.
@SpringBootTest
@Import(RelojDePrueba.class)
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
    private RelojDePrueba.Reloj reloj;

    @Autowired
    private PagoService pagoService;

    @Autowired
    private CambioService cambioService;

    @Autowired
    private MisDatosService misDatosService;

    @Autowired
    private CambioRepository cambioRepo;

    @Autowired
    private PagoRepository pagoRepo;

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private AbonoRepository abonoRepo;

    @Autowired
    private CostoRepository costoRepo;

    @Autowired
    private CampamentoService campamentoService;

    @Autowired
    private AsistenciaRepository asistenciaRepo;

    @Autowired
    private ReunionRepository reunionRepo;

    @Autowired
    private AsistenciaService asistenciaService;

    @Autowired
    private BoletaRepository boletaRepo;

    @Autowired
    private GastoRepository gastoRepo;

    @Autowired
    private TransferenciaRepository transferenciaRepo;

    @Autowired
    private RendicionService rendicionService;

    @Autowired
    private GastoService gastoService;

    @Autowired
    private SolicitudRepository solicitudRepo;

    @Autowired
    private SolicitudService solicitudService;

    @Autowired
    private PatrullaRepository patrullaRepo;

    @Autowired
    private PatrullaService patrullaService;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

    @Autowired
    private SaldoService saldoService;

    @Autowired
    private BeneficioService beneficioService;

    @Autowired
    private NoticiaRepository noticiaRepo;

    @Autowired
    private NoticiaService noticiaService;

    @MockitoSpyBean
    private ValorRepository valorRepo;

    @Autowired
    private ValorService valorService;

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
        usuario.setNombre("Apoderado Prueba");
        usuario.setEmail("simultaneo@prueba.invalid");
        usuario.setContrasena("anterior");
        usuario.getRoles().add(roleRepo.findByNombre("ROLE_APODERADO").orElseThrow());
        usuarioRepo.save(usuario);
    }

    @AfterEach
    void borrar() {
        reloj.soltar();
        new TransactionTemplate(transacciones).executeWithoutResult(t -> {
            abonoRepo.deleteAll();
            var hijos = beneficiarioRepo.findAll().stream()
                    .filter(b -> b.getApoderados().stream().anyMatch(a -> nuevos().contains(a.getId()))).toList();
            deudaRepo.deleteAll(deudaRepo.findAll().stream()
                    .filter(d -> hijos.contains(d.getBeneficiario())).toList());
            asistenciaRepo.deleteAll();
            reunionRepo.deleteAll();
            solicitudRepo.deleteAll();
            boletaRepo.deleteAll();
            gastoRepo.deleteAll();
            costoRepo.deleteAll();
            transferenciaRepo.deleteAll();
            unidadRepo.findAll().forEach(u -> u.setTesorero(null));
            movimientoRepo.deleteAll();
            cobroRepo.deleteAll();
            noticiaRepo.deleteAll(noticiaRepo.findAll().stream()
                    .filter(n -> n.getAutor().getId().equals(usuario.getId())).toList());
            // Todo menos los dos valores iniciales
            valorRepo.deleteAll(valorRepo.findAll().stream()
                    .filter(v -> v.getDesde().isAfter(LocalDate.of(2026, 1, 1))).toList());
            pagoRepo.deleteAll(pagoRepo.findAll().stream()
                    .filter(p -> p.getRegistradoPor().getId().equals(usuario.getId())).toList());
            cambioRepo.deleteAll();
            beneficiarioRepo.deleteAll(hijos);
            patrullaRepo.deleteAll();
            registroRepo.deleteAll(registroRepo.findAll().stream()
                    .filter(r -> r.getUsuario() != null && nuevos().contains(r.getUsuario().getId())).toList());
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
    void dosCorreccionesSimultaneasConElMismoRutDanUnaYUnConflicto() throws Exception {
        Long[] ids = {inscribirEnMayo("99000010-7"), inscribirEnMayo("99000011-5")};
        // Ambas creen que el RUT está libre, así decide la restricción de la base
        CyclicBarrier juntas = new CyclicBarrier(2);
        doAnswer(llamada -> {
            juntas.await(10, TimeUnit.SECONDS);
            return false;
        }).when(beneficiarioRepo).existsByRut("99000010-7");
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            beneficiarioService.corregir(ids[turno.getAndIncrement()], new CorreccionRequest("Niño Prueba",
                    "99000010-7", LocalDate.of(2015, 3, 2), null), usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    @Test
    void dosFamiliasQueGuardanElMismoRutALaVezDanUnaYUnConflicto() throws Exception {
        Long[] hijos = {inscribirEnMayo("99000017-4"), inscribirEnMayo("99000018-2")};
        // Ambas creen que el RUT está libre, así decide la restricción de la base
        CyclicBarrier juntas = new CyclicBarrier(2);
        doAnswer(llamada -> {
            juntas.await(10, TimeUnit.SECONDS);
            return false;
        }).when(beneficiarioRepo).existsByRut("99000017-4");
        Usuario otro = usuarioRepo.findByTelefono("+56900000078").orElseGet(() -> {
            Usuario u = new Usuario();
            u.setNombre("Apoderado Prueba");
            u.setTelefono("+56900000078");
            return usuarioRepo.save(u);
        });
        apoderadoService.agregar(hijos[1], new ApoderadoRequest("Apoderado Prueba", null, "900000078"),
                usuario.getId(), "ROLE_ADMIN");
        apoderadoService.quitar(hijos[1], usuario.getId(), usuario.getId(), "ROLE_ADMIN");
        Long[] apoderados = {usuario.getId(), otro.getId()};
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            int mio = turno.getAndIncrement();
            Usuario cuenta = usuarioRepo.findById(apoderados[mio]).orElseThrow();
            misDatosService.guardar(cuenta.getId(), new MisDatosRequest("Apoderado Prueba", "11111111-1",
                    cuenta.getEmail(), cuenta.getTelefono(), null, List.of(new MisDatosRequest.Hijo(hijos[mio],
                    "Niño Prueba", "99000017-4", LocalDate.of(2015, 3, 2), "chilena", "femenino", null, null))),
                    "ROLE_APODERADO");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    @Test
    void dosInscripcionesIgualesALaVezDejanUna() throws Exception {
        demorar("INSCRIBIR_BENEFICIARIO");

        assertThat(aLaVez(() -> {
            beneficiarioService.inscribirNuevo(inscripcion("99000012-3", usuario.getEmail(), null),
                    usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(beneficiarioRepo.nombresDeApoderado(usuario.getId())).containsExactly("Niño 99000012-3");
    }

    @Test
    void siFallaDespuesDeCrearLaCuentaNoQuedaNada() {
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT)).when(registroService)
                .registrar(any(), any(), endsWith("INSCRIBIR_BENEFICIARIO"), any());
        long enlaces = enlaceRepo.count();
        long deudas = deudaRepo.count();

        assertThatThrownBy(() -> beneficiarioService.inscribirNuevo(
                inscripcion("99000011-5", null, "900000078"), usuario.getId(), "ROLE_ADMIN"))
                .isInstanceOf(ResponseStatusException.class);

        assertThat(usuarioRepo.findByTelefono("+56900000078")).isEmpty();
        assertThat(enlaceRepo.count()).isEqualTo(enlaces);
        assertThat(deudaRepo.count()).isEqualTo(deudas);
    }

    @Test
    void dosInscripcionesSimultaneasConElMismoApoderadoNuevoNoCreanDosCuentas() throws Exception {
        sinCandado();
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
            apoderadoService.agregar(id, new ApoderadoRequest("Apoderado Prueba", null, telefonos[turno.getAndIncrement()]),
                    usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(apoderados(id)).hasSize(2);
    }

    @Test
    void dosBajasSimultaneasDejanUnApoderado() throws Exception {
        Long id = beneficiarioService.inscribirNuevo(inscripcion("99000015-8", usuario.getEmail(), null),
                usuario.getId(), "ROLE_ADMIN").id();
        Long otro = apoderadoService.agregar(id, new ApoderadoRequest("Apoderado Prueba", null, "900000078"),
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

    // El candado de valores ya pone las inscripciones en fila; sin él se prueba que la base también las frena
    private void sinCandado() {
        doReturn(1).when(valorRepo).bloquearValores();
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

    private InscripcionRequest inscripcion(String clave, String correo, String telefono) {
        // La clave va en el nombre: dos hijos del mismo apoderado no pueden llamarse igual
        return new InscripcionRequest("Niño " + clave, unidadRepo.findByNombre("Scouts").orElseThrow().getId(),
                new ApoderadoRequest("Apoderado Prueba", correo, telefono));
    }

    @Test
    void dosCuentasSimultaneasConElMismoTelefonoDanUnaYUnConflicto() throws Exception {
        CyclicBarrier juntas = new CyclicBarrier(2);
        doAnswer(llamada -> {
            juntas.await(10, TimeUnit.SECONDS);
            return Optional.empty();
        }).when(usuarioRepo).findByTelefono("+56900000077");

        assertThat(aLaVez(() -> {
            usuarioService.crear(new UsuarioRequest("Apoderado Prueba", null, "900000077", Set.of("ROLE_APODERADO"), null),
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

    @Test
    void dosPagosSimultaneosDeLaMismaDeudaGuardanUno() throws Exception {
        Long id = inscribirEnMayo("99000072-7");
        List<Long> cuota = List.of(primeraCuota(id).getId());
        demorarElPago();

        assertThat(aLaVez(() -> pagar(id, cuota, null)))
                .containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(pagosDe(usuario)).isEqualTo(1);
    }

    @Test
    void elDobleEnvioDeUnAdelantoGuardaUnoYElRechazadoNoDejaCuotas() throws Exception {
        Long id = inscribirEnMayo("99000073-5");
        List<Long> cuota = List.of(primeraCuota(id).getId());

        // Sin la cuota pendiente se rechaza después de haber creado las del adelanto
        assertThatThrownBy(() -> pagar(id, List.of(), "2026-07")).hasMessageContaining("Primero hay que pagar");
        assertThat(cuotasDe(id)).hasSize(1);

        demorarElPago();
        assertThat(aLaVez(() -> pagar(id, cuota, "2026-07")))
                .containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(pagosDe(usuario)).isEqualTo(1);
        assertThat(cuotasDe(id)).hasSize(3);
    }

    @Test
    void elDobleEnvioDeUnCobroExtraordinarioCobraUnaVez() throws Exception {
        Long id = inscribirEnMayo("99000075-1");
        CobroRequest cobro = new CobroRequest("Campamento", BigDecimal.valueOf(15000), LocalDate.of(2026, 6, 1),
                unidadRepo.findByNombre("Scouts").orElseThrow().getId(), null);
        doAnswer(llamada -> {
            Thread.sleep(500);
            return llamada.callRealMethod();
        }).when(registroService).registrar(any(), any(), endsWith("CREAR_COBRO"), any());

        assertThat(aLaVez(() -> {
            cobroService.cobrar(cobro, usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(deudasDe(id)).filteredOn(d -> d.getTipo() == Deuda.TipoDeuda.BENEFICIOS).hasSize(1);
    }

    @Test
    void pagarMientrasCambiaLaCredencialCobraElMontoDeLaDeuda() throws Exception {
        Long id = inscribirEnMayo("99000081-6");
        List<Long> credencial = List.of(credencialDe(id).getId());
        demorar("CAMBIAR_VALOR", "_PAGO");
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                cambiarCredencial();
                return HttpStatus.OK;
            }
            return pagar(id, credencial, null);
        })).containsExactly(HttpStatus.OK, HttpStatus.OK);

        Deuda despues = credencialDe(id);
        assertThat(despues.getEstado()).isEqualTo("PAGADO");
        BigDecimal total = pagoRepo.findAll().stream()
                .filter(p -> p.getRegistradoPor().getId().equals(usuario.getId())).findFirst().orElseThrow().getMonto();
        assertThat(total).isEqualByComparingTo(despues.getMonto());
        // El registro cuenta la credencial solo si quedó con el monto nuevo
        String cambiadas = despues.getMonto().intValue() == 16000 ? "1" : "0";
        assertThat(registroRepo.findAll()).filteredOn(r -> r.getAccion().equals("CAMBIAR_VALOR"))
                .singleElement().extracting(r -> r.getDetalle())
                .isEqualTo("credencial 2026: 14500 a 16000, " + cambiadas + " credenciales cambiadas: Alza");
    }

    private void cambiarCredencial() {
        valorService.cambiarCredencial(BigDecimal.valueOf(16000), "Alza", usuario.getId(), "ROLE_ADMIN");
    }

    private Deuda credencialDe(Long beneficiarioId) {
        return deudasDe(beneficiarioId).stream().filter(d -> d.getTipo() == Deuda.TipoDeuda.REGISTRO)
                .findFirst().orElseThrow();
    }

    @Test
    void inscribirMientrasCambiaLaCuotaCobraElValorNuevo() throws Exception {
        reloj.fijar("2026-05-20");
        demorar("INSCRIBIR_BENEFICIARIO", "CAMBIAR_VALOR");
        AtomicInteger turno = new AtomicInteger();
        AtomicLong inscrito = new AtomicLong();

        assertThat(aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                valorService.guardar(new ValorRequest(Deuda.TipoDeuda.CUOTA_MENSUAL, BigDecimal.valueOf(8000),
                        "2026-06"), usuario.getId(), "ROLE_ADMIN");
            } else {
                inscrito.set(beneficiarioService.inscribirNuevo(inscripcion("99000082-4", usuario.getEmail(), null),
                        usuario.getId(), "ROLE_ADMIN").id());
            }
            return HttpStatus.OK;
        })).containsExactly(HttpStatus.OK, HttpStatus.OK);

        assertThat(cuotasDe(inscrito.get())).extracting(d -> d.getMonto().intValue()).containsExactly(8000);
    }

    @Test
    void inscribirMientrasCambiaLaCredencialCobraLaNueva() throws Exception {
        reloj.fijar("2026-05-10");
        demorar("INSCRIBIR_BENEFICIARIO", "CAMBIAR_VALOR");
        AtomicInteger turno = new AtomicInteger();
        AtomicLong inscrito = new AtomicLong();

        assertThat(aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                cambiarCredencial();
            } else {
                inscrito.set(beneficiarioService.inscribirNuevo(inscripcion("99000083-2", usuario.getEmail(), null),
                        usuario.getId(), "ROLE_ADMIN").id());
            }
            return HttpStatus.OK;
        })).containsExactly(HttpStatus.OK, HttpStatus.OK);

        assertThat(credencialDe(inscrito.get()).getMonto().intValue()).isEqualTo(16000);
    }

    @Test
    void dosUsosALaVezNoDejanElSaldoBajoCero() throws Exception {
        Long id = inscribirEnMayo("99000084-0");
        saldoService.cargar(new SaldoRequest(id, BigDecimal.valueOf(14500), "Excel 2025"),
                usuario.getId(), "ROLE_ADMIN");
        List<Deuda> deudas = deudasDe(id);
        demorar("_PAGO");
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            Deuda deuda = deudas.get(turno.getAndIncrement());
            pagoService.registrar(new PagoRequest(id, null, List.of(deuda.getId()), null, Medio.EFECTIVO,
                    id, deuda.getMonto().min(BigDecimal.valueOf(14500))), usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(movimientoRepo.saldo(id).signum()).isNotNegative();
    }

    @Test
    void laMismaVentaDosVecesALaVezSeAnotaUnaVez() throws Exception {
        Long id = inscribirEnMayo("99000085-9");
        Long rifa = beneficioService.crear(new BeneficioRequest("Rifa", BigDecimal.valueOf(2500), 2,
                        LocalDate.of(2026, 6, 1), unidadRepo.findByNombre("Scouts").orElseThrow().getId(), null),
                usuario.getId(), "ROLE_ADMIN").id();
        demorar("ANOTAR_VENTA");

        assertThat(aLaVez(() -> {
            beneficioService.vender(rifa, new VentaRequest(id, 6, Medio.EFECTIVO), usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(movimientoRepo.saldo(id).intValue()).isEqualTo(10000);
    }

    @Test
    void dosDirigentesPasandoListaALaVezDejanUnaSola() throws Exception {
        Long id = inscribirEnMayo("99000086-7");
        new TransactionTemplate(transacciones).executeWithoutResult(t -> usuarioRepo.findById(usuario.getId())
                .orElseThrow().setUnidad(unidadRepo.findByNombre("Scouts").orElseThrow()));
        AsistenciaRequest lista = new AsistenciaRequest(true,
                List.of(new AsistenciaRequest.Fila(id, Asistencia.Marca.VINO)));
        demorar("PASAR_LISTA");

        assertThat(aLaVez(() -> {
            asistenciaService.guardar(LocalDate.of(2026, 5, 2), lista, usuario.getId(), "ROLE_RESPONSABLE_UNIDAD");
            return HttpStatus.OK;
        })).containsExactly(HttpStatus.OK, HttpStatus.OK);
        assertThat(reunionRepo.count()).isOne();
        assertThat(asistenciaRepo.count()).isOne();
    }

    @Test
    void quitarALaVezLaMismaPatrullaDaUnaYUnNoEncontrado() throws Exception {
        new TransactionTemplate(transacciones).executeWithoutResult(t -> usuarioRepo.findById(usuario.getId())
                .orElseThrow().setUnidad(unidadRepo.findByNombre("Scouts").orElseThrow()));
        Long id = patrullaService.crear(new PatrullaRequest(null, "Puma", Patrulla.Color.VERDE),
                usuario.getId(), "ROLE_RESPONSABLE_UNIDAD").id();
        demorar("QUITAR_PATRULLA");

        assertThat(aLaVez(() -> {
            patrullaService.quitar(id, usuario.getId(), "ROLE_RESPONSABLE_UNIDAD");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.NOT_FOUND);
    }

    @Test
    void dosAdministradoresQuitandoseElRolALaVezNoDejanCero() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(transacciones);
        List<Long> previos = tx.execute(t -> usuarioRepo.findAll().stream()
                .filter(u -> u.isActivo() && u.getRoles().stream().anyMatch(r -> r.getNombre().equals("ROLE_ADMIN")))
                .map(u -> {
                    u.setActivo(false);
                    return u.getId();
                }).toList());
        try {
            List<Long> ids = List.of("900000077", "900000078").stream()
                    .map(telefono -> usuarioService.crear(
                            new UsuarioRequest("Prueba", null, telefono, Set.of("ROLE_ADMIN"), null),
                            usuario.getId(), "ROLE_ADMIN").id())
                    .toList();
            demorar("DESACTIVAR_CUENTA");
            AtomicInteger turno = new AtomicInteger();

            assertThat(aLaVez(() -> {
                usuarioService.desactivar(ids.get(turno.getAndIncrement()), usuario.getId(), "ROLE_ADMIN");
                return HttpStatus.OK;
            })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        } finally {
            tx.executeWithoutResult(t -> usuarioRepo.findAllById(previos).forEach(u -> u.setActivo(true)));
        }
    }

    @Test
    void dosTransferenciasDelMismoMesDejanUnaSola() throws Exception {
        Long scouts = prepararRendiciones();
        demorar("TRANSFERIR_RENDICION");

        assertThat(aLaVez(() -> {
            rendicionService.transferir(scouts, "2026-04", null, usuario.getId(), "ROLE_TESORERO");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(transferenciaRepo.count()).isOne();
    }

    @Test
    void dosCorreccionesConElMismoRutDejanUna() throws Exception {
        Queue<Long> ninos = new ConcurrentLinkedQueue<>(List.of(inscribirEnMayo("99000092-1"),
                inscribirEnMayo("99000093-K")));
        demorar("EDITAR_BENEFICIARIO");

        assertThat(aLaVez(() -> {
            beneficiarioService.corregir(ninos.poll(), new CorreccionRequest("Ana", "99000095-6",
                    LocalDate.of(2015, 3, 2), null), usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    @Test
    void dosAbonosQueJuntosSuperanElPrecioDejanUno() throws Exception {
        long nino = inscribirEnMayo("99000091-3");
        long id = campamentoService.crear(new CampamentoRequest("Verano", LocalDate.of(2027, 1, 15), 0,
                List.of(new CampamentoRequest.Costo("Bus", BigDecimal.valueOf(10000), 1, null, Costo.Pagan.TODOS)),
                List.of(nino), null, null), usuario.getId(), "ROLE_TESORERO").id();
        long deuda = campamentoService.ver(id).personas().getFirst().deudaId();
        demorar("REGISTRAR_ABONO");

        assertThat(aLaVez(() -> {
            pagoService.abonar(id, new AbonoRequest(deuda, BigDecimal.valueOf(6000), Pago.Medio.EFECTIVO),
                    usuario.getId(), "ROLE_TESORERO");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(abonoRepo.count()).isEqualTo(1);
    }

    @Test
    void dosGastosQueJuntosSuperanLoQueQuedaDejanUno() throws Exception {
        prepararRendiciones();
        demorar("ANOTAR_GASTO");

        assertThat(aLaVez(() -> {
            gastoService.anotar(new GastoRequest("Curso", null, BigDecimal.valueOf(6000), LocalDate.of(2026, 5, 1),
                    Gasto.SaleDe.GRUPO, null, null), foto(), usuario.getId(), "ROLE_TESORERO");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(gastoRepo.gastado(Gasto.SaleDe.GRUPO)).isEqualTo(6000);
    }

    @Test
    void revisarMientrasSeTransfiereNoCambiaLoTransferido() throws Exception {
        Long scouts = prepararRendiciones();
        Long compra = gastoRepo.findAll().getFirst().getId();
        demorar("TRANSFERIR_RENDICION", "RECHAZAR_COMPRA");
        AtomicInteger turno = new AtomicInteger();

        List<Object> resultados = aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                rendicionService.transferir(scouts, "2026-04", null, usuario.getId(), "ROLE_TESORERO");
            } else {
                rendicionService.revisar(compra, new RevisionRequest(false, "No"), usuario.getId(), "ROLE_TESORERO");
            }
            return HttpStatus.OK;
        });

        // Gana uno de los dos: o se rechaza antes y se transfiere 0, o ya no se puede rechazar
        Gasto gasto = gastoRepo.findById(compra).orElseThrow();
        long transferido = transferenciaRepo.transferido(scouts);
        if (gasto.getEstado() == Gasto.Estado.RECHAZADO) {
            assertThat(resultados).containsOnly(HttpStatus.OK);
            assertThat(transferido).isZero();
        } else {
            assertThat(resultados).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
            assertThat(transferido).isEqualTo(4000);
        }
    }

    @Test
    void dosAceptacionesALaVezNoPasanLoQueQuedaDelGrupo() throws Exception {
        prepararRendiciones();
        // Scouts tiene 6.000 libres, Lobatos nada y el grupo 10.000: a cada una le faltan 8.000
        Long deScouts = solicitudService.pedir(new SolicitudRequest(BigDecimal.valueOf(14000), "Bus"),
                usuario.getId(), "ROLE_RESPONSABLE_UNIDAD").id();
        new TransactionTemplate(transacciones).executeWithoutResult(t -> usuarioRepo.findById(usuario.getId())
                .orElseThrow().setUnidad(unidadRepo.findByNombre("Lobatos").orElseThrow()));
        Long deLobatos = solicitudService.pedir(new SolicitudRequest(BigDecimal.valueOf(8000), "Carpa"),
                usuario.getId(), "ROLE_RESPONSABLE_UNIDAD").id();
        List<Long> pedidos = List.of(deScouts, deLobatos);
        demorar("ACEPTAR_SOLICITUD");
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            solicitudService.responder(pedidos.get(turno.getAndIncrement()), new RevisionRequest(true, null),
                    usuario.getId(), "ROLE_TESORERO");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(solicitudRepo.findAll()).filteredOn(s -> s.getEstado() == Solicitud.Estado.ACEPTADA).hasSize(1);
    }

    @Test
    void laMismaSolicitudNoSeAceptaDosVeces() throws Exception {
        prepararRendiciones();
        Long pedido = solicitudService.pedir(new SolicitudRequest(BigDecimal.valueOf(7000), "Bus"),
                usuario.getId(), "ROLE_RESPONSABLE_UNIDAD").id();
        demorar("ACEPTAR_SOLICITUD");

        assertThat(aLaVez(() -> {
            solicitudService.responder(pedido, new RevisionRequest(true, null), usuario.getId(), "ROLE_TESORERO");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(solicitudRepo.findById(pedido).orElseThrow().getAporte()).isEqualTo(1000);
    }

    // Scouts con 10.000, su tesorero y una compra aceptada de abril, ya fuera de plazo
    private Long prepararRendiciones() {
        Long nino = inscribirEnMayo("99000087-5");
        Long scouts = new TransactionTemplate(transacciones).execute(t -> {
            Deuda pagada = extraordinaria();
            pagada.setTipo(Deuda.TipoDeuda.CUOTA_MENSUAL);
            pagada.setMonto(BigDecimal.valueOf(30000));
            pagada.setEstado("PAGADO");
            pagada.setBeneficiario(beneficiarioRepo.findById(nino).orElseThrow());
            deudaRepo.save(pagada);
            var unidad = unidadRepo.findByNombre("Scouts").orElseThrow();
            Usuario yo = usuarioRepo.findById(usuario.getId()).orElseThrow();
            yo.setUnidad(unidad);
            yo.getRoles().add(roleRepo.findByNombre("ROLE_RESPONSABLE_UNIDAD").orElseThrow());
            unidad.setTesorero(yo);
            unidadRepo.save(unidad);
            return unidad.getId();
        });
        reloj.fijar("2026-04-20");
        Long compra = rendicionService.subir(new CompraRequest("Cuerdas", "Campamento", BigDecimal.valueOf(4000),
                LocalDate.of(2026, 4, 10)), foto(), usuario.getId(), "ROLE_RESPONSABLE_UNIDAD").id();
        rendicionService.revisar(compra, new RevisionRequest(true, null), usuario.getId(), "ROLE_TESORERO");
        reloj.fijar("2026-05-10");
        return scouts;
    }

    private MockMultipartFile foto() {
        return new MockMultipartFile("boleta", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1});
    }

    @Test
    void quitarMientrasSeCorrigeNoReviveLaNoticia() throws Exception {
        Long id = noticiaService.publicar(new NoticiaRequest("Aviso", "texto", null), usuario.getId(), "ROLE_ADMIN").id();
        demorar("CORREGIR_NOTICIA");
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                noticiaService.corregir(id, new NoticiaRequest("Cambiado", "texto", null), usuario.getId(), "ROLE_ADMIN");
            } else {
                // Entra cuando la corrección ya leyó la noticia
                try {
                    Thread.sleep(200);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                noticiaService.quitar(id, usuario.getId(), "ROLE_ADMIN");
            }
            return HttpStatus.OK;
        })).contains(HttpStatus.OK).isSubsetOf(HttpStatus.OK, HttpStatus.NOT_FOUND);
        assertThat(noticiaRepo.findById(id).orElseThrow().isEliminada()).isTrue();
    }

    @Test
    void pagarMientrasSeCorrigeUnCobroNoMezclaLosMontos() throws Exception {
        Long id = inscribirEnMayo("99000078-6");
        Long cobro = cobrarAScouts();
        List<Long> deuda = extraordinariaDe(id);
        demorar("EDITAR_COBRO", "_PAGO");
        AtomicInteger turno = new AtomicInteger();

        List<Object> resultados = aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                cobroService.editar(cobro, new CobroEdicionRequest("Campamento", BigDecimal.valueOf(12000),
                        LocalDate.of(2026, 6, 1)), usuario.getId(), "ROLE_ADMIN");
                return HttpStatus.OK;
            }
            return pagar(id, deuda, null);
        });

        // Gana uno: si se pagó, no cambió el monto; si se corrigió, el pago cobra el monto nuevo
        Deuda despues = deudasDe(id).stream().filter(d -> d.getId().equals(deuda.getFirst())).findFirst().orElseThrow();
        assertThat(despues.getEstado()).isEqualTo("PAGADO");
        BigDecimal pagado = pagoRepo.findAll().stream()
                .filter(p -> p.getRegistradoPor().getId().equals(usuario.getId())).findFirst().orElseThrow().getMonto();
        assertThat(pagado).isEqualByComparingTo(despues.getMonto());
        assertThat(resultados).contains(HttpStatus.OK).isSubsetOf(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(despues.getMonto().intValue()).isEqualTo(resultados.contains(HttpStatus.CONFLICT) ? 15000 : 12000);
    }

    @Test
    void pagarMientrasSeAnulaUnCobroDejaUnSoloGanador() throws Exception {
        Long id = inscribirEnMayo("99000079-4");
        Long cobro = cobrarAScouts();
        List<Long> deuda = extraordinariaDe(id);
        demorar("ANULAR_COBRO", "_PAGO");
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                cobroService.anular(cobro, "Error", usuario.getId(), "ROLE_ADMIN");
                return HttpStatus.OK;
            }
            return pagar(id, deuda, null);
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    private Long cobrarAScouts() {
        return cobroService.cobrar(new CobroRequest("Campamento", BigDecimal.valueOf(15000), LocalDate.of(2026, 6, 1),
                unidadRepo.findByNombre("Scouts").orElseThrow().getId(), null), usuario.getId(), "ROLE_ADMIN").id();
    }

    private List<Long> extraordinariaDe(Long beneficiarioId) {
        return deudasDe(beneficiarioId).stream().filter(d -> d.getTipo() == Deuda.TipoDeuda.BENEFICIOS)
                .map(Deuda::getId).toList();
    }

    private void demorar(String... acciones) {
        for (String accion : acciones) {
            doAnswer(llamada -> {
                Thread.sleep(500);
                return llamada.callRealMethod();
            }).when(registroService).registrar(any(), any(), endsWith(accion), any());
        }
    }

    @Test
    void dosRespuestasALaVezAlMismoCambioAplicanUnaSola() throws Exception {
        Long id = pedirCambioDeUnidad("99000077-8");
        demorar("_CAMBIO");

        assertThat(aLaVez(() -> {
            cambioService.responder(id, new RespuestaCambioRequest(true, null), usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(cambioRepo.findById(id).orElseThrow().getEstado()).isEqualTo(Cambio.Estado.ACEPTADO);
    }

    @Test
    void responderYCancelarALaVezAplicaUnoSolo() throws Exception {
        Long id = pedirCambioDeUnidad("99000078-6");
        demorar("_CAMBIO");
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                cambioService.responder(id, new RespuestaCambioRequest(true, null), usuario.getId(), "ROLE_ADMIN");
            } else {
                cambioService.cancelar(id, usuario.getId(), "ROLE_ADMIN");
            }
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(registroRepo.findAll()).filteredOn(r -> r.getAccion().endsWith("_CAMBIO")
                && !r.getAccion().equals("PEDIR_CAMBIO") && r.getUsuario() != null
                && r.getUsuario().getId().equals(usuario.getId())).hasSize(1);
    }

    private Long pedirCambioDeUnidad(String rut) {
        Long beneficiarioId = inscribirEnMayo(rut);
        return cambioService.pedir(beneficiarioId, new CambioRequest(Cambio.Tipo.UNIDAD, null),
                usuario.getId(), "ROLE_ADMIN").id();
    }

    @Test
    void dosAnulacionesSimultaneasDelMismoPagoAnulanUnaVez() throws Exception {
        Long id = inscribirEnMayo("99000076-K");
        pagar(id, List.of(primeraCuota(id).getId()), null);
        Long pago = pagoRepo.findAll().stream()
                .filter(p -> p.getRegistradoPor().getId().equals(usuario.getId())).findFirst().orElseThrow().getId();
        demorarElPago();

        assertThat(aLaVez(() -> {
            pagoService.anular(pago, "Error", usuario.getId(), "ROLE_ADMIN");
            return HttpStatus.OK;
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        assertThat(registroRepo.findAll()).filteredOn(r -> r.getAccion().equals("ANULAR_PAGO")
                && r.getUsuario().getId().equals(usuario.getId())).hasSize(1);
    }

    @Test
    void laBaseRechazaUnaDeudaSinDeudorOConDos() {
        Long id = inscribirEnMayo("99000077-8");
        Deuda sinDeudor = extraordinaria();
        Deuda conDos = extraordinaria();
        conDos.setBeneficiario(beneficiarioRepo.findById(id).orElseThrow());
        conDos.setUsuario(usuario);

        for (Deuda deuda : List.of(sinDeudor, conDos)) {
            assertThatThrownBy(() -> deudaRepo.saveAndFlush(deuda))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("deudas_un_deudor");
        }
    }

    private Deuda extraordinaria() {
        Deuda deuda = new Deuda();
        deuda.setTipo(Deuda.TipoDeuda.BENEFICIOS);
        deuda.setMonto(BigDecimal.TEN);
        deuda.setEstado("PENDIENTE");
        deuda.setVence(LocalDate.of(2026, 6, 1));
        return deuda;
    }

    @Test
    void pagarMientrasSeAnulaElMesAnteriorNoDejaUnHueco() throws Exception {
        Long id = inscribirEnMayo("99000074-3");
        Deuda primera = primeraCuota(id);
        pagar(id, List.of(primera.getId()), null);
        Long pago = pagoRepo.findAll().stream()
                .filter(p -> p.getRegistradoPor().getId().equals(usuario.getId())).findFirst().orElseThrow().getId();
        new TransactionTemplate(transacciones).executeWithoutResult(t -> deudaRepo.crearDeBeneficiario(
                id, "CUOTA_MENSUAL", BigDecimal.valueOf(7000), "2026-06", LocalDate.of(2026, 6, 15)));
        List<Long> segunda = cuotasDe(id).stream()
                .filter(d -> d.getMesRef().equals("2026-06")).map(Deuda::getId).toList();
        demorarElPago();
        AtomicInteger turno = new AtomicInteger();

        assertThat(aLaVez(() -> {
            if (turno.getAndIncrement() == 0) {
                pagoService.anular(pago, "Error", usuario.getId(), "ROLE_ADMIN");
                return HttpStatus.OK;
            }
            return pagar(id, segunda, null);
        })).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    }

    private HttpStatus pagar(Long beneficiarioId, List<Long> deudaIds, String adelantarHasta) {
        pagoService.registrar(new PagoRequest(beneficiarioId, null, deudaIds, adelantarHasta, Pago.Medio.EFECTIVO),
                usuario.getId(), "ROLE_ADMIN");
        return HttpStatus.OK;
    }

    // Alarga la transacción con la persona bloqueada, para que las dos se crucen
    private void demorarElPago() {
        doAnswer(llamada -> {
            Thread.sleep(500);
            return llamada.callRealMethod();
        }).when(registroService).registrar(any(), any(), endsWith("_PAGO"), any());
    }

    private Long inscribirEnMayo(String rut) {
        reloj.fijar("2026-05-10");
        return beneficiarioService.inscribirNuevo(inscripcion(rut, usuario.getEmail(), null),
                usuario.getId(), "ROLE_ADMIN").id();
    }

    private Deuda primeraCuota(Long beneficiarioId) {
        return cuotasDe(beneficiarioId).getFirst();
    }

    private List<Deuda> cuotasDe(Long beneficiarioId) {
        return deudasDe(beneficiarioId).stream()
                .filter(d -> d.getTipo() == Deuda.TipoDeuda.CUOTA_MENSUAL).toList();
    }

    private long pagosDe(Usuario registrador) {
        return pagoRepo.findAll().stream()
                .filter(p -> p.getRegistradoPor().getId().equals(registrador.getId())).count();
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
