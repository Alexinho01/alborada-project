package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Cambio;
import com.test.alboradaproject.domain.entities.Cambio.Estado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CambioRepository extends JpaRepository<Cambio, Long> {

    // Solo el id: la persona se bloquea antes de leer el pedido
    @Query("select c.beneficiario.id from Cambio c where c.id = :id")
    Optional<Long> beneficiarioDe(Long id);

    List<Cambio> findByBeneficiarioIdOrderById(Long beneficiarioId);

    List<Cambio> findByEstadoOrderById(Estado estado);

    // El último receso, retiro o vuelta que ya rige, de cada una de esas personas
    @Query("""
            select c from Cambio c
            where c.beneficiario.id in :beneficiarioIds and c.id = (select max(x.id) from Cambio x
                where x.beneficiario = c.beneficiario and x.desde <= :hoy
                  and x.estado = com.test.alboradaproject.domain.entities.Cambio.Estado.ACEPTADO
                  and x.tipo <> com.test.alboradaproject.domain.entities.Cambio.Tipo.UNIDAD)""")
    List<Cambio> vigentes(Collection<Long> beneficiarioIds, LocalDate hoy);

    // Lo mismo, de todas, en orden de persona como los demás que bloquean a varias
    @Query("""
            select c from Cambio c
            where c.id in (select max(x.id) from Cambio x
                where x.desde <= :hoy and x.estado = com.test.alboradaproject.domain.entities.Cambio.Estado.ACEPTADO
                  and x.tipo <> com.test.alboradaproject.domain.entities.Cambio.Tipo.UNIDAD
                group by x.beneficiario.id)
            order by c.beneficiario.id""")
    List<Cambio> porAplicar(LocalDate hoy);
}
