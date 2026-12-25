package com.test.alboradaproject.config;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.domain.entities.Valor;
import com.test.alboradaproject.repositories.RoleRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.repositories.ValorRepository;
import com.test.alboradaproject.services.EnlaceService;
import com.test.alboradaproject.services.RegistroService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

// Corre antes que TareaCobros, que necesita los valores
@Component
@Order(1)
public class DatosIniciales implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosIniciales.class);

    private static final List<String> ROLES = List.of(
            "ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
            "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO",
            "ROLE_COMITE");

    private static final List<String> UNIDADES = List.of(
            "Golondrinas", "Lobatos", "Guías", "Scouts", "Pioneros", "Caminantes");

    @Autowired
    private RoleRepository roleRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private EnlaceService enlaceService;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private ValorRepository valorRepo;

    @Value("${app.admin.correo}")
    private String correoAdmin;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (String nombre : ROLES) {
            if (roleRepo.findByNombre(nombre).isEmpty()) {
                Role role = new Role();
                role.setNombre(nombre);
                roleRepo.save(role);
            }
        }
        for (String nombre : UNIDADES) {
            if (unidadRepo.findByNombre(nombre).isEmpty()) {
                Unidad unidad = new Unidad();
                unidad.setNombre(nombre);
                unidadRepo.save(unidad);
            }
        }
        cargarValor(Deuda.TipoDeuda.CUOTA_MENSUAL, "7000");
        cargarValor(Deuda.TipoDeuda.REGISTRO, "14500");
        if (!correoAdmin.isBlank()) {
            prepararAdmin(correoAdmin.trim().toLowerCase(Locale.ROOT));
        }
    }

    // Solo la primera vez: después los cambian el tesorero y el administrador
    private void cargarValor(Deuda.TipoDeuda tipo, String monto) {
        if (!valorRepo.existsByTipo(tipo)) {
            Valor valor = new Valor();
            valor.setTipo(tipo);
            valor.setMonto(new BigDecimal(monto));
            valor.setDesde(LocalDate.of(2026, 1, 1));
            valorRepo.save(valor);
        }
    }

    private void prepararAdmin(String correo) {
        if (!usuarioRepo.existsByRolesNombre("ROLE_ADMIN")) {
            if (usuarioRepo.findByEmail(correo).isPresent()) {
                log.warn("No se creó el administrador: el correo ya es de otro usuario");
                return;
            }
            Usuario admin = new Usuario();
            admin.setEmail(correo);
            admin.setNombre("Administrador");
            admin.getRoles().add(roleRepo.findByNombre("ROLE_ADMIN").orElseThrow());
            usuarioRepo.save(admin);
            registroService.registrar(null, null, "CREAR_USUARIO", "primer administrador, usuario " + admin.getId());
        }

        // Única forma de entrar la primera vez: nadie más puede generarle el enlace al administrador
        usuarioRepo.findByEmail(correo)
                .filter(u -> u.getContrasena() == null)
                .filter(u -> u.getRoles().stream().anyMatch(r -> r.getNombre().equals("ROLE_ADMIN")))
                .ifPresent(u -> log.info("Enlace para crear la contraseña del administrador: {}",
                        enlaceService.crear(u)));
    }
}
