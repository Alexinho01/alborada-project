package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Noticia;
import com.test.alboradaproject.dto.NoticiaFila;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface NoticiaRepository extends JpaRepository<Noticia, Long> {

    // Lo que se puede leer: todo, o lo del grupo, lo de mi unidad y lo de las unidades de mis beneficiarios activos
    String VISIBLE = """
            n.eliminada = false and (:todo = true or n.unidad is null or n.unidad.id = :unidadId
              or exists (select 1 from Beneficiario b join b.apoderados p
                         where p.id = :apoderadoId and b.activo = true and b.unidad = n.unidad))""";

    @Query("""
            select new com.test.alboradaproject.dto.NoticiaFila(
                n.id, n.titulo, n.texto, u.id, u.nombre, a.id, a.nombre, n.fecha)
            from Noticia n join n.autor a left join n.unidad u
            where""" + " " + VISIBLE + " order by n.fecha desc, n.id desc")
    List<NoticiaFila> visibles(boolean todo, Long unidadId, Long apoderadoId, Pageable pagina);

    @Query("select count(n) > 0 from Noticia n where n.id = :id and " + VISIBLE)
    boolean esVisible(Long id, boolean todo, Long unidadId, Long apoderadoId);

    // Con bloqueo: corregir y quitar a la vez se hacen en fila, y lo quitado no revive
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Noticia> findConBloqueoById(Long id);
}
