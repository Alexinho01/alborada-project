package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Pago;
import com.test.alboradaproject.dto.PagoAnuladoFila;
import com.test.alboradaproject.dto.PagoResumenResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;

@Repository
public interface PagoRepository extends JpaRepository<Pago, Long> {
    // Proyección y no entidades: cargar cada Usuario traería sus roles uno por uno
    @Query("""
            select new com.test.alboradaproject.dto.PagoResumenResponse(p.id, p.fecha, p.monto, p.medio, r.nombre)
            from Pago p join p.registradoPor r
            where p.anuladoFecha is null and p.medio in :medios
            order by p.fecha desc, p.id desc
            """)
    List<PagoResumenResponse> listar(Collection<Pago.Medio> medios, Pageable pagina);

    @Query("""
            select new com.test.alboradaproject.dto.PagoAnuladoFila(p.id, p.fecha, p.monto, p.medio, a.nombre,
                p.anuladoFecha, p.anuladoMotivo)
            from Pago p join p.anuladoPor a
            order by p.anuladoFecha desc, p.id desc
            """)
    List<PagoAnuladoFila> anulados(Pageable pagina);
}
