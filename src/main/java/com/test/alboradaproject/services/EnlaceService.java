package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.EnlaceAcceso;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.EnlaceAccesoRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class EnlaceService {

    private final SecureRandom random = new SecureRandom();

    @Autowired
    private EnlaceAccesoRepository enlaceRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Value("${app.url}")
    private String url;

    @Transactional
    public String crear(Usuario usuario) {
        anular(usuario);

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String codigo = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        EnlaceAcceso enlace = new EnlaceAcceso();
        enlace.setUsuario(usuario);
        enlace.setCodigo(hash(codigo));
        enlace.setVence(LocalDateTime.now().plusHours(48));
        enlaceRepo.save(enlace);

        return url + "/crear-contrasena?codigo=" + codigo;
    }

    // Los pendientes dejan de servir
    @Transactional
    public void anular(Usuario usuario) {
        enlaceRepo.findByUsuarioAndUsadoFalse(usuario).forEach(enlace -> enlace.setUsado(true));
    }

    @Transactional
    public Usuario usar(String codigo) {
        String hash = hash(codigo);
        // Primero el usuario y después el enlace, igual que al generarlo: al revés se traban entre sí
        Usuario usuario = usuarioRepo.findConBloqueoById(enlaceRepo.findUsuarioId(hash).orElseThrow(this::noSirve))
                .orElseThrow(this::noSirve);
        EnlaceAcceso enlace = enlaceRepo.findByCodigo(hash)
                .filter(e -> !e.isUsado() && e.getVence().isAfter(LocalDateTime.now()))
                .orElseThrow(this::noSirve);
        enlace.setUsado(true);
        return usuario;
    }

    private ResponseStatusException noSirve() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "El enlace no es válido o ya venció");
    }

    private String hash(String codigo) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
