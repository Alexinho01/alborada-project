package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Deuda;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;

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
}
