package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Gasto;
import com.test.alboradaproject.domain.entities.Gasto.Estado;
import com.test.alboradaproject.domain.entities.Gasto.SaleDe;
import com.test.alboradaproject.dto.CompraFila;
import com.test.alboradaproject.dto.GastoFila;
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

    @Query("select g.unidad.id from Gasto g where g.id = :id")
    Optional<Long> unidadDe(Long id);

    List<Gasto> findByUnidadIdAndEstadoAndFechaBetween(Long unidadId, Estado estado, LocalDate desde, LocalDate hasta);
}
