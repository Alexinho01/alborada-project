package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Evento;
import com.test.alboradaproject.dto.EventoFila;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface EventoRepository extends JpaRepository<Evento, Long> {

    // Todos, o los del grupo y los de las unidades de mis beneficiarios activos
    String VISIBLE = """
             (:todo = true or u.id is null
              or exists (select 1 from Beneficiario b join b.apoderados p
                         where p.id = :apoderadoId and b.activo = true and b.unidad.id = u.id))""";

    String FILA = """
            select new com.test.alboradaproject.dto.EventoFila(e.id, e.nombre, e.tipo, e.fecha, e.fechaFin,
                e.encargado, e.valor, u.id, u.nombre)
            from Evento e left join e.unidad u
            where\s""";

    // Los que no han terminado y, para quien ve todo, los sin fecha
    @Query(FILA + VISIBLE + """
             and (e.fecha is null and :todo = true or coalesce(e.fechaFin, e.fecha) >= :hoy)
            order by e.fecha asc nulls last, e.id""")
    List<EventoFila> proximos(boolean todo, Long apoderadoId, LocalDate hoy);

    @Query(FILA + VISIBLE + """
             and e.fecha <= :hasta and coalesce(e.fechaFin, e.fecha) >= :desde
            order by e.fecha, e.id""")
    List<EventoFila> entre(boolean todo, Long apoderadoId, LocalDate desde, LocalDate hasta);

    // Con bloqueo: corregir y quitar a la vez se hacen en fila
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Evento> findConBloqueoById(Long id);
}
