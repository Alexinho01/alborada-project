package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.Formula;

import java.time.LocalDate;

@Entity
@Table(name = "deudas", uniqueConstraints = {
        @UniqueConstraint(name = "deudas_beneficiario_tipo_mes", columnNames = {"beneficiario_id", "tipo", "mes_ref"}),
        @UniqueConstraint(name = "deudas_usuario_tipo_mes", columnNames = {"usuario_id", "tipo", "mes_ref"})
})
@Check(name = "deudas_un_deudor", constraints = "(beneficiario_id is null) <> (usuario_id is null)")
@Data
public class Deuda {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public enum TipoDeuda {
        REGISTRO, CUOTA_MENSUAL, BENEFICIOS
    }

    @Enumerated(EnumType.STRING)
    private TipoDeuda tipo;

    @Column(precision = 10, scale = 2, nullable = false)
    private java.math.BigDecimal monto;

    @Column(nullable = false, length = 20)
    private String estado; // "PENDIENTE", "PAGADO", "ANULADA", "PERDONADA"

    @Column(name = "mes_ref", length = 7) // Formato "2026-01"
    private String mesRef;

    @Column(columnDefinition = "text")
    private String motivo;

    @Column(nullable = false)
    private LocalDate vence;

    // La deuda es de un beneficiario o de un usuario, nunca de ambos
    public static final String CREDENCIAL_VENCIDA = "La credencial de esa temporada ya venció";

    // No se guarda: la credencial sin pagar al pasar su plazo deja de cobrarse y ya no es deuda
    public static boolean credencialVencida(TipoDeuda tipo, String estado, LocalDate vence, LocalDate hoy) {
        return tipo == TipoDeuda.REGISTRO && estado.equals("PENDIENTE") && vence.isBefore(hoy);
    }

    @ManyToOne
    @JoinColumn(name = "beneficiario_id")
    private Beneficiario beneficiario;

    @ManyToOne
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne
    @JoinColumn(name = "pago_id")
    private Pago pago;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cobro_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Cobro cobro;

    // Lo cubierto por abonos de pagos vigentes; solo las deudas de un campamento tienen
    @Formula("""
            (select coalesce(sum(a.monto), 0) from abonos a join pagos p on p.id = a.pago_id
             where a.deuda_id = id and p.anulado_fecha is null)""")
    @Setter(AccessLevel.NONE)
    private java.math.BigDecimal abonado;

    public java.math.BigDecimal getAbonado() {
        return abonado == null ? java.math.BigDecimal.ZERO : abonado;
    }

    public java.math.BigDecimal falta() {
        return monto.subtract(getAbonado());
    }

    public boolean deCampamento() {
        return cobro != null && cobro.getDirigentes() != null;
    }
}
