package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Abono;
import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.dto.DesgloseResponse;
import com.test.alboradaproject.dto.DeudaFila;
import com.test.alboradaproject.dto.TotalCobro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AbonoRepository extends JpaRepository<Abono, Long> {

    @Query("select a.deuda from Abono a where a.pago.id = :pagoId")
    List<Deuda> deudasDe(Long pagoId);

    // Para la lista de pagos: cada abono como una línea con lo que cubrió ese pago
    @Query("""
            select new com.test.alboradaproject.dto.DeudaFila(
                p.id, b.id, b.nombre, bu.nombre, u.id, u.nombre,
                d.id, d.tipo, concat('Parte de ', d.motivo), d.mesRef, a.monto, d.estado, d.vence, p.fecha, 0bd,
                case when c.dirigentes is not null then c.id end)
            from Abono a join a.deuda d join a.pago p left join d.cobro c
            left join d.beneficiario b left join b.unidad bu
            left join d.usuario u
            where p.id in :pagoIds
            order by d.id""")
    List<DeudaFila> dePagos(Collection<Long> pagoIds);

    @Query("""
            select new com.test.alboradaproject.dto.TotalCobro(d.cobro.id, sum(a.monto))
            from Abono a join a.deuda d
            where a.pago.anuladoFecha is null
            group by d.cobro.id""")
    List<TotalCobro> porCobro();

    @Query("""
            select new com.test.alboradaproject.dto.DesgloseResponse$Abono(a.deuda.id, a.pago.fecha, a.monto,
                a.pago.medio)
            from Abono a
            where a.deuda.id in :deudaIds and a.pago.anuladoFecha is null
            order by a.pago.fecha, a.id""")
    List<DesgloseResponse.Abono> vigentesDe(Collection<Long> deudaIds);
}
