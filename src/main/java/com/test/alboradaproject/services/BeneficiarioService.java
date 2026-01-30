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

@Service
public class BeneficiarioService {

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private UsuarioRepository usuarioRepo; //

    @Transactional
    public Beneficiario inscribirNuevo(Beneficiario beneficiario, Long unidadId, Long apoderadoId, Usuario operador) {

        // 1. VALIDACIÓN DE PERMISOS (Lo que ya tenías)
        boolean esAdmin = operador.getRoles().stream()
                .anyMatch(r -> r.getNombre().equals("ROLE_ADMIN"));

        //cambiar RuntimeException por AccessDeniedException al complementar con spring security
        if (!esAdmin) {
            if (!operador.getUnidad().getId().equals(unidadId)) {
                throw new RuntimeException("No tienes permiso para inscribir en esta unidad");
            }
        }

        // 2. BUSCAR UNIDAD
        Unidad unidad = unidadRepo.findById(unidadId)
                .orElseThrow(() -> new RuntimeException("Unidad no encontrada"));

        // 3. BUSCAR Y VINCULAR APODERADO (Nueva Lógica)
        Usuario apoderado = usuarioRepo.findById(apoderadoId)
                .orElseThrow(() -> new RuntimeException("Apoderado no encontrado"));

        beneficiario.setApoderado(apoderado); // Establece la relación Padre-Hijo
        beneficiario.setUnidad(unidad);

        // 4. GUARDAR BENEFICIARIO
        Beneficiario guardado = beneficiarioRepo.save(beneficiario);

        // 5. GENERAR DEUDA AUTOMÁTICA (7 lucas de registro)
        Deuda registro = new Deuda();
        registro.setMonto(new java.math.BigDecimal("7000"));
        registro.setTipo(Deuda.TipoDeuda.REGISTRO);
        registro.setMesRef("MARZO");
        registro.setEstado("PENDIENTE");
        registro.setBeneficiario(guardado);

        deudaRepo.save(registro);

        return guardado;
    }
}
