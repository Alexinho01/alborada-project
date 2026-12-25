package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Sin montos por línea: una deuda anulada puede haber cambiado de valor después
public record PagoAnuladoResponse(Long id, LocalDateTime fecha, BigDecimal total, Medio medio,
                                  Long beneficiarioId, Long usuarioId, String nombre, String unidad,
                                  List<Pagado> deudas, String anuladoPor, LocalDateTime anuladoFecha,
                                  String motivo) {

    public record Pagado(Long id, TipoDeuda tipo, String motivo, String mes) {
    }

    public static PagoAnuladoResponse de(PagoAnuladoFila p, List<DeudaFila> filas) {
        DeudaFila primera = filas.isEmpty() ? null : filas.getFirst();
        List<Pagado> deudas = filas.stream().map(d -> {
            String motivo = DeudaResponse.motivo(d.tipo(), d.motivo());
            return new Pagado(d.id(), d.tipo(), d.campamentoId() == null ? motivo : "Parte de " + motivo, d.mes());
        }).toList();
        return new PagoAnuladoResponse(p.id(), p.fecha(), p.total(), p.medio(),
                primera == null ? null : primera.beneficiarioId(), primera == null ? null : primera.usuarioId(),
                primera == null ? "Sin datos" : primera.persona(), primera == null ? null : primera.unidad(),
                deudas, p.anuladoPor(), p.anuladoFecha(), p.motivo());
    }
}
