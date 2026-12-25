package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Gasto;
import com.test.alboradaproject.domain.entities.Gasto.Estado;
import com.test.alboradaproject.domain.entities.Gasto.SaleDe;
import com.test.alboradaproject.dto.CampamentoResponse;
import com.test.alboradaproject.dto.CompraFila;
import com.test.alboradaproject.dto.TotalCobro;
import com.test.alboradaproject.dto.GastoFila;
import com.test.alboradaproject.dto.PendienteFila;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface GastoRepository extends JpaRepository<Gasto, Long> {

    @Query("""
            select new com.test.alboradaproject.dto.CompraFila(g.id, g.fecha, g.que, g.paraQue, g.monto, g.estado,
                g.motivo, u.nombre)
            from Gasto g join g.usuario u
            where g.saleDe = com.test.alboradaproject.domain.entities.Gasto.SaleDe.UNIDAD
              and g.unidad.id = :unidadId and g.fecha >= :desde and g.fecha <= :hasta
            order by g.fecha, g.id""")
    List<CompraFila> compras(Long unidadId, LocalDate desde, LocalDate hasta);

    // Por unidad y mes, lo que todavía no se transfiere. Las rechazadas no tienen transferencia aunque
    // su mes esté cerrado: por eso se busca la del mes
    @Query("""
            select new com.test.alboradaproject.dto.PendienteFila(un.id, un.nombre,
                year(g.fecha), month(g.fecha), count(g),
                sum(case when g.estado <> com.test.alboradaproject.domain.entities.Gasto.Estado.RECHAZADO
                    then g.monto else 0L end),
                sum(case when g.estado = com.test.alboradaproject.domain.entities.Gasto.Estado.POR_REVISAR
                    then 1L else 0L end))
            from Gasto g join g.unidad un
            where g.saleDe = com.test.alboradaproject.domain.entities.Gasto.SaleDe.UNIDAD
              and not exists (select 1 from Transferencia t
                              where t.unidad = un and t.mes = function('to_char', g.fecha, 'YYYY-MM'))
            group by un.id, un.nombre, year(g.fecha), month(g.fecha)
            order by year(g.fecha), month(g.fecha), un.id""")
    List<PendienteFila> pendientes();

    // Las del grupo y de formación
    @Query("""
            select new com.test.alboradaproject.dto.GastoFila(g.id, g.fecha, g.que, g.paraQue, g.monto, g.saleDe,
                g.estado, g.motivo, u.nombre)
            from Gasto g join g.usuario u
            where g.saleDe in (com.test.alboradaproject.domain.entities.Gasto.SaleDe.GRUPO,
                com.test.alboradaproject.domain.entities.Gasto.SaleDe.FORMACION)
            order by g.fecha desc, g.id desc""")
    List<GastoFila> delTesorero();

    @Query("""
            select coalesce(sum(g.monto), 0) from Gasto g
            where g.saleDe = :saleDe
              and g.estado <> com.test.alboradaproject.domain.entities.Gasto.Estado.ANULADO""")
    long gastado(SaleDe saleDe);

    boolean existsByCostoId(Long costoId);

    @Query("""
            select new com.test.alboradaproject.dto.CampamentoResponse$Gasto(g.id, g.costo.id, g.fecha, g.que,
                g.paraQue, g.monto, g.estado, g.motivo, u.nombre)
            from Gasto g join g.usuario u
            where g.saleDe = com.test.alboradaproject.domain.entities.Gasto.SaleDe.COBRO and g.cobro.id = :cobroId
            order by g.fecha, g.id""")
    List<CampamentoResponse.Gasto> delCampamento(Long cobroId);

    @Query("""
            select new com.test.alboradaproject.dto.TotalCobro(g.cobro.id, sum(cast(g.monto as BigDecimal)))
            from Gasto g
            where g.saleDe = com.test.alboradaproject.domain.entities.Gasto.SaleDe.COBRO
              and g.estado <> com.test.alboradaproject.domain.entities.Gasto.Estado.ANULADO
            group by g.cobro.id""")
    List<TotalCobro> porCobro();

    @Query("select g.unidad.id from Gasto g where g.id = :id")
    Optional<Long> unidadDe(Long id);

    List<Gasto> findByUnidadIdAndEstadoAndFechaBetween(Long unidadId, Estado estado, LocalDate desde, LocalDate hasta);
}
