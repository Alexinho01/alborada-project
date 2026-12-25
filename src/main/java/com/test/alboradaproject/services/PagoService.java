package com.test.alboradaproject.services;

import com.test.alboradaproject.dto.PagoAnuladoFila;
import com.test.alboradaproject.dto.PagoAnuladoResponse;
import com.test.alboradaproject.repositories.RegistroCambioRepository;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.test.alboradaproject.domain.entities.Abono;
import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Pago;
import com.test.alboradaproject.dto.DeudaFila;
import com.test.alboradaproject.dto.DeudaResponse;
import com.test.alboradaproject.dto.PagoRequest;
import com.test.alboradaproject.dto.PagoResponse;
import com.test.alboradaproject.dto.PagoResumenResponse;
import com.test.alboradaproject.dto.SaldoUsado;
import com.test.alboradaproject.dto.AbonoRequest;
import com.test.alboradaproject.dto.PersonaCampamentoFila;
import com.test.alboradaproject.repositories.AbonoRepository;
import com.test.alboradaproject.repositories.CobroRepository;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.MovimientoSaldoRepository;
import com.test.alboradaproject.repositories.PagoRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.repositories.ValorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class PagoService {

    private static final String PENDIENTE = "PENDIENTE";
    private static final String PAGADO = "PAGADO";

    @Autowired
    private Clock reloj;

    @Autowired
    private PagoRepository pagoRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private AbonoRepository abonoRepo;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private CobroService cobroService;

    @Autowired
    private ValorService valorService;

    @Autowired
    private ValorRepository valorRepo;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private SaldoService saldoService;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

    public List<PagoResumenResponse> listar(int pagina, Pago.Medio medio) {
        List<Pago.Medio> medios = medio == null ? List.of(Pago.Medio.values()) : List.of(medio);
        List<PagoResumenResponse> pagos = pagoRepo.listar(medios, PageRequest.of(pagina, 50));
        // Las deudas y los abonos de toda la página, en dos consultas
        List<Long> ids = pagos.stream().map(PagoResumenResponse::id).toList();
        Map<Long, List<DeudaFila>> deudas = Stream
                .concat(deudaRepo.dePagos(ids).stream(), abonoRepo.dePagos(ids).stream())
                .collect(Collectors.groupingBy(DeudaFila::pagoId));
        Map<Long, BigDecimal> usado = movimientoRepo.usados(ids).stream().collect(Collectors.toMap(SaldoUsado::pagoId, SaldoUsado::monto));
        return pagos.stream()
                .map(p -> deudas.containsKey(p.id())
                        ? p.con(deudas.get(p.id()), usado.getOrDefault(p.id(), BigDecimal.ZERO))
                        : p)
                .toList();
    }

    // El inicio del detalle lo escribe el sistema; lo que sigue a ": " es de quien anuló y no se lee
    private static final Pattern ANULACION = Pattern.compile("^pago (\\d+), deudas \\[([\\d, ]*)]:");

    public List<PagoAnuladoResponse> anulados(int pagina) {
        List<PagoAnuladoFila> pagos = pagoRepo.anulados(PageRequest.of(pagina, 50));
        Map<Long, List<Long>> ids = registroRepo.anulaciones(pagos.stream().map(p -> "pago " + p.id()).toList())
                .stream().map(ANULACION::matcher).filter(Matcher::find)
                .collect(Collectors.toMap(m -> Long.valueOf(m.group(1)), m -> Arrays.stream(m.group(2).split(", "))
                        .filter(id -> !id.isEmpty()).map(Long::valueOf).toList()));
        Map<Long, DeudaFila> deudas = deudaRepo.porIds(ids.values().stream().flatMap(List::stream).toList())
                .stream().collect(Collectors.toMap(DeudaFila::id, d -> d));
        return pagos.stream()
                .map(p -> PagoAnuladoResponse.de(p, ids.getOrDefault(p.id(), List.of()).stream()
                        .map(deudas::get).filter(Objects::nonNull).toList()))
                .toList();
    }

    // Si algo falla no queda nada, ni las cuotas que se crearon para adelantar
    @Transactional
    public PagoResponse registrar(PagoRequest datos, Long operadorId, String rol) {
        Long beneficiarioId = datos.beneficiarioId();
        Long usuarioId = datos.usuarioId();
        List<Long> ids = datos.deudaIds() == null ? List.of() : datos.deudaIds();
        if ((beneficiarioId == null) == (usuarioId == null)) {
            throw error(HttpStatus.BAD_REQUEST, "Indica un beneficiario o un usuario");
        }
        if (ids.isEmpty() && datos.adelantarHasta() == null) {
            throw error(HttpStatus.BAD_REQUEST, "Marca al menos una deuda");
        }
        if (new HashSet<>(ids).size() < ids.size()) {
            throw error(HttpStatus.BAD_REQUEST, "Hay una deuda repetida");
        }

        Long duenio = datos.saldoDe();
        BigDecimal saldoUsado = datos.saldoUsado();
        if ((duenio == null) != (saldoUsado == null)) {
            throw error(HttpStatus.BAD_REQUEST, "Para usar saldo indica de quién es y cuánto");
        }
        if (duenio != null) {
            if (beneficiarioId == null) {
                throw error(HttpStatus.BAD_REQUEST, "Solo un beneficiario paga con saldo");
            }
            ValorService.validarMonto(saldoUsado);
        }
        if (datos.medio() == Pago.Medio.SALDO) {
            throw error(HttpStatus.BAD_REQUEST, "El medio es efectivo o transferencia");
        }

        // Un pago no se cruza con un cambio de valor: adelantar crea cuotas y la credencial puede cambiar
        valorRepo.bloquearValores();
        // La persona se bloquea antes de leer sus deudas, para que no se paguen dos veces
        boolean deHermano = duenio != null && !duenio.equals(beneficiarioId);
        boolean activo = deHermano ? bloquearHermanos(beneficiarioId, duenio) : bloquear(beneficiarioId, usuarioId);

        List<Deuda> marcadas = beneficiarioId != null
                ? deudaRepo.findByBeneficiarioIdAndIdIn(beneficiarioId, ids)
                : deudaRepo.findByUsuarioIdAndIdIn(usuarioId, ids);
        if (marcadas.size() < ids.size()) {
            throw error(HttpStatus.NOT_FOUND, "La deuda no existe");
        }
        if (marcadas.stream().anyMatch(d -> d.getEstado().equals("ANULADA"))) {
            throw error(HttpStatus.CONFLICT, "Una de las deudas está anulada");
        }
        if (marcadas.stream().anyMatch(d -> d.getEstado().equals("PERDONADA"))) {
            throw error(HttpStatus.CONFLICT, "Una de las deudas está perdonada");
        }
        if (marcadas.stream().anyMatch(d -> !d.getEstado().equals(PENDIENTE))) {
            throw error(HttpStatus.CONFLICT, "Una de las deudas ya está pagada");
        }
        LocalDate hoy = LocalDate.now(reloj);
        if (marcadas.stream()
                .anyMatch(d -> Deuda.credencialVencida(d.getTipo(), d.getEstado(), d.getVence(), hoy))) {
            throw error(HttpStatus.CONFLICT, Deuda.CREDENCIAL_VENCIDA);
        }
        Map<Long, Deuda> aPagar = new TreeMap<>();
        marcadas.forEach(d -> aPagar.put(d.getId(), d));
        if (datos.adelantarHasta() != null) {
            for (Deuda d : adelanto(beneficiarioId, activo, datos.adelantarHasta())) {
                aPagar.put(d.getId(), d);
            }
        }
        if (beneficiarioId != null) {
            exigirOrden(beneficiarioId, aPagar);
        }

        Pago pago = new Pago();
        pago.setFecha(LocalDateTime.now(reloj));
        BigDecimal total = aPagar.values().stream().map(Deuda::falta).reduce(BigDecimal.ZERO, BigDecimal::add);
        pago.setMonto(total);
        if (saldoUsado != null && saldoUsado.compareTo(total) > 0) {
            throw error(HttpStatus.CONFLICT, "El saldo usado es más que el total");
        }
        boolean todoConSaldo = saldoUsado != null && saldoUsado.compareTo(total) == 0;
        if (!todoConSaldo && datos.medio() == null) {
            throw error(HttpStatus.BAD_REQUEST, "Indica si se paga en efectivo o por transferencia");
        }
        pago.setMedio(todoConSaldo ? Pago.Medio.SALDO : datos.medio());
        pago.setRegistradoPor(usuarioRepo.getReferenceById(operadorId));
        pagoRepo.save(pago);
        for (Deuda d : aPagar.values()) {
            if (d.deCampamento()) {
                agregarAbono(d, pago, d.falta());
            }
            d.setEstado(PAGADO);
            d.setPago(pago);
        }

        String conSaldo = "";
        if (saldoUsado != null) {
            // Sin el nombre del hermano: el otro apoderado puede no estar a cargo de él
            saldoService.usar(duenio, saldoUsado,
                    "Pagó " + describir(aPagar.values()) + (deHermano ? " de un hermano o hermana" : ""),
                    pago, pago.getRegistradoPor());
            conSaldo = ", saldo usado " + saldoUsado.stripTrailingZeros().toPlainString()
                    + " del beneficiario " + duenio;
        }

        String persona = beneficiarioId != null ? "beneficiario " + beneficiarioId : "usuario " + usuarioId;
        registroService.registrar(pago.getRegistradoPor(), rol, "REGISTRAR_PAGO",
                "pago " + pago.getId() + ", " + persona + ", deudas " + aPagar.keySet()
                        + ", total " + pago.getMonto().stripTrailingZeros().toPlainString() + conSaldo);
        return new PagoResponse(pago.getId(), pago.getFecha(), pago.getMonto(), pago.getMedio(),
                aPagar.values().stream().map(DeudaResponse::de).toList());
    }

    @Transactional
    public void anular(Long pagoId, String motivo, Long operadorId, String rol) {
        valorRepo.bloquearValores();
        // Un pago anulado o inexistente no tiene deudas, así que no hay a quién bloquear
        Long beneficiarioId = deudaRepo.beneficiarioDelPago(pagoId).orElse(null);
        Long usuarioId = deudaRepo.usuarioDelPago(pagoId).orElse(null);
        // Además del que debía, los dueños del saldo que ese pago usó o creó, todos juntos por id
        Set<Long> aBloquear = new TreeSet<>(movimientoRepo.beneficiariosDelPago(pagoId));
        if (beneficiarioId != null) {
            aBloquear.add(beneficiarioId);
        }
        if (usuarioId != null) {
            bloquear(null, usuarioId);
        } else {
            beneficiarioRepo.findConBloqueoByIdInOrderById(aBloquear);
        }

        Pago pago = pagoRepo.findById(pagoId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El pago no existe"));
        if (pago.getAnuladoFecha() != null) {
            throw error(HttpStatus.CONFLICT, "El pago ya está anulado");
        }
        // Las que completó y las que solo abonó
        List<Deuda> deudas = Stream
                .concat(deudaRepo.findByPagoId(pagoId).stream(), abonoRepo.deudasDe(pagoId).stream())
                .distinct().toList();
        // Una credencial de una temporada terminada quedaría vencida, sin forma de registrarla otra vez
        LocalDate hoy = LocalDate.now(reloj);
        if (deudas.stream().anyMatch(d -> d.getTipo() == TipoDeuda.REGISTRO && d.getVence().isBefore(hoy))) {
            throw error(HttpStatus.CONFLICT,
                    "La temporada de esa credencial ya terminó, el pago no se puede anular");
        }
        Optional<String> primerMes = deudas.stream()
                .filter(d -> d.getTipo() == TipoDeuda.CUOTA_MENSUAL)
                .map(Deuda::getMesRef)
                .min(Comparator.naturalOrder());
        if (beneficiarioId != null && primerMes.isPresent()
                && deudaRepo.hayCuotaPosteriorPagadaConOtroPago(beneficiarioId, primerMes.get(), pagoId)) {
            throw error(HttpStatus.CONFLICT, "Primero anula los pagos de las cuotas más nuevas");
        }

        YearMonth actual = YearMonth.now(reloj);
        for (Deuda d : deudas) {
            d.setEstado(PENDIENTE);
            d.setPago(null);
            // Una cuota de un mes que aún no comienza, o una credencial, vuelve con el valor vigente.
            // El pago conserva su total
            if (d.getTipo() == TipoDeuda.REGISTRO) {
                d.setMonto(valorService.vigente(TipoDeuda.REGISTRO, YearMonth.parse(d.getMesRef())));
            }
            if (d.getTipo() == TipoDeuda.CUOTA_MENSUAL) {
                YearMonth mes = YearMonth.parse(d.getMesRef());
                if (mes.isAfter(actual)) {
                    d.setMonto(valorService.vigente(TipoDeuda.CUOTA_MENSUAL, mes));
                }
            }
        }
        pago.setAnuladoPor(usuarioRepo.getReferenceById(operadorId));
        pago.setAnuladoFecha(LocalDateTime.now(reloj));
        pago.setAnuladoMotivo(motivo);

        saldoService.revertir(pago, pago.getAnuladoPor());

        // El pago ya no apunta a sus deudas: los ids quedan solo aquí
        registroService.registrar(pago.getAnuladoPor(), rol, "ANULAR_PAGO",
                "pago " + pagoId + ", deudas " + deudas.stream().map(Deuda::getId).sorted().toList() + ": " + motivo);
    }

    // Paga una parte de lo que falta de un campamento
    @Transactional
    public PagoResponse abonar(Long cobroId, AbonoRequest datos, Long operadorId, String rol) {
        if (datos.medio() == Pago.Medio.SALDO) {
            throw error(HttpStatus.BAD_REQUEST, "El medio es efectivo o transferencia");
        }
        BigDecimal monto = BigDecimal.valueOf(Montos.entero(datos.monto()));

        valorRepo.bloquearValores();
        cobroRepo.findConBloqueoById(cobroId).filter(c -> c.getDirigentes() != null)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El campamento no existe"));
        PersonaCampamentoFila persona = deudaRepo.delCampamento(List.of(cobroId)).stream()
                .filter(p -> p.deudaId().equals(datos.deudaId())).findFirst()
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La deuda no existe"));
        bloquear(persona.beneficiarioId(), persona.usuarioId());

        Deuda deuda = deudaRepo.findById(datos.deudaId()).orElseThrow();
        if (!deuda.getEstado().equals(PENDIENTE)) {
            throw error(HttpStatus.CONFLICT, "Ya está pagado");
        }
        BigDecimal falta = deuda.falta();
        if (monto.compareTo(falta) > 0) {
            throw error(HttpStatus.CONFLICT, "Supera lo que falta: " + falta.stripTrailingZeros().toPlainString());
        }
        Pago pago = new Pago();
        pago.setFecha(LocalDateTime.now(reloj));
        pago.setMonto(monto);
        pago.setMedio(datos.medio());
        pago.setRegistradoPor(usuarioRepo.getReferenceById(operadorId));
        pagoRepo.save(pago);
        agregarAbono(deuda, pago, monto);
        if (monto.compareTo(falta) == 0) {
            deuda.setEstado(PAGADO);
            deuda.setPago(pago);
        }
        registroService.registrar(pago.getRegistradoPor(), rol, "REGISTRAR_ABONO",
                "cobro " + cobroId + ", pago " + pago.getId() + ", "
                        + (persona.beneficiarioId() != null ? "beneficiario " + persona.beneficiarioId()
                        : "usuario " + persona.usuarioId())
                        + ", deudas [" + deuda.getId() + "], monto " + monto);
        return new PagoResponse(pago.getId(), pago.getFecha(), monto, pago.getMedio(), List.of(new DeudaResponse(
                deuda.getId(), deuda.getTipo(), "Parte de " + deuda.getMotivo(), null, monto, BigDecimal.ZERO)));
    }

    private void agregarAbono(Deuda deuda, Pago pago, BigDecimal monto) {
        Abono abono = new Abono();
        abono.setDeuda(deuda);
        abono.setPago(pago);
        abono.setMonto(monto);
        abonoRepo.save(abono);
    }

    // Para ligar un movimiento de saldo al pago recién creado
    public Pago referencia(Long pagoId) {
        return pagoRepo.getReferenceById(pagoId);
    }

    // Los dos en una sola consulta y por id; devuelve si el que paga está activo
    private boolean bloquearHermanos(Long beneficiarioId, Long duenio) {
        Beneficiario quienPaga = beneficiarioRepo.findConBloqueoByIdInOrderById(List.of(beneficiarioId, duenio))
                .stream()
                .filter(b -> b.getId().equals(beneficiarioId)).findFirst()
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El beneficiario no existe"));
        // (*) Usar el saldo de un hermano lo decide el Consejo
        if (!beneficiarioRepo.conSusHermanos(beneficiarioId).contains(duenio)) {
            throw error(HttpStatus.CONFLICT, "Solo se usa su saldo o el de un hermano o hermana");
        }
        return quienPaga.isActivo();
    }

    // "la cuota de noviembre, la credencial y Campamento"
    private String describir(Collection<Deuda> deudas) {
        List<String> partes = deudas.stream().map(d -> switch (d.getTipo()) {
            case CUOTA_MENSUAL -> "la cuota de " + YearMonth.parse(d.getMesRef()).getMonth()
                    .getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es"));
            case REGISTRO -> "la credencial";
            case BENEFICIOS -> d.getMotivo();
        }).toList();
        int ultima = partes.size() - 1;
        return ultima == 0 ? partes.getFirst()
                : String.join(", ", partes.subList(0, ultima)) + " y " + partes.get(ultima);
    }

    // Devuelve si la persona está activa
    private boolean bloquear(Long beneficiarioId, Long usuarioId) {
        if (beneficiarioId != null) {
            return beneficiarioRepo.findConBloqueoById(beneficiarioId)
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El beneficiario no existe"))
                    .isActivo();
        }
        return usuarioRepo.findConBloqueoById(usuarioId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El usuario no existe"))
                .isActivo();
    }

    // Las cuotas futuras hasta ese mes, creando las que falten
    private List<Deuda> adelanto(Long beneficiarioId, boolean activo, String texto) {
        if (beneficiarioId == null) {
            throw error(HttpStatus.BAD_REQUEST, "Solo un beneficiario tiene cuotas que adelantar");
        }
        if (!activo) {
            throw error(HttpStatus.CONFLICT, "Un beneficiario inactivo no puede adelantar cuotas");
        }
        YearMonth hasta = ValorService.leerMes(texto);
        YearMonth actual = YearMonth.now(reloj);
        // El valor puede cambiar en abril, así que solo se adelanta hasta el próximo marzo
        int anio = actual.getMonthValue() <= 3 ? actual.getYear() : actual.getYear() + 1;
        YearMonth maximo = YearMonth.of(anio, Month.MARCH);
        if (!hasta.isAfter(actual) || hasta.isAfter(maximo)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Se adelanta desde el mes siguiente y como máximo hasta " + maximo);
        }
        if (deudaRepo.existsByBeneficiarioIdAndTipoAndMesRefAndEstado(
                beneficiarioId, TipoDeuda.CUOTA_MENSUAL, hasta.toString(), PAGADO)) {
            throw error(HttpStatus.CONFLICT, "La cuota de " + hasta + " ya está pagada");
        }

        YearMonth primera = cobroService.crearCuotasHasta(beneficiarioId, hasta);
        YearMonth siguiente = actual.plusMonths(1);
        String desde = (primera.isBefore(siguiente) ? primera : siguiente).toString();
        return deudaRepo.findByBeneficiarioIdAndEstado(beneficiarioId, PENDIENTE).stream()
                .filter(d -> d.getTipo() == TipoDeuda.CUOTA_MENSUAL)
                .filter(d -> d.getMesRef().compareTo(desde) >= 0 && d.getMesRef().compareTo(hasta.toString()) <= 0)
                .sorted(Comparator.comparing(Deuda::getMesRef))
                .toList();
    }

    // No se paga un mes si queda pendiente uno anterior que no viene en este pago
    private void exigirOrden(Long beneficiarioId, Map<Long, Deuda> aPagar) {
        String ultimo = aPagar.values().stream()
                .filter(d -> d.getTipo() == TipoDeuda.CUOTA_MENSUAL)
                .map(Deuda::getMesRef)
                .max(Comparator.naturalOrder()).orElse("");
        deudaRepo.findByBeneficiarioIdAndEstado(beneficiarioId, PENDIENTE).stream()
                .filter(d -> d.getTipo() == TipoDeuda.CUOTA_MENSUAL && !aPagar.containsKey(d.getId()))
                .map(Deuda::getMesRef)
                .filter(mes -> mes.compareTo(ultimo) < 0)
                .min(Comparator.naturalOrder())
                .ifPresent(mes -> {
                    throw error(HttpStatus.CONFLICT, "Primero hay que pagar la cuota de " + mes);
                });
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
