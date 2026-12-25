package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Gasto.SaleDe;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.dto.CajaResponse;
import com.test.alboradaproject.dto.DineroResponse;
import com.test.alboradaproject.dto.PlanillaResponse.Reparto;
import com.test.alboradaproject.dto.UnidadTotal;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.GastoRepository;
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

    public DineroResponse calcular() {
        Map<Long, BigDecimal> cuotas = deudaRepo.cuotasPagadasPorUnidad().stream()
                .collect(Collectors.toMap(UnidadTotal::unidadId, UnidadTotal::total));
        long grupo = deudaRepo.obligatorioPagado().longValue();
        long formacion = 0;
        List<DineroResponse.Unidad> unidades = new ArrayList<>();
        for (Unidad unidad : unidadRepo.findAll(Sort.by("id"))) {
            Reparto reparto = PlanillaService.repartir(unidad.getNombre(),
                    cuotas.getOrDefault(unidad.getId(), BigDecimal.ZERO));
            grupo += reparto.grupo().longValue();
            formacion += reparto.formacion().longValue();
            long recaudado = reparto.parteUnidad().longValue();
            long gastado = transferenciaRepo.transferido(unidad.getId());
            unidades.add(new DineroResponse.Unidad(unidad.getId(), unidad.getNombre(), recaudado, gastado,
                    recaudado - gastado));
        }
        return new DineroResponse(CajaResponse.de(grupo, gastoRepo.gastado(SaleDe.GRUPO)),
                CajaResponse.de(formacion, gastoRepo.gastado(SaleDe.FORMACION)), unidades);
    }

    public DineroResponse.Unidad deUnidad(Long unidadId) {
        return calcular().unidades().stream().filter(u -> u.unidadId().equals(unidadId)).findFirst().orElseThrow();
    }
}
