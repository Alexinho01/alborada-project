package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.dto.CredencialResponse;
import com.test.alboradaproject.dto.DeudaBeneficioFila;
import com.test.alboradaproject.dto.DeudaFila;
import com.test.alboradaproject.dto.PersonaCampamentoFila;
import com.test.alboradaproject.dto.PlanillaFila;
import com.test.alboradaproject.dto.UnidadTotal;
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

    List<Deuda> findByBeneficiarioId(Long beneficiarioId);
    List<Deuda> findByBeneficiarioIdAndEstado(Long beneficiarioId, String estado);
    List<Deuda> findByUsuarioIdAndEstado(Long usuarioId, String estado);
    List<Deuda> findByBeneficiarioIdAndIdIn(Long beneficiarioId, Collection<Long> ids);
    List<Deuda> findByUsuarioIdAndIdIn(Long usuarioId, Collection<Long> ids);
    List<Deuda> findByPagoId(Long pagoId);

    boolean existsByBeneficiarioIdAndTipoAndMesRefAndEstado(Long beneficiarioId, TipoDeuda tipo,
                                                            String mesRef, String estado);

    // Solo el id: la persona se bloquea antes de leer el pago y sus deudas
    @Query("""
            select distinct d.beneficiario.id from Deuda d
            where d.pago.id = :pagoId or exists (select 1 from Abono a where a.deuda = d and a.pago.id = :pagoId)""")
    Optional<Long> beneficiarioDelPago(Long pagoId);

    @Query("""
            select distinct d.usuario.id from Deuda d
            where d.pago.id = :pagoId or exists (select 1 from Abono a where a.deuda = d and a.pago.id = :pagoId)""")
    Optional<Long> usuarioDelPago(Long pagoId);

    // Las de los pagos anulados: ya no apuntan al pago y sus ids salen del registro
    @Query("""
            select new com.test.alboradaproject.dto.DeudaFila(
                p.id, b.id, b.nombre, bu.nombre, u.id, u.nombre,
                d.id, d.tipo, d.motivo, d.mesRef, d.monto, d.estado, d.vence, p.fecha,
                d.abonado, case when c.dirigentes is not null then c.id end)
            from Deuda d left join d.pago p
            left join d.beneficiario b left join b.unidad bu
            left join d.usuario u left join d.cobro c
            where d.id in :ids
            order by d.id""")
    List<DeudaFila> porIds(Collection<Long> ids);

    // Quiénes van a esos campamentos
    @Query("""
            select new com.test.alboradaproject.dto.PersonaCampamentoFila(
                d.cobro.id, d.id, b.id, b.nombre, bu.nombre, u.id, u.nombre, d.monto, d.abonado, d.estado)
            from Deuda d left join d.beneficiario b left join b.unidad bu left join d.usuario u
            where d.cobro.id in :cobroIds and d.estado <> 'ANULADA'
            order by bu.id nulls last, b.nombre, u.nombre, d.id""")
    List<PersonaCampamentoFila> delCampamento(Collection<Long> cobroIds);

    @Query("""
            select count(d) > 0 from Deuda d
            where d.beneficiario.id = :beneficiarioId
              and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL
              and d.mesRef > :mesRef and d.pago.id <> :pagoId""")
    boolean hayCuotaPosteriorPagadaConOtroPago(Long beneficiarioId, String mesRef, Long pagoId);

    // Algún beneficiario ya debe o pagó algo igual, sin contar lo anulado ni el cobro que se está corrigiendo
    @Query("""
            select count(d) > 0 from Deuda d left join d.cobro c
            where d.beneficiario.id in :beneficiarioIds
              and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.BENEFICIOS
              and d.estado <> 'ANULADA' and d.vence = :vence and lower(d.motivo) = lower(:motivo)
              and (c.id is null or c.id <> :cobroId)""")
    boolean hayCobroIgual(Collection<Long> beneficiarioIds, LocalDate vence, String motivo, long cobroId);

    @Query("select d.beneficiario.id from Deuda d where d.cobro.id = :cobroId")
    List<Long> beneficiariosDelCobro(Long cobroId);

    List<Deuda> findByCobroId(Long cobroId);

    // Solo el id: la persona se bloquea antes de leer la deuda
    @Query("""
            select d.usuario.id from Deuda d
            where d.id = :deudaId and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO""")
    Optional<Long> usuarioDeLaCredencial(Long deudaId);

    @Modifying
    @Query("""
            update Deuda d set d.estado = 'PENDIENTE', d.monto = :monto
            where d.usuario.id = :usuarioId and d.mesRef = :temporada and d.estado = 'ANULADA'
              and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO""")
    int reactivarCredencial(Long usuarioId, String temporada, BigDecimal monto);

    @Modifying
    @Query("""
            update Deuda d set d.monto = :monto
            where d.estado = 'PENDIENTE' and d.mesRef = :temporada and d.monto <> :monto
              and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO""")
    int cambiarCredencialesPendientes(String temporada, BigDecimal monto);

    // Lo pagado no se toca: la condición va en la misma consulta que cambia el monto
    @Modifying
    @Query("""
            update Deuda d set d.monto = :monto
            where d.estado = 'PENDIENTE' and d.mesRef >= :desde and d.mesRef < :hasta and d.monto <> :monto
              and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL""")
    int cambiarCuotasPendientes(String desde, String hasta, BigDecimal monto);

    // Proyecciones y no entidades, para que las listas no hagan una consulta por fila
    @Query("""
            select new com.test.alboradaproject.dto.DeudaFila(
                p.id, b.id, b.nombre, bu.nombre, u.id, u.nombre,
                d.id, d.tipo, d.motivo, d.mesRef, d.monto, d.estado, d.vence, p.fecha,
                d.abonado, case when c.dirigentes is not null then c.id end)
            from Deuda d left join d.pago p
            left join d.beneficiario b left join b.unidad bu
            left join d.usuario u left join d.cobro c
            where d.usuario.id = :usuarioId
            order by d.vence, d.id""")
    List<DeudaFila> deUsuario(Long usuarioId);

    @Query("""
            select new com.test.alboradaproject.dto.DeudaFila(
                p.id, b.id, b.nombre, bu.nombre, u.id, u.nombre,
                d.id, d.tipo, d.motivo, d.mesRef, d.monto, d.estado, d.vence, p.fecha,
                d.abonado, case when c.dirigentes is not null then c.id end)
            from Deuda d left join d.pago p
            left join d.beneficiario b left join b.unidad bu
            left join d.usuario u left join d.cobro c
            where d.beneficiario.id = :beneficiarioId
            order by d.vence, d.id""")
    List<DeudaFila> deBeneficiario(Long beneficiarioId);

    @Query("""
            select new com.test.alboradaproject.dto.DeudaFila(
                p.id, b.id, b.nombre, bu.nombre, u.id, u.nombre,
                d.id, d.tipo, d.motivo, d.mesRef, d.monto, d.estado, d.vence, p.fecha,
                d.abonado, case when c.dirigentes is not null then c.id end)
            from Deuda d left join d.pago p
            left join d.beneficiario b left join b.unidad bu
            left join d.usuario u left join d.cobro c
            where d.pago.id in :pagoIds and c.dirigentes is null
            order by d.id""")
    List<DeudaFila> dePagos(Collection<Long> pagoIds);

    @Query("""
            select new com.test.alboradaproject.dto.DeudaFila(
                p.id, b.id, b.nombre, bu.nombre, u.id, u.nombre,
                d.id, d.tipo, d.motivo, d.mesRef, d.monto, d.estado, d.vence, p.fecha,
                d.abonado, case when c.dirigentes is not null then c.id end)
            from Deuda d left join d.pago p
            left join d.beneficiario b left join b.unidad bu
            left join d.usuario u left join d.cobro c
            where d.estado = 'PENDIENTE' and d.vence < :hoy and (:todo = true or bu.id = :unidadId)
              and b.id is not null
              and d.tipo <> com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO
            order by d.vence, d.id""")
    List<DeudaFila> atrasadas(LocalDate hoy, boolean todo, Long unidadId);

    @Query("""
            select new com.test.alboradaproject.dto.DeudaBeneficioFila(
                d.cobro.id, d.beneficiario.id, d.id, d.monto, d.estado, p.medio, p.fecha, p.id)
            from Deuda d left join d.pago p
            where d.cobro.id in :cobroIds and d.beneficiario is not null""")
    List<DeudaBeneficioFila> deBeneficios(Collection<Long> cobroIds);

    // Las cuotas pagadas cuentan para la unidad en que estaba la persona el día del pago:
    // la del primer cambio de unidad desde ese día, o la de hoy si no hubo
    @Query("""
            select new com.test.alboradaproject.dto.UnidadTotal(t.unidadId, sum(t.monto))
            from (select coalesce(
                      (select c.unidad.id from Cambio c
                       where c.beneficiario = b and c.desde >= cast(p.fecha as LocalDate)
                         and c.tipo = com.test.alboradaproject.domain.entities.Cambio.Tipo.UNIDAD
                         and c.estado = com.test.alboradaproject.domain.entities.Cambio.Estado.ACEPTADO
                       order by c.desde, c.id limit 1),
                      b.unidad.id) as unidadId, d.monto as monto
                  from Deuda d join d.beneficiario b left join d.pago p
                  where d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL
                    and d.estado = 'PAGADO'
                    and coalesce(d.mesRef, '') >= :primerMes and coalesce(d.mesRef, '') <= :ultimoMes) t
            group by t.unidadId""")
    List<UnidadTotal> cuotasPagadasPorUnidad(String primerMes, String ultimoMes);

    // Lo obligatorio de los beneficios no se reparte: es del grupo
    @Query("""
            select coalesce(sum(d.monto), 0) from Deuda d join d.cobro c
            where d.estado = 'PAGADO' and c.valorVenta is not null""")
    BigDecimal obligatorioPagado();

    // Lo que muestra la planilla: las cuotas del año, la credencial de la temporada y esos cobros
    @Query("""
            select new com.test.alboradaproject.dto.PlanillaFila(
                b.id, u.id, d.id, d.tipo, d.mesRef, c.id, d.monto, d.estado, d.vence, p.medio, d.abonado)
            from Deuda d left join d.beneficiario b left join d.usuario u
            left join d.cobro c left join d.pago p
            where d.estado <> 'ANULADA' and (
                d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL
                    and d.mesRef >= :primerMes and d.mesRef <= :ultimoMes
                or d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO and d.mesRef = :temporada
                or c.id in :cobroIds)
            order by d.vence, d.id""")
    List<PlanillaFila> planilla(String primerMes, String ultimoMes, String temporada, Collection<Long> cobroIds);

    @Query("""
            select distinct substring(d.mesRef, 1, 4) from Deuda d
            where d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.CUOTA_MENSUAL""")
    List<String> aniosConCuotas();

    @Query("""
            select new com.test.alboradaproject.dto.CredencialResponse(d.id, u.id, u.nombre, d.estado, d.vence)
            from Deuda d join d.usuario u
            where d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO and d.mesRef = :temporada
            order by u.nombre, d.id""")
    List<CredencialResponse> credenciales(String temporada);
}
