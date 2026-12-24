package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Noticia;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.NoticiaFila;
import com.test.alboradaproject.dto.NoticiaRequest;
import com.test.alboradaproject.dto.NoticiaResponse;
import com.test.alboradaproject.repositories.NoticiaRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// Todo se decide con el rol elegido en la sesión
@Service
public class NoticiaService {

    // Leen todas y publican al grupo o a cualquier unidad
    private static final Set<String> DE_GRUPO = Set.of(
            "ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO");
    private static final Set<String> DE_UNIDAD = Set.of("ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD");

    @Autowired
    private Clock reloj;

    @Autowired
    private NoticiaRepository noticiaRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    @Transactional(readOnly = true)
    public List<NoticiaResponse> listar(int pagina, Long operadorId, String rol) {
        Long propia = unidadDe(usuarioRepo.findById(operadorId).orElseThrow());
        return noticiaRepo.visibles(DE_GRUPO.contains(rol), DE_UNIDAD.contains(rol) ? propia : null,
                        rol.equals("ROLE_APODERADO") ? operadorId : null, PageRequest.of(pagina, 20))
                .stream()
                .map(n -> respuesta(n, operadorId, rol, propia))
                .toList();
    }

    @Transactional
    public NoticiaResponse publicar(NoticiaRequest datos, Long operadorId, String rol) {
        Usuario autor = usuarioRepo.findById(operadorId).orElseThrow();
        Long propia = unidadDe(autor);
        // Un dirigente de unidad que no dice a cuál, publica en la suya
        Long destino = datos.unidadId() == null && DE_UNIDAD.contains(rol) ? propia : datos.unidadId();
        if (!puedePublicar(rol, propia, destino)) {
            throw error(HttpStatus.FORBIDDEN, "No tienes permiso para publicar ahí");
        }
        Unidad unidad = destino == null ? null : unidadRepo.findById(destino)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "La unidad no existe"));

        Noticia noticia = new Noticia();
        noticia.setTitulo(limpiar(datos.titulo(), 100, "El título"));
        noticia.setTexto(limpiar(datos.texto(), 2000, "El texto"));
        noticia.setUnidad(unidad);
        noticia.setAutor(autor);
        noticia.setFecha(LocalDateTime.now(reloj));
        noticiaRepo.save(noticia);

        registroService.registrar(autor, rol, "PUBLICAR_NOTICIA", detalle(noticia));
        return new NoticiaResponse(noticia.getId(), noticia.getTitulo(), noticia.getTexto(),
                unidad == null ? null : unidad.getNombre(), autor.getNombre(), noticia.getFecha(), true, true);
    }

    @Transactional
    public void corregir(Long id, NoticiaRequest datos, Long operadorId, String rol) {
        Usuario operador = usuarioRepo.findById(operadorId).orElseThrow();
        Noticia noticia = legible(id, operador, rol);
        if (!puedeCorregir(noticia.getAutor().getId(), unidadDe(noticia), operadorId, rol, unidadDe(operador))) {
            throw error(HttpStatus.FORBIDDEN, "No tienes permiso para corregir esta noticia");
        }

        String anterior = noticia.getTitulo();
        noticia.setTitulo(limpiar(datos.titulo(), 100, "El título"));
        noticia.setTexto(limpiar(datos.texto(), 2000, "El texto"));
        String cambio = anterior.equals(noticia.getTitulo()) ? "" : ", título anterior: " + anterior;
        registroService.registrar(operador, rol, "CORREGIR_NOTICIA", detalle(noticia) + cambio);
    }

    @Transactional
    public void quitar(Long id, Long operadorId, String rol) {
        Usuario operador = usuarioRepo.findById(operadorId).orElseThrow();
        Noticia noticia = legible(id, operador, rol);
        if (!rol.equals("ROLE_ADMIN") && !puedeCorregir(
                noticia.getAutor().getId(), unidadDe(noticia), operadorId, rol, unidadDe(operador))) {
            throw error(HttpStatus.FORBIDDEN, "No tienes permiso para quitar esta noticia");
        }
        noticia.setEliminada(true);
        registroService.registrar(operador, rol, "QUITAR_NOTICIA", detalle(noticia));
    }

    // Inexistente, quitada o ajena se responden igual
    private Noticia legible(Long id, Usuario operador, String rol) {
        Noticia noticia = noticiaRepo.findConBloqueoById(id).orElse(null);
        if (noticia == null || !noticiaRepo.esVisible(id, DE_GRUPO.contains(rol),
                DE_UNIDAD.contains(rol) ? unidadDe(operador) : null,
                rol.equals("ROLE_APODERADO") ? operador.getId() : null)) {
            throw error(HttpStatus.NOT_FOUND, "La noticia no existe");
        }
        return noticia;
    }

    private boolean puedePublicar(String rol, Long propia, Long destino) {
        return DE_GRUPO.contains(rol) || DE_UNIDAD.contains(rol) && propia != null && propia.equals(destino);
    }

    // Solo el autor, y mientras su rol de hoy le permita publicar en ese destino
    private boolean puedeCorregir(Long autorId, Long destino, Long operadorId, String rol, Long propia) {
        return Objects.equals(autorId, operadorId) && puedePublicar(rol, propia, destino);
    }

    private NoticiaResponse respuesta(NoticiaFila n, Long operadorId, String rol, Long propia) {
        boolean corrige = puedeCorregir(n.autorId(), n.unidadId(), operadorId, rol, propia);
        return new NoticiaResponse(n.id(), n.titulo(), n.texto(), n.unidad(), n.autor(), n.fecha(),
                corrige, corrige || rol.equals("ROLE_ADMIN"));
    }

    private Long unidadDe(Usuario usuario) {
        return usuario.getUnidad() == null ? null : usuario.getUnidad().getId();
    }

    private Long unidadDe(Noticia noticia) {
        return noticia.getUnidad() == null ? null : noticia.getUnidad().getId();
    }

    private String limpiar(String valor, int maximo, String campo) {
        String limpio = valor == null ? "" : valor.strip();
        if (limpio.isEmpty() || limpio.length() > maximo) {
            throw error(HttpStatus.BAD_REQUEST, campo + " es obligatorio, de hasta " + maximo + " caracteres");
        }
        return limpio;
    }

    private String detalle(Noticia noticia) {
        Long unidad = unidadDe(noticia);
        return "noticia " + noticia.getId() + ", " + (unidad == null ? "todo el grupo" : "unidad " + unidad);
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
