package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Gasto.SaleDe;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.dto.CajaResponse;
import com.test.alboradaproject.dto.DineroResponse;
import com.test.alboradaproject.dto.PlanillaResponse.Reparto;
import com.test.alboradaproject.dto.TotalCobro;
import com.test.alboradaproject.dto.UnidadTotal;
import com.test.alboradaproject.repositories.AbonoRepository;
import com.test.alboradaproject.repositories.MovimientoSaldoRepository;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.GastoRepository;
import com.test.alboradaproject.repositories.SolicitudRepository;
import com.test.alboradaproject.repositories.TransferenciaRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// El único lugar donde se calcula cuánto queda
@Service
@Transactional(readOnly = true)
public class DineroService {

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private GastoRepository gastoRepo;

    @Autowired
    private TransferenciaRepository transferenciaRepo;

    @Autowired
    private SolicitudRepository solicitudRepo;

    @Autowired
    private AbonoRepository abonoRepo;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

    // La caja de un campamento es lo que juntó menos lo que gastó, y no entra al reparto
    public Map<Long, Long> juntadoPorCobro() {
        return porCobro(abonoRepo.porCobro());
    }

    public Map<Long, Long> gastadoPorCobro() {
        return porCobro(gastoRepo.porCobro());
    }

    private Map<Long, Long> porCobro(List<TotalCobro> totales) {
        return totales.stream().collect(Collectors.toMap(TotalCobro::cobroId, t -> t.total().longValueExact()));
    }

    // Lo que el grupo está poniendo en los campamentos que gastaron más de lo que juntaron
    private long enContra() {
        Map<Long, Long> juntado = juntadoPorCobro();
        return gastadoPorCobro().entrySet().stream()
                .mapToLong(g -> Math.max(0, g.getValue() - juntado.getOrDefault(g.getKey(), 0L)))
                .sum();
    }

    public DineroResponse calcular() {
        Map<Long, BigDecimal> cuotas = deudaRepo.cuotasPagadasPorUnidad("", "9999-99").stream()
                .collect(Collectors.toMap(UnidadTotal::unidadId, UnidadTotal::total));
        // El saldo de quien se retiró salió de su cuenta y entra al grupo
        long grupo = deudaRepo.obligatorioPagado().longValue()
                - movimientoRepo.totalDe(SaldoService.RETIRO).longValue();
        long formacion = 0;
        long aportes = 0;
        List<DineroResponse.Unidad> unidades = new ArrayList<>();
        for (Unidad unidad : unidadRepo.findAll(Sort.by("id"))) {
            Reparto reparto = PlanillaService.repartir(unidad.getNombre(),
                    cuotas.getOrDefault(unidad.getId(), BigDecimal.ZERO));
            grupo += reparto.grupo().longValue();
            formacion += reparto.formacion().longValue();
            long recaudado = reparto.parteUnidad().longValue();
            long gastado = transferenciaRepo.transferido(unidad.getId());
            long aporte = solicitudRepo.aportado(unidad.getId());
            aportes += aporte;
            unidades.add(new DineroResponse.Unidad(unidad.getId(), unidad.getNombre(), recaudado, gastado,
                    recaudado + aporte - gastado, aporte));
        }
        return new DineroResponse(CajaResponse.de(grupo, gastoRepo.gastado(SaleDe.GRUPO) + enContra(), aportes),
                CajaResponse.de(formacion, gastoRepo.gastado(SaleDe.FORMACION), 0), unidades);
    }

    public DineroResponse.Unidad deUnidad(Long unidadId) {
        return calcular().unidades().stream().filter(u -> u.unidadId().equals(unidadId)).findFirst().orElseThrow();
    }
}
