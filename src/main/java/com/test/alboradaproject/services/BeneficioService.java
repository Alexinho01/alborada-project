package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Cobro;
import com.test.alboradaproject.domain.entities.Pago.Medio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

// Un beneficio es un cobro: lo obligatorio es su deuda y lo vendido de más queda como saldo
@Service
public class BeneficioService {

    private static final String PAGADO = "PAGADO";

    @Autowired
    private CobroService cobroService;

    @Autowired
    private PagoService pagoService;

    @Autowired
    private SaldoService saldoService;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private ValorRepository valorRepo;

    @Transactional(readOnly = true)
    public List<BeneficioResponse> listar(int pagina) {
        return resumir(cobroRepo.beneficios(PageRequest.of(pagina, 50)), beneficiarioRepo.paraPlanilla());
    }

    @Transactional(readOnly = true)
    public VentasResponse ventas(Long id) {
        BeneficioFila beneficio = cobroRepo.beneficio(id).orElseThrow(this::noExiste);
        List<BeneficiarioFila> beneficiarios = beneficiarioRepo.paraPlanilla();
        Map<Long, DeudaBeneficioFila> deudas = deudaRepo.deBeneficios(List.of(id)).stream()
                .filter(d -> !d.estado().equals("ANULADA"))
                .collect(Collectors.toMap(DeudaBeneficioFila::beneficiarioId, d -> d));
        Map<Long, List<MovimientoFila>> movimientos = movimientoRepo.deCobros(List.of(id)).stream()
                .collect(Collectors.groupingBy(MovimientoFila::beneficiarioId));

        List<VentasResponse.Persona> personas = beneficiarios.stream()
                .filter(b -> beneficio.obligatorias() > 0 ? deudas.containsKey(b.id())
                        : llega(beneficio, b) || neto(movimientos.get(b.id())).signum() > 0)
                .sorted(Comparator.comparing(BeneficiarioFila::nombre).thenComparing(BeneficiarioFila::id))
                .map(b -> persona(beneficio, b, deudas.get(b.id()), movimientos.get(b.id())))
                .toList();
        return new VentasResponse(resumir(List.of(beneficio), beneficiarios).getFirst(), personas);
    }

    @Transactional
    public BeneficioCreadoResponse crear(BeneficioRequest datos, Long operadorId, String rol) {
        ValorService.validarMonto(datos.valorVenta());
        BigDecimal monto = datos.valorVenta().multiply(BigDecimal.valueOf(datos.obligatorias()));
        CobroRequest cobro = new CobroRequest(datos.nombre(), monto, datos.vence(), datos.unidadId(),
                datos.todoElGrupo());
        return new BeneficioCreadoResponse(
                cobroService.crear(cobro, datos.valorVenta(), datos.obligatorias(), operadorId, rol).id());
    }

    // El valor y las obligatorias no se corrigen: se anula y se crea de nuevo
    @Transactional
    public void editar(Long id, BeneficioEdicionRequest datos, Long operadorId, String rol) {
        Cobro cobro = buscar(id);
        cobroService.corregir(id, new CobroEdicionRequest(datos.nombre(), cobro.getMonto(), datos.vence()),
                operadorId, rol);
    }

    @Transactional
    public void anular(Long id, String motivo, Long operadorId, String rol) {
        Cobro cobro = buscar(id);
        if (cobro.getObligatorias() > 0) {
            cobroService.anularCobro(id, motivo, operadorId, rol);
            // Con el cobro ya bloqueado: si quedan ventas, todo se deshace
            if (neto(movimientoRepo.deCobros(List.of(id))).signum() > 0) {
                throw error(HttpStatus.CONFLICT, "Primero anula las ventas de este beneficio");
            }
            return;
        }
        // Sin obligatorias no hay deudas que marcar: se elimina si nunca tuvo ventas
        cobro = cobroRepo.findConBloqueoById(id).orElseThrow(this::noExiste);
        if (movimientoRepo.existsByCobroId(id)) {
            throw error(HttpStatus.CONFLICT, "Ese beneficio ya tuvo ventas y no se puede anular");
        }
        cobroRepo.delete(cobro);
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "ANULAR_BENEFICIO",
                "cobro " + id + ": " + cobro.getMotivo() + ": " + motivo);
    }

    // Paga lo obligatorio que falte y deja el resto como saldo
    @Transactional
    public VentaResponse vender(Long id, VentaRequest datos, Long operadorId, String rol) {
        if (datos.medio() == Medio.SALDO) {
            throw error(HttpStatus.BAD_REQUEST, "Una venta se recibe en efectivo o por transferencia");
        }
        Long beneficiarioId = datos.beneficiarioId();
        Cobro cobro = bloquearVenta(id, beneficiarioId);
        int obligatorias = cobro.getObligatorias();
        DeudaBeneficioFila deuda = deudaDe(id, beneficiarioId);
        if (obligatorias > 0 && (deuda == null || deuda.estado().equals("ANULADA"))) {
            throw error(HttpStatus.CONFLICT, deuda == null
                    ? "Este beneficio no es para ese beneficiario" : "El beneficio está anulado");
        }
        BeneficiarioFila quien = beneficiarioRepo.paraPlanilla().stream()
                .filter(b -> b.id().equals(beneficiarioId)).findFirst().orElseThrow();
        if (obligatorias == 0 && !llega(cobroRepo.beneficio(id).orElseThrow(), quien)) {
            throw error(HttpStatus.CONFLICT, "Este beneficio no es para ese beneficiario");
        }
        if (neto(movimientos(id, beneficiarioId)).signum() > 0) {
            throw error(HttpStatus.CONFLICT, "Ya anotaste su venta. Anúlala para corregirla");
        }
        boolean debe = obligatorias > 0 && !deuda.estado().equals(PAGADO);
        int deMas = Math.max(0, datos.vendidas() - obligatorias);
        if (obligatorias > 0 && !debe && deMas == 0) {
            throw error(HttpStatus.CONFLICT,
                    "Lo obligatorio ya está pagado: anota solo si vendió más de " + obligatorias);
        }
        BigDecimal alSaldo = cobro.getValorVenta().multiply(BigDecimal.valueOf(deMas));
        if (deMas > 0) {
            ValorService.validarMonto(alSaldo);
        }

        BigDecimal alGrupo = BigDecimal.ZERO;
        Long pagoId = null;
        if (debe) {
            PagoResponse pago = pagoService.registrar(new PagoRequest(beneficiarioId, null,
                    List.of(deuda.deudaId()), null, datos.medio()), operadorId, rol);
            alGrupo = pago.total();
            pagoId = pago.id();
        }
        Usuario operador = usuarioRepo.getReferenceById(operadorId);
        if (deMas > 0) {
            String vendio = obligatorias > 0 ? deMas + " de más" : String.valueOf(deMas);
            saldoService.agregar(beneficiarioId, alSaldo,
                    cobro.getMotivo() + ": vendió " + vendio + ", en " + datos.medio().name().toLowerCase(),
                    id, pagoId == null ? null : pagoService.referencia(pagoId), operador);
        }
        registroService.registrar(operador, rol, "ANOTAR_VENTA", "cobro " + id + ", beneficiario " + beneficiarioId
                + ", vendidas " + datos.vendidas() + ", medio " + datos.medio());
        return new VentaResponse(alGrupo, alSaldo);
    }

    // Si la venta creó el pago se anula el pago; si no, solo se quita su saldo
    @Transactional
    public void anularVenta(Long id, Long beneficiarioId, String motivo, Long operadorId, String rol) {
        bloquearVenta(id, beneficiarioId);
        List<MovimientoFila> movimientos = movimientos(id, beneficiarioId);
        BigDecimal vendido = neto(movimientos);
        // La última fila que sumó es la venta vigente
        MovimientoFila venta = vendido.signum() > 0 ? ultimaEntrada(movimientos) : null;
        Usuario operador = usuarioRepo.getReferenceById(operadorId);

        if (venta != null && venta.pagoId() == null) {
            saldoService.agregar(beneficiarioId, vendido.negate(), "Se anuló la venta", id, null, operador);
        } else {
            DeudaBeneficioFila deuda = deudaDe(id, beneficiarioId);
            Long pagoId = venta != null ? venta.pagoId() : deuda == null ? null : deuda.pagoId();
            if (pagoId == null) {
                throw error(HttpStatus.CONFLICT, "No tiene una venta que anular");
            }
            if (deudaRepo.findByPagoId(pagoId).size() > 1) {
                throw error(HttpStatus.CONFLICT, "Ese pago incluye otras deudas: anúlalo en Pagos");
            }
            pagoService.anular(pagoId, motivo, operadorId, rol);
        }
        registroService.registrar(operador, rol, "ANULAR_VENTA",
                "cobro " + id + ", beneficiario " + beneficiarioId + ": " + motivo);
    }

    // Valores, cobro y beneficiario, en ese orden
    private Cobro bloquearVenta(Long id, Long beneficiarioId) {
        valorRepo.bloquearValores();
        Cobro cobro = cobroRepo.findConBloqueoById(id)
                .filter(c -> c.getObligatorias() != null)
                .orElseThrow(this::noExiste);
        beneficiarioRepo.findConBloqueoById(beneficiarioId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El beneficiario no existe"));
        return cobro;
    }

    // Sin bloqueo: quien corrige o anula bloquea después, en su orden
    private Cobro buscar(Long id) {
        if (!cobroRepo.esBeneficio(id)) {
            throw noExiste();
        }
        return cobroRepo.findById(id).orElseThrow(this::noExiste);
    }

    private List<BeneficioResponse> resumir(List<BeneficioFila> filas, List<BeneficiarioFila> beneficiarios) {
        List<Long> ids = filas.stream().map(BeneficioFila::id).toList();
        Map<Long, List<DeudaBeneficioFila>> deudas = deudaRepo.deBeneficios(ids).stream()
                .collect(Collectors.groupingBy(DeudaBeneficioFila::cobroId));
        Map<Long, List<MovimientoFila>> movimientos = movimientoRepo.deCobros(ids).stream()
                .collect(Collectors.groupingBy(MovimientoFila::cobroId));
        return filas.stream().map(f -> {
            List<DeudaBeneficioFila> suyas = deudas.getOrDefault(f.id(), List.of());
            List<DeudaBeneficioFila> pagadas = suyas.stream().filter(d -> d.estado().equals(PAGADO)).toList();
            long personas = f.obligatorias() > 0 ? suyas.size()
                    : beneficiarios.stream().filter(b -> llega(f, b)).count();
            return new BeneficioResponse(f.id(), f.nombre(), f.valorVenta(), f.obligatorias(), f.vence(), f.unidad(),
                    personas, pagadas.size(),
                    pagadas.stream().map(DeudaBeneficioFila::monto).reduce(BigDecimal.ZERO, BigDecimal::add),
                    neto(movimientos.get(f.id())),
                    !suyas.isEmpty() && suyas.stream().allMatch(d -> d.estado().equals("ANULADA")));
        }).toList();
    }

    private VentasResponse.Persona persona(BeneficioFila beneficio, BeneficiarioFila b, DeudaBeneficioFila deuda,
                                           List<MovimientoFila> movimientos) {
        boolean pagado = deuda != null && deuda.estado().equals(PAGADO);
        BigDecimal alSaldo = neto(movimientos);
        Integer vendidas = null;
        Medio medio = pagado ? deuda.medio() : null;
        var fecha = pagado ? deuda.fecha() : null;
        if (alSaldo.signum() > 0) {
            vendidas = beneficio.obligatorias()
                    + alSaldo.divide(beneficio.valorVenta(), 0, RoundingMode.DOWN).intValue();
            MovimientoFila venta = ultimaEntrada(movimientos);
            // El medio de una venta sin pago solo queda escrito al final de su motivo
            medio = venta.motivo().endsWith(", en efectivo") ? Medio.EFECTIVO : Medio.TRANSFERENCIA;
            fecha = venta.fecha();
        }
        return new VentasResponse.Persona(b.id(), b.nombre(), b.unidad(), pagado, vendidas, alSaldo, medio, fecha);
    }

    private boolean llega(BeneficioFila beneficio, BeneficiarioFila b) {
        return b.activo() && (beneficio.unidad() == null || beneficio.unidad().equals(b.unidad()));
    }

    private DeudaBeneficioFila deudaDe(Long cobroId, Long beneficiarioId) {
        return deudaRepo.deBeneficios(List.of(cobroId)).stream()
                .filter(d -> d.beneficiarioId().equals(beneficiarioId)).findFirst().orElse(null);
    }

    private List<MovimientoFila> movimientos(Long cobroId, Long beneficiarioId) {
        return movimientoRepo.deCobros(List.of(cobroId)).stream()
                .filter(m -> m.beneficiarioId().equals(beneficiarioId)).toList();
    }

    private MovimientoFila ultimaEntrada(List<MovimientoFila> movimientos) {
        return movimientos.stream().filter(m -> m.monto().signum() > 0).reduce((antes, despues) -> despues)
                .orElseThrow();
    }

    private BigDecimal neto(List<MovimientoFila> movimientos) {
        return movimientos == null ? BigDecimal.ZERO
                : movimientos.stream().map(MovimientoFila::monto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private ResponseStatusException noExiste() {
        return error(HttpStatus.NOT_FOUND, "El beneficio no existe");
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
