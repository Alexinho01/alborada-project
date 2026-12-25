package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Boleta;
import com.test.alboradaproject.domain.entities.Gasto;
import com.test.alboradaproject.repositories.BoletaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;

@Service
public class BoletaService {

    public static final long MAXIMO = 5 * 1024 * 1024;
    public static final String MUY_GRANDE = "La boleta puede pesar hasta 5 MB";

    @Autowired
    private BoletaRepository boletaRepo;

    @Autowired
    private AlcanceUnidad alcance;

    // Se revisa antes de guardar el gasto. El tipo sale de los primeros bytes, nunca del nombre
    // ni de lo que dice el navegador
    public Boleta leer(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "Agrega la foto de la boleta");
        }
        if (archivo.getSize() > MAXIMO) {
            throw error(HttpStatus.CONTENT_TOO_LARGE, MUY_GRANDE);
        }
        byte[] bytes;
        try {
            bytes = archivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String tipo = tipo(bytes);
        if (tipo == null) {
            throw error(HttpStatus.BAD_REQUEST, "La boleta debe ser una foto JPG, PNG o WebP, o un PDF");
        }
        Boleta boleta = new Boleta();
        boleta.setTipo(tipo);
        boleta.setArchivo(bytes);
        return boleta;
    }

    @Transactional
    public void guardar(Gasto gasto, Boleta boleta) {
        boleta.setGasto(gasto);
        boletaRepo.save(boleta);
    }

    // Quien no puede verla recibe lo mismo que si no existiera
    @Transactional(readOnly = true)
    public Boleta ver(Long gastoId, Long operadorId, String rol) {
        Boleta boleta = boletaRepo.findByGastoId(gastoId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "No hay boleta"));
        Gasto gasto = boleta.getGasto();
        boolean permitido = rol.equals("ROLE_TESORERO") || rol.equals("ROLE_ADMIN")
                || alcance.deUnidad(rol) && gasto.getSaleDe() == Gasto.SaleDe.UNIDAD
                && gasto.getUnidad().getId().equals(alcance.de(operadorId));
        if (!permitido) {
            throw error(HttpStatus.NOT_FOUND, "No hay boleta");
        }
        return boleta;
    }

    static String tipo(byte[] b) {
        if (empieza(b, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (empieza(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "image/png";
        }
        if (empieza(b, 0, 'R', 'I', 'F', 'F') && empieza(b, 8, 'W', 'E', 'B', 'P')) {
            return "image/webp";
        }
        return empieza(b, 0, '%', 'P', 'D', 'F', '-') ? "application/pdf" : null;
    }

    private static boolean empieza(byte[] b, int desde, int... firma) {
        byte[] esperado = new byte[firma.length];
        for (int i = 0; i < firma.length; i++) {
            esperado[i] = (byte) firma[i];
        }
        return b.length >= desde + firma.length
                && Arrays.equals(b, desde, desde + firma.length, esperado, 0, firma.length);
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
