package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.dto.RegistroResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface RegistroCambioRepository extends JpaRepository<RegistroCambio, Long> {
    // Proyección y no entidades: cargar el Usuario traería sus roles uno por uno
    @Query("""
            select new com.test.alboradaproject.dto.RegistroResponse(
                r.fecha, u.nombre, u.email, r.rol, r.accion, r.detalle)
            from RegistroCambio r left join r.usuario u
            order by r.fecha desc, r.id desc
            """)
    List<RegistroResponse> listar(Pageable pagina);
}
