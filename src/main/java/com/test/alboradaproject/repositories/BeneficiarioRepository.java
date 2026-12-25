package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.dto.BeneficiarioFila;
import com.test.alboradaproject.dto.InactivoFila;
import com.test.alboradaproject.dto.ListaFila;
import com.test.alboradaproject.dto.OpcionResponse;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BeneficiarioRepository extends JpaRepository<Beneficiario, Long> {

    // Quién ve a quién: todo, los de una unidad o los de un apoderado
    String VISIBLE = """
             (:todo = true or b.unidad.id = :unidadId
              or exists (select 1 from b.apoderados a where a.id = :apoderadoId))""";

    @Query("""
            select new com.test.alboradaproject.dto.BeneficiarioFila(b.id, b.nombre, un.nombre, b.activo,
                (select count(c) from Deuda c where c.beneficiario = b and c.mesRef = :temporada
                    and c.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO
                    and c.estado = 'PAGADO'),
                (select sum(p.monto - p.abonado) from Deuda p where p.beneficiario = b and p.estado = 'PENDIENTE'
                    and (p.tipo <> com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO
                        or p.vence >= :hoy)))
            from Beneficiario b join b.unidad un
            where""" + VISIBLE + " order by b.nombre, b.id")
    List<BeneficiarioFila> visibles(boolean todo, Long unidadId, Long apoderadoId, String temporada, LocalDate hoy);

    // Todos, para la planilla; la deuda y la credencial se sacan de las filas de la planilla
    @Query("""
            select new com.test.alboradaproject.dto.BeneficiarioFila(b.id, b.nombre, un.nombre, b.activo)
            from Beneficiario b join b.unidad un""")
    List<BeneficiarioFila> paraPlanilla();

    // La lista de la unidad: solo activos
    @Query("""
            select new com.test.alboradaproject.dto.ListaFila(b.id, b.nombre, un.nombre, b.rut, b.fechaNacimiento,
                b.direccion, pa.id, pa.nombre, pa.color, b.etapa, b.fichaMedica, b.autorizaImagen,
                b.contactoNombre, b.contactoTelefono,
                (select count(c) from Deuda c where c.beneficiario = b and c.mesRef = :temporada
                    and c.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO
                    and c.estado = 'PAGADO'),
                b.nacionalidad, b.genero)
            from Beneficiario b join b.unidad un left join b.patrulla pa
            where b.activo = true and (:todo = true or un.id = :unidadId)
            order by un.id, b.nombre, b.id""")
    List<ListaFila> lista(boolean todo, Long unidadId, String temporada);

    @Query("""
            select new com.test.alboradaproject.dto.OpcionResponse(b.id, b.nombre)
            from Beneficiario b where b.activo = true and b.unidad.id = :unidadId
            order by b.nombre, b.id""")
    List<OpcionResponse> activosDe(Long unidadId);

    @Query("""
            select new com.test.alboradaproject.dto.InactivoFila(b.id, b.nombre, un.nombre)
            from Beneficiario b join b.unidad un
            where b.activo = false and (:todo = true or un.id = :unidadId)
            order by un.id, b.nombre, b.id""")
    List<InactivoFila> inactivos(boolean todo, Long unidadId);

    @Query("select b.unidad.id from Beneficiario b where b.id = :id")
    Optional<Long> unidadDe(Long id);

    List<Beneficiario> findByPatrullaId(Long patrullaId);

    // Hermanos: comparten un apoderado. Uno mismo siempre cuenta, aunque no tenga apoderado
    @Query("""
            select distinct h.id from Beneficiario h left join h.apoderados x
            where h.id = :id
               or x.id in (select a.id from Beneficiario b join b.apoderados a where b.id = :id)""")
    List<Long> conSusHermanos(Long id);

    @Query("select count(b) > 0 from Beneficiario b where b.id = :id and" + VISIBLE)
    boolean esVisible(Long id, boolean todo, Long unidadId, Long apoderadoId);

    // En orden de id, como todos los que bloquean a varios
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Beneficiario> findConBloqueoByIdInOrderById(Collection<Long> ids);

    @Query("select b.id from Beneficiario b where b.activo = true and (:todo = true or b.unidad.id = :unidadId) order by b.id")
    List<Long> idsActivosDe(boolean todo, Long unidadId);

    boolean existsByRut(String rut);

    // En orden, para que dos procesos simultáneos no se traben entre sí
    @Query("select b.id from Beneficiario b where b.activo = true order by b.id")
    List<Long> idsActivos();

    // Con bloqueo para que dos cambios simultáneos no dejen tres apoderados ni ninguno
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Beneficiario> findConBloqueoById(Long id);

    @Query("select b.id from Beneficiario b join b.apoderados a where a.id = :apoderadoId")
    List<Long> idsDeApoderado(Long apoderadoId);

    List<Beneficiario> findByApoderadosIdAndActivoTrueOrderById(Long apoderadoId);

    @Query("select b.nombre from Beneficiario b join b.apoderados a where a.id = :apoderadoId")
    List<String> nombresDeApoderado(Long apoderadoId);
}
