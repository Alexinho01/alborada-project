package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Asistencia;
import com.test.alboradaproject.dto.MarcaFila;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface AsistenciaRepository extends JpaRepository<Asistencia, Long> {

    List<Asistencia> findByReunionId(Long reunionId);

    @Query("""
            select new com.test.alboradaproject.dto.MarcaFila(a.beneficiario.id, r.fecha, a.marca)
            from Asistencia a join a.reunion r
            where r.unidad.id = :unidadId and r.fecha >= :desde and r.fecha <= :hasta
            order by r.fecha""")
    List<MarcaFila> marcas(Long unidadId, LocalDate desde, LocalDate hasta);

    @Query("""
            select new com.test.alboradaproject.dto.MarcaFila(a.beneficiario.id, r.fecha, a.marca)
            from Asistencia a join a.reunion r
            where a.beneficiario.id = :beneficiarioId and r.fecha >= :desde and r.fecha <= :hasta
            order by r.fecha""")
    List<MarcaFila> deBeneficiario(Long beneficiarioId, LocalDate desde, LocalDate hasta);
}
