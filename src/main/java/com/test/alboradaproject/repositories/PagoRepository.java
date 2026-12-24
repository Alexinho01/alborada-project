package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Pago;
import com.test.alboradaproject.dto.PagoResumenResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PagoRepository extends JpaRepository<Pago, Long> {
    // Proyección y no entidades: cargar cada Usuario traería sus roles uno por uno
    @Query("""
            select new com.test.alboradaproject.dto.PagoResumenResponse(
                p.id, p.fecha, p.monto, p.medio, r.nombre, a.nombre, p.anuladoFecha, p.anuladoMotivo)
            from Pago p join p.registradoPor r left join p.anuladoPor a
            order by p.fecha desc, p.id desc
            """)
    List<PagoResumenResponse> listar(Pageable pagina);
}
