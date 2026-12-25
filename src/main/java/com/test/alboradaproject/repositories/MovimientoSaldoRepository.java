package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.MovimientoSaldo;
import com.test.alboradaproject.dto.MovimientoFila;
import com.test.alboradaproject.dto.SaldoDetalleResponse;
import com.test.alboradaproject.dto.SaldoNeto;
import com.test.alboradaproject.dto.SaldoResponse;
import com.test.alboradaproject.dto.SaldoUsado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Repository
public interface MovimientoSaldoRepository extends JpaRepository<MovimientoSaldo, Long> {

    @Query("select coalesce(sum(m.monto), 0) from MovimientoSaldo m where m.beneficiario.id = :beneficiarioId")
    BigDecimal saldo(Long beneficiarioId);

    // Todos los que tienen algún movimiento
    @Query("""
            select new com.test.alboradaproject.dto.SaldoResponse(b.id, b.nombre, un.nombre, sum(m.monto))
            from MovimientoSaldo m join m.beneficiario b join b.unidad un
            group by b.id, b.nombre, un.nombre
            order by sum(m.monto) desc, b.nombre, b.id""")
    List<SaldoResponse> saldos();

    @Query("""
            select new com.test.alboradaproject.dto.SaldoDetalleResponse$Movimiento(m.id, m.fecha, m.monto, m.motivo)
            from MovimientoSaldo m where m.beneficiario.id = :beneficiarioId
            order by m.fecha desc, m.id desc""")
    List<SaldoDetalleResponse.Movimiento> deBeneficiario(Long beneficiarioId);

    // Las ventas de esos beneficios y sus anulaciones, en el orden en que pasaron
    @Query("""
            select new com.test.alboradaproject.dto.MovimientoFila(
                c.id, m.beneficiario.id, m.monto, m.motivo, m.fecha, p.id)
            from MovimientoSaldo m join m.cobro c left join m.pago p
            where c.id in :cobroIds
            order by m.id""")
    List<MovimientoFila> deCobros(Collection<Long> cobroIds);

    @Query("select coalesce(sum(m.monto), 0) from MovimientoSaldo m where m.motivo = :motivo")
    BigDecimal totalDe(String motivo);

    boolean existsByCobroId(Long cobroId);

    @Query("select distinct m.beneficiario.id from MovimientoSaldo m where m.pago.id = :pagoId")
    List<Long> beneficiariosDelPago(Long pagoId);

    @Query("""
            select new com.test.alboradaproject.dto.SaldoNeto(m.beneficiario.id, c.id, sum(m.monto))
            from MovimientoSaldo m left join m.cobro c
            where m.pago.id = :pagoId
            group by m.beneficiario.id, c.id
            having sum(m.monto) <> 0""")
    List<SaldoNeto> delPago(Long pagoId);

    // Cuánto saldo se usó en cada uno de esos pagos
    @Query("""
            select new com.test.alboradaproject.dto.SaldoUsado(m.pago.id, -sum(m.monto))
            from MovimientoSaldo m
            where m.pago.id in :pagoIds and m.monto < 0
            group by m.pago.id""")
    List<SaldoUsado> usados(Collection<Long> pagoIds);
}
