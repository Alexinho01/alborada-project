package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Patrulla;
import com.test.alboradaproject.dto.PatrullaResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface PatrullaRepository extends JpaRepository<Patrulla, Long> {

    @Query("select p.unidad.id from Patrulla p where p.id = :id")
    Optional<Long> unidadDe(Long id);

    // El total cuenta a los activos
    @Query("""
            select new com.test.alboradaproject.dto.PatrullaResponse(p.id, p.nombre, p.color, un.id, un.nombre,
                (select count(b) from Beneficiario b where b.patrulla = p and b.activo = true))
            from Patrulla p join p.unidad un
            where (:todo = true or un.id = :unidadId)
            order by un.id, p.nombre, p.id""")
    List<PatrullaResponse> listar(boolean todo, Long unidadId);

    @Query("""
            select count(p) > 0 from Patrulla p
            where p.unidad.id = :unidadId and lower(p.nombre) = lower(:nombre) and p.id <> :id""")
    boolean repetida(Long unidadId, String nombre, long id);
}
