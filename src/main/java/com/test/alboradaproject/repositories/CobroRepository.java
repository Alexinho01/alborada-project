package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Cobro;
import com.test.alboradaproject.dto.CobroResumenResponse;
import com.test.alboradaproject.dto.PlanillaResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CobroRepository extends JpaRepository<Cobro, Long> {
    // Solo el id: las unidades se bloquean antes de leer el cobro
    @Query("select c.unidad.id from Cobro c where c.id = :id")
    Optional<Long> unidadDe(Long id);

    @Query("""
            select new com.test.alboradaproject.dto.CobroResumenResponse(
                c.id, c.motivo, c.monto, c.vence, un.nombre, count(d),
                sum(case when d.estado = 'PAGADO' then 1 else 0 end),
                sum(case when d.estado = 'ANULADA' then 1 else 0 end))
            from Deuda d join d.cobro c left join c.unidad un
            group by c.id, c.motivo, c.monto, c.vence, un.nombre
            order by c.id desc
            """)
    List<CobroResumenResponse> listar(Pageable pagina);

    // Los no anulados con plazo entre esas fechas
    @Query("""
            select new com.test.alboradaproject.dto.PlanillaResponse$Columna(c.id, c.motivo, un.nombre)
            from Cobro c left join c.unidad un
            where c.vence >= :desde and c.vence <= :hasta
              and exists (select 1 from Deuda d where d.cobro = c and d.estado <> 'ANULADA')
            order by c.vence, c.id""")
    List<PlanillaResponse.Columna> columnas(LocalDate desde, LocalDate hasta);
}
