package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.dto.PlanillaResponse.*;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.CobroRepository;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.MovimientoSaldoRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// La planilla del tesorero: quién debe y quién pagó, sin datos personales
@Service
@Transactional(readOnly = true)
public class PlanillaService {

    @Autowired
    private Clock reloj;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

    @Autowired
    private DineroService dineroService;

    public PlanillaResponse planilla(Integer pedido) {
        LocalDate hoy = LocalDate.now(reloj);
        int anio = pedido == null ? hoy.getYear() : pedido;
        // En el año en curso, de enero a marzo sigue la temporada anterior
        int inicio = anio == hoy.getYear() && hoy.getMonthValue() <= 3 ? anio - 1 : anio;
        String temporada = YearMonth.of(inicio, Month.APRIL).toString();

        List<Integer> anios = Stream.concat(deudaRepo.aniosConCuotas().stream().map(Integer::valueOf),
                Stream.of(hoy.getYear())).distinct().sorted().toList();
        List<Columna> cobros = cobroRepo.columnas(LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31));
        List<PlanillaFila> filas = deudaRepo.planilla(anio + "-01", anio + "-12", temporada,
                cobros.stream().map(Columna::id).toList());

        Map<Long, List<PlanillaFila>> deBeneficiarios = filas.stream().filter(f -> f.beneficiarioId() != null)
                .collect(Collectors.groupingBy(PlanillaFila::beneficiarioId));
        Map<Long, List<PlanillaFila>> deUsuarios = filas.stream().filter(f -> f.usuarioId() != null)
                .collect(Collectors.groupingBy(PlanillaFila::usuarioId));
        // Atrasado de cualquier año, con el mismo criterio que la lista de atrasados
        Map<Long, BigDecimal> atrasados = deudaRepo.atrasadas(hoy, true, null).stream()
                .collect(Collectors.toMap(DeudaFila::beneficiarioId, DeudaFila::falta, BigDecimal::add));

        Map<Long, BigDecimal> saldos = movimientoRepo.saldos().stream()
                .collect(Collectors.toMap(SaldoResponse::beneficiarioId, SaldoResponse::saldo));

        List<BeneficiarioFila> beneficiarios = beneficiarioRepo.paraPlanilla();
        List<Persona> personas = new ArrayList<>();
        for (BeneficiarioFila b : beneficiarios) {
            // Un inactivo sigue mientras deba algo, aunque sea de otro año, o tenga saldo
            BigDecimal saldo = saldos.getOrDefault(b.id(), BigDecimal.ZERO);
            if (b.activo() || deBeneficiarios.containsKey(b.id()) || atrasados.containsKey(b.id())
                    || saldo.signum() > 0) {
                personas.add(new Persona(b.id(), null, b.nombre(), b.unidad(), TipoPersona.BENEFICIARIO, b.activo(),
                        atrasados.getOrDefault(b.id(), BigDecimal.ZERO), saldo,
                        celdas(deBeneficiarios.get(b.id()), hoy)));
            }
        }
        usuarioRepo.cuentas(deUsuarios.keySet()).stream()
                .collect(Collectors.groupingBy(CuentaFila::id))
                .forEach((id, roles) -> personas.add(cuenta(roles, celdas(deUsuarios.get(id), hoy))));
        Collator porNombre = Collator.getInstance(Locale.forLanguageTag("es"));
        personas.sort(Comparator.comparing(Persona::nombre, porNombre)
                .thenComparing(Persona::beneficiarioId, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Persona::usuarioId, Comparator.nullsLast(Comparator.naturalOrder())));

        return new PlanillaResponse(anio, anios, temporada, cobros, personas, reparto(beneficiarios, deBeneficiarios),
                dineroService.calcular());
    }

    public List<OpcionResponse> posiblesCredenciales() {
        YearMonth temporada = CobroService.temporada(LocalDate.now(reloj));
        return temporada == null ? List.of() : usuarioRepo.sinCredencial(temporada.toString());
    }

    private Persona cuenta(List<CuentaFila> roles, List<Celda> deudas) {
        CuentaFila cuenta = roles.getFirst();
        boolean deUnidad = roles.stream()
                .anyMatch(r -> Set.of("ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD").contains(r.rol()));
        boolean dirigente = deUnidad || roles.stream()
                .anyMatch(r -> Set.of("ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO").contains(r.rol()));
        return new Persona(null, cuenta.id(), cuenta.nombre(), deUnidad ? cuenta.unidad() : null,
                dirigente ? TipoPersona.DIRIGENTE : TipoPersona.APODERADO, cuenta.activo(), BigDecimal.ZERO,
                BigDecimal.ZERO, deudas);
    }

    private List<Celda> celdas(List<PlanillaFila> filas, LocalDate hoy) {
        if (filas == null) {
            return List.of();
        }
        return filas.stream().map(f -> {
            boolean vencida = Deuda.credencialVencida(f.tipo(), f.estado(), f.vence(), hoy);
            return new Celda(f.id(), f.tipo(), f.mes(), f.cobroId(), f.monto(), vencida ? "VENCIDA" : f.estado(),
                    !vencida && f.estado().equals("PENDIENTE") && f.vence().isBefore(hoy), f.medio(), f.abonado());
        }).toList();
    }

    // Las cuotas pagadas del año, según la unidad en que está hoy cada beneficiario
    private List<Reparto> reparto(List<BeneficiarioFila> beneficiarios, Map<Long, List<PlanillaFila>> deudas) {
        Map<String, BigDecimal> totales = new HashMap<>();
        for (BeneficiarioFila b : beneficiarios) {
            deudas.getOrDefault(b.id(), List.of()).stream()
                    .filter(f -> f.tipo() == TipoDeuda.CUOTA_MENSUAL && f.estado().equals("PAGADO"))
                    .forEach(f -> totales.merge(b.unidad(), f.monto(), BigDecimal::add));
        }
        return unidadRepo.findAll(Sort.by("id")).stream()
                .map(Unidad::getNombre)
                .map(unidad -> repartir(unidad, totales.getOrDefault(unidad, BigDecimal.ZERO)))
                .toList();
    }

    // Los porcentajes los define el Consejo (*): hoy un tercio para formación y otro para la unidad,
    // sin decimales, y el resto para el grupo
    static Reparto repartir(String unidad, BigDecimal total) {
        BigDecimal tercio = total.divide(BigDecimal.valueOf(3), 0, RoundingMode.DOWN);
        return new Reparto(unidad, total, total.subtract(tercio.add(tercio)), tercio, tercio);
    }
}
