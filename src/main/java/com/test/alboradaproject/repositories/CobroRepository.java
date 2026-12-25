package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Cobro;
import com.test.alboradaproject.dto.BeneficioFila;
import com.test.alboradaproject.dto.CobroColumnaFila;
import com.test.alboradaproject.dto.CobroResumenResponse;
import com.test.alboradaproject.dto.PlanillaResponse;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
                sum(case when d.estado = 'ANULADA' then 1 else 0 end),
                case when c.obligatorias is null then false else true end,
                case when c.dirigentes is null then false else true end)
            from Cobro c left join Deuda d on d.cobro = c left join c.unidad un
            group by c.id, c.motivo, c.monto, c.vence, un.nombre, c.obligatorias, c.dirigentes
            order by c.id desc
            """)
    List<CobroResumenResponse> listar(Pageable pagina);

    // Los no anulados con plazo entre esas fechas
    @Query("""
            select new com.test.alboradaproject.dto.PlanillaResponse$Columna(c.id, c.motivo, un.nombre,
                case when c.obligatorias is null then false else true end)
            from Cobro c left join c.unidad un
            where c.vence >= :desde and c.vence <= :hasta
              and exists (select 1 from Deuda d where d.cobro = c and d.estado <> 'ANULADA')
            order by c.vence, c.id""")
    List<PlanillaResponse.Columna> columnas(LocalDate desde, LocalDate hasta);

    // Los extraordinarios no anulados, sin beneficios, para las columnas de la lista de una unidad
    @Query("""
            select new com.test.alboradaproject.dto.CobroColumnaFila(c.id, c.motivo, c.monto, un.nombre)
            from Cobro c left join c.unidad un
            where c.valorVenta is null and c.vence >= :desde and c.vence <= :hasta
              and (:todo = true or un.id is null or un.id = :unidadId)
              and exists (select 1 from Deuda d where d.cobro = c and d.estado <> 'ANULADA')
            order by c.vence, c.id""")
    List<CobroColumnaFila> deLaLista(boolean todo, Long unidadId, LocalDate desde, LocalDate hasta);

    @EntityGraph(attributePaths = "evento")
    List<Cobro> findByDirigentesNotNullOrderByIdDesc();

    boolean existsByEventoId(Long eventoId);

    boolean existsByEventoIdAndIdNot(Long eventoId, Long id);

    boolean existsByIdAndEventoId(Long id, Long eventoId);

    boolean existsByIdAndDirigentesNotNull(Long id);

    @Query("select count(c) > 0 from Cobro c where c.id = :id and c.obligatorias is not null")
    boolean esBeneficio(Long id);

    // Con bloqueo: anotar, corregir y anular un beneficio se hacen en fila
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Cobro> findConBloqueoById(Long id);

    // Uno sin obligatorias no tiene deudas que delaten el repetido
    @Query("""
            select count(c) > 0 from Cobro c
            where c.obligatorias = 0 and c.vence = :vence and lower(c.motivo) = lower(:motivo) and c.id <> :cobroId
              and (:todo = true or c.unidad is null or c.unidad.id = :unidadId)""")
    boolean hayBeneficioSinDeudas(boolean todo, Long unidadId, LocalDate vence, String motivo, long cobroId);

    @Query("""
            select new com.test.alboradaproject.dto.BeneficioFila(
                c.id, c.motivo, c.valorVenta, c.obligatorias, c.vence, un.nombre)
            from Cobro c left join c.unidad un
            where c.obligatorias is not null
            order by c.id desc""")
    List<BeneficioFila> beneficios(Pageable pagina);

    @Query("""
            select new com.test.alboradaproject.dto.BeneficioFila(
                c.id, c.motivo, c.valorVenta, c.obligatorias, c.vence, un.nombre)
            from Cobro c left join c.unidad un
            where c.id = :id and c.obligatorias is not null""")
    Optional<BeneficioFila> beneficio(Long id);
}
