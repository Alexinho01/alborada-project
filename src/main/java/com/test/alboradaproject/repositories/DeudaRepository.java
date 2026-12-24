package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeudaRepository extends JpaRepository<Deuda, Long> {

    // "on conflict do nothing": si ya existe, aunque la esté creando otro proceso, devuelve 0 sin fallar
    @Modifying
    @Query(value = """
            insert into deudas (tipo, monto, estado, mes_ref, vence, beneficiario_id)
            values (:tipo, :monto, 'PENDIENTE', :mesRef, :vence, :beneficiarioId)
            on conflict do nothing""", nativeQuery = true)
    int crearDeBeneficiario(Long beneficiarioId, String tipo, BigDecimal monto, String mesRef, LocalDate vence);

    @Modifying
    @Query(value = """
            insert into deudas (tipo, monto, estado, mes_ref, vence, usuario_id)
            values (:tipo, :monto, 'PENDIENTE', :mesRef, :vence, :usuarioId)
            on conflict do nothing""", nativeQuery = true)
    int crearDeUsuario(Long usuarioId, String tipo, BigDecimal monto, String mesRef, LocalDate vence);

    @Query("""
            select max(d.mesRef) from Deuda d
            where d.beneficiario.id = :beneficiarioId
              and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL""")
    String ultimaCuota(Long beneficiarioId);

    List<Deuda> findByBeneficiarioIdAndEstado(Long beneficiarioId, String estado);
    List<Deuda> findByUsuarioIdAndEstado(Long usuarioId, String estado);
    List<Deuda> findByBeneficiarioIdAndIdIn(Long beneficiarioId, Collection<Long> ids);
    List<Deuda> findByUsuarioIdAndIdIn(Long usuarioId, Collection<Long> ids);
    List<Deuda> findByPagoId(Long pagoId);

    boolean existsByBeneficiarioIdAndTipoAndMesRefAndEstado(Long beneficiarioId, TipoDeuda tipo,
                                                            String mesRef, String estado);

    // Solo el id: la persona se bloquea antes de leer el pago y sus deudas
    @Query("select distinct d.beneficiario.id from Deuda d where d.pago.id = :pagoId")
    Optional<Long> beneficiarioDelPago(Long pagoId);

    @Query("select distinct d.usuario.id from Deuda d where d.pago.id = :pagoId")
    Optional<Long> usuarioDelPago(Long pagoId);

    @Query("""
            select count(d) > 0 from Deuda d
            where d.beneficiario.id = :beneficiarioId
              and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL
              and d.mesRef > :mesRef and d.pago.id <> :pagoId""")
    boolean hayCuotaPosteriorPagadaConOtroPago(Long beneficiarioId, String mesRef, Long pagoId);
}
