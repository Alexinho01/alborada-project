package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;

@Service
public class BeneficiarioService {

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Transactional
    public Beneficiario inscribirNuevo(Beneficiario beneficiario, Long unidadId, Long apoderadoId, Usuario operador) {

        boolean esAdmin = operador.getRoles().stream()
                .anyMatch(r -> r.getNombre().equals("ROLE_ADMIN"));

        //cambiar RuntimeException por AccessDeniedException al complementar con spring security
        if (!esAdmin) {
            if (!operador.getUnidad().getId().equals(unidadId)) {
                throw new RuntimeException("No tienes permiso para inscribir en esta unidad");
            }
        }


        Unidad unidad = unidadRepo.findById(unidadId).orElseThrow();
        Usuario apoderado = usuarioRepo.findById(apoderadoId).orElseThrow();

        beneficiario.setUnidad(unidad);
        beneficiario.setApoderado(apoderado);

        Beneficiario guardado = beneficiarioRepo.save(beneficiario);

        LocalDate hoy = LocalDate.now();
        Month mesActual = hoy.getMonth();
        int mesValor = mesActual.getValue();

        // Registro se cobra entre marzo y diciembre
        if (mesValor >= 3) {
            crearDeuda(guardado, new BigDecimal("12000"), Deuda.TipoDeuda.REGISTRO, mesActual.name());
        }

        // cuota Mensual se cobra todos los meses menos Febrero
        if (mesActual != Month.FEBRUARY) {
            crearDeuda(guardado, new BigDecimal("7000"), Deuda.TipoDeuda.CUOTA_MENSUAL, mesActual.name());
        }

        return guardado;
    }

    private void crearDeuda(Beneficiario b, BigDecimal monto, Deuda.TipoDeuda tipo, String mes) {
        Deuda d = new Deuda();
        d.setMonto(monto);
        d.setTipo(tipo);
        d.setMesRef(mes);
        d.setEstado("PENDIENTE");
        d.setBeneficiario(b);
        deudaRepo.save(d);
    }
    //recordar agregar deuda interna de unidad (campamento o actividades internas)

}
