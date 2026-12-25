package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.dto.RegistroResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;

@Repository
public interface RegistroCambioRepository extends JpaRepository<RegistroCambio, Long> {
    // Las anulaciones de esos pagos, buscados por el "pago N" con que empieza el detalle
    @Query("""
            select r.detalle from RegistroCambio r
            where r.accion = 'ANULAR_PAGO' and function('split_part', r.detalle, ',', 1) in :pagos""")
    List<String> anulaciones(Collection<String> pagos);

    // Proyección y no entidades: cargar el Usuario traería sus roles uno por uno.
    // Con excluir se muestra todo menos esas acciones; ver suma las consultas (VER_*)
    @Query("""
            select new com.test.alboradaproject.dto.RegistroResponse(
                r.fecha, u.nombre, u.email, r.rol, r.accion, r.detalle)
            from RegistroCambio r left join r.usuario u
            where (:excluir = false and (r.accion in :acciones or (:ver = true and r.accion like 'VER!_%' escape '!'))
                   or :excluir = true and r.accion not in :acciones
                       and (:ver = false or r.accion not like 'VER!_%' escape '!'))
              and (:deTodos = true or u.id = :usuarioId)
              and (:sinBuscar = true or lower(u.nombre) like :como escape '!' or lower(u.email) like :como escape '!'
                   or lower(r.detalle) like :como escape '!' or function('textregexeq', r.detalle, :nombres) = true)
            order by r.fecha desc, r.id desc
            """)
    List<RegistroResponse> listar(boolean excluir, List<String> acciones, boolean ver, boolean deTodos,
                                  long usuarioId, boolean sinBuscar, String como, String nombres, Pageable pagina);
}
