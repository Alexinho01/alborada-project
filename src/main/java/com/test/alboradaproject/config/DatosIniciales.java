package com.test.alboradaproject.config;

import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.RoleRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import com.test.alboradaproject.services.EnlaceService;
import com.test.alboradaproject.services.RegistroService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Component
public class DatosIniciales implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosIniciales.class);

    private static final List<String> ROLES = List.of(
            "ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO",
            "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD", "ROLE_APODERADO");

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
        if (!correoAdmin.isBlank()) {
            prepararAdmin(correoAdmin.trim().toLowerCase(Locale.ROOT));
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
