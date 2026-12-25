package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Solicitud;
import com.test.alboradaproject.domain.entities.Solicitud.Estado;
import com.test.alboradaproject.dto.SolicitudResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {

    // De la más nueva a la más antigua; sin unidad, todas
    @Query("""
            select new com.test.alboradaproject.dto.SolicitudResponse(s.id, un.id, un.nombre, s.fecha, s.monto,
                s.motivo, s.estado, s.aporte, s.respuesta, u.nombre)
            from Solicitud s join s.unidad un join s.usuario u
            where (:todas = true or un.id = :unidadId)
            order by s.fecha desc, s.id desc""")
    List<SolicitudResponse> listar(boolean todas, Long unidadId);

    boolean existsByUnidadIdAndEstadoAndMontoAndMotivo(Long unidadId, Estado estado, Long monto, String motivo);

    @Query("""
            select coalesce(sum(s.aporte), 0) from Solicitud s
            where s.unidad.id = :unidadId
              and s.estado = com.test.alboradaproject.domain.entities.Solicitud.Estado.ACEPTADA""")
    long aportado(Long unidadId);
}
