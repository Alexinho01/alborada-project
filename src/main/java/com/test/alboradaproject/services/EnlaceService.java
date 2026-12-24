package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.EnlaceAcceso;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.repositories.EnlaceAccesoRepository;
import org.hibernate.Hibernate;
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

    @Value("${app.url}")
    private String url;

    @Transactional
    public String crear(Usuario usuario) {
        for (EnlaceAcceso anterior : enlaceRepo.findByUsuarioAndUsadoFalse(usuario)) {
            anterior.setUsado(true);
        }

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

    @Transactional
    public Usuario usar(String codigo) {
        EnlaceAcceso enlace = enlaceRepo.findByCodigo(hash(codigo))
                .filter(e -> !e.isUsado() && e.getVence().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "El enlace no es válido o ya venció"));
        enlace.setUsado(true);
        // Quien llama puede no tener transacción: se carga antes de devolverlo
        return (Usuario) Hibernate.unproxy(enlace.getUsuario());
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
