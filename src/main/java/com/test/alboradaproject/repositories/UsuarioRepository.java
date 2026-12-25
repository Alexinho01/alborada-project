package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.CuentaFila;
import com.test.alboradaproject.dto.OpcionResponse;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);

    // Le falta algo obligatorio al apoderado o a alguno de sus beneficiarios activos (HU051)
    @Query("""
            select count(u) > 0 from Usuario u
            where u.id = :id and (u.rut is null or u.nombre is null or trim(u.nombre) not like '% %'
                or (u.email is null and u.telefono is null)
                or exists (select b.id from Beneficiario b join b.apoderados a
                    where a = u and b.activo = true and (b.rut is null or b.fechaNacimiento is null
                        or b.nacionalidad is null or b.genero is null or trim(b.nombre) not like '% %')))""")
    boolean faltanDatos(Long id);

    Optional<Usuario> findByTelefono(String telefono);

    // Con bloqueo: los cambios simultáneos sobre una cuenta se hacen en fila
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findConBloqueoByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findConBloqueoByTelefono(String telefono);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findConBloqueoById(Long id);

    @Query("""
            select distinct u.id from Usuario u join u.roles r
            where u.activo = true and r.nombre in ('ROLE_RESPONSABLE_GRUPO', 'ROLE_ASISTENTE_GRUPO',
                'ROLE_RESPONSABLE_UNIDAD', 'ROLE_ASISTENTE_UNIDAD')
            order by u.id""")
    List<Long> idsDirigentesActivos();

    @Query("""
            select new com.test.alboradaproject.dto.OpcionResponse(u.id, u.nombre)
            from Usuario u
            where u.activo = true and u.unidad.id = :unidadId
              and exists (select 1 from u.roles r
                          where r.nombre in ('ROLE_RESPONSABLE_UNIDAD', 'ROLE_ASISTENTE_UNIDAD'))
            order by u.nombre, u.id""")
    List<OpcionResponse> dirigentesDe(Long unidadId);

    @Query("""
            select new com.test.alboradaproject.dto.CuentaFila(u.id, u.nombre, u.activo, un.nombre, r.nombre)
            from Usuario u left join u.unidad un left join u.roles r
            where u.id in :ids""")
    List<CuentaFila> cuentas(Collection<Long> ids);

    // Apoderados sin cargo que todavía no tienen la credencial de la temporada
    @Query("""
            select new com.test.alboradaproject.dto.OpcionResponse(u.id, u.nombre)
            from Usuario u
            where u.activo = true
              and exists (select 1 from u.roles r where r.nombre = 'ROLE_APODERADO')
              and not exists (select 1 from u.roles r where r.nombre in ('ROLE_RESPONSABLE_GRUPO',
                  'ROLE_ASISTENTE_GRUPO', 'ROLE_RESPONSABLE_UNIDAD', 'ROLE_ASISTENTE_UNIDAD'))
              and not exists (select 1 from Deuda d where d.usuario = u and d.mesRef = :temporada
                  and d.estado <> 'ANULADA'
                  and d.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO)
            order by u.nombre, u.id""")
    List<OpcionResponse> sinCredencial(String temporada);

    @Query("""
            select new com.test.alboradaproject.dto.OpcionResponse(u.id, u.nombre)
            from Usuario u
            where u.activo = true and exists (select 1 from u.roles r where r.nombre = 'ROLE_APODERADO')
            order by u.nombre, u.id""")
    List<OpcionResponse> apoderadosActivos();

    boolean existsByRolesNombre(String nombre);

    boolean existsByRolesNombreAndActivoTrueAndIdNot(String nombre, Long id);

    @Query("select distinct u from Usuario u left join fetch u.roles left join fetch u.unidad order by u.nombre, u.id")
    List<Usuario> todas();
}
