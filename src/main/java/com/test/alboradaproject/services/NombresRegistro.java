package com.test.alboradaproject.services;

import com.test.alboradaproject.dto.OpcionResponse;
import com.test.alboradaproject.dto.RegistroResponse;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// El registro guarda ids. Aquí se muestran como nombres, sin cambiar lo guardado
@Service
public class NombresRegistro {

    private record Clase(String entidad, String nombre) {
    }

    private static final Map<String, Clase> CLASES = Map.ofEntries(
            Map.entry("beneficiario", new Clase("Beneficiario", "x.nombre")),
            Map.entry("usuario", new Clase("Usuario", "x.nombre")),
            Map.entry("apoderado", new Clase("Usuario", "x.nombre")),
            Map.entry("unidad", new Clase("Unidad", "x.nombre")),
            Map.entry("patrulla", new Clase("Patrulla", "x.nombre")),
            Map.entry("cobro", new Clase("Cobro", "x.motivo")),
            Map.entry("evento", new Clase("Evento", "x.nombre")),
            Map.entry("noticia", new Clase("Noticia", "x.titulo")),
            Map.entry("pago", new Clase("Pago", "concat('de ', cast(x.monto as Long), ' del ', cast(x.fecha as LocalDate))")),
            Map.entry("gasto", new Clase("Gasto", "x.que")),
            Map.entry("deuda", new Clase("Deuda", """
                    coalesce(x.motivo, case when x.tipo = com.test.alboradaproject.domain.entities.Deuda.TipoDeuda.REGISTRO
                        then concat('credencial ', substring(x.mesRef, 1, 4)) else concat('cuota ', x.mesRef) end)""")));

    // Las que se pueden buscar por nombre aunque el registro solo tenga el id
    private static final List<String> BUSCABLES = List.of("beneficiario", "usuario", "apoderado", "unidad");

    private static final Map<String, String> ROLES = Map.of(
            "ROLE_ADMIN", "administrador",
            "ROLE_TESORERO", "tesorero",
            "ROLE_RESPONSABLE_GRUPO", "responsable de grupo",
            "ROLE_ASISTENTE_GRUPO", "asistente de grupo",
            "ROLE_RESPONSABLE_UNIDAD", "responsable de unidad",
            "ROLE_ASISTENTE_UNIDAD", "asistente de unidad",
            "ROLE_APODERADO", "apoderado",
            "ROLE_COMITE", "comité");

    // Un id, una lista de deudas o un rol
    private static final Pattern ID = Pattern.compile("\\b(" + String.join("|", CLASES.keySet())
            + ") (\\d{1,18})\\b|\\b(deudas) \\[([\\d, ]+)]|ROLE_[A-Z_]+");

    // Acciones cuyo detalle escribe entero el sistema, aunque lleve ": "
    private static final Set<String> SIN_TEXTO_LIBRE = Set.of("EDITAR_PROGRESION", "EDITAR_USUARIO");

    // La unidad que el sistema deja al final, después del nombre que escribió una persona
    private static final Pattern UNIDAD_DE_EVENTO = Pattern.compile(", unidad \\d+$");
    private static final Pattern UNIDAD_DE_COBRO = Pattern.compile(", unidad \\d+, \\d+ deudas$");

    @Autowired
    private EntityManager entityManager;

    // Una consulta por cada clase de cosa que aparezca en la página
    public List<RegistroResponse> poner(List<RegistroResponse> registros) {
        Map<String, Set<Long>> pedidos = new HashMap<>();
        for (RegistroResponse r : registros) {
            if (r.detalle() == null) {
                continue;
            }
            for (MatchResult m : delSistema(r)) {
                if (m.group(1) != null) {
                    pedidos.computeIfAbsent(m.group(1), c -> new HashSet<>()).add(Long.valueOf(m.group(2)));
                } else if (m.group(3) != null) {
                    pedidos.computeIfAbsent("deuda", c -> new HashSet<>()).addAll(ids(m.group(4)));
                }
            }
        }
        Map<String, Map<Long, String>> nombres = new HashMap<>();
        pedidos.forEach((clase, ids) -> nombres.put(clase, buscar(clase, ids)));
        return registros.stream()
                .map(r -> r.detalle() == null ? r : r.conDetalle(traducir(r, nombres)))
                .toList();
    }

    // Expresión regular de Postgres que encuentra en el detalle a quienes se llaman así.
    // Solo antes del texto libre, y la unidad que va al final
    public String patron(String como) {
        Map<String, String> halladas = new LinkedHashMap<>();
        for (String clase : BUSCABLES) {
            Clase c = CLASES.get(clase);
            String ids = entityManager.createQuery("select x.id from " + c.entidad() + " x where lower("
                            + c.nombre() + ") like :como escape '!'", Long.class)
                    .setParameter("como", como).getResultStream()
                    .map(String::valueOf).collect(Collectors.joining("|"));
            if (!ids.isEmpty()) {
                halladas.put(clase, clase + " (" + ids + ")");
            }
        }
        if (halladas.isEmpty()) {
            // No calza con nada
            return "(?!)";
        }
        String patron = "^[^:]*\\m(" + String.join("|", halladas.values()) + ")\\M";
        String unidades = halladas.get("unidad");
        return unidades == null ? patron : patron + "|, " + unidades + "(, [0-9]+ deudas)?$";
    }

    // Lo que calza en la parte que escribió el sistema; lo que escribió una persona no se toca
    private List<MatchResult> delSistema(RegistroResponse r) {
        String detalle = r.detalle();
        int desde = detalle.length();
        int hasta = detalle.length();
        if (r.accion().endsWith("_PATRULLA")) {
            // El nombre va entre paréntesis
            desde = detalle.indexOf(" (") + 1;
            hasta = detalle.lastIndexOf(')');
        } else if (!SIN_TEXTO_LIBRE.contains(r.accion()) && detalle.contains(": ")) {
            desde = detalle.indexOf(": ");
            Pattern unidad = r.accion().endsWith("_EVENTO") ? UNIDAD_DE_EVENTO
                    : r.accion().equals("CREAR_COBRO") || r.accion().equals("CREAR_BENEFICIO")
                    ? UNIDAD_DE_COBRO : null;
            if (unidad != null) {
                Matcher alFinal = unidad.matcher(detalle);
                if (alFinal.find()) {
                    hasta = alFinal.start();
                }
            }
        }
        int inicio = desde;
        int fin = hasta;
        return ID.matcher(detalle).results().filter(m -> m.start() < inicio || m.start() >= fin).toList();
    }

    private Map<Long, String> buscar(String clase, Set<Long> ids) {
        Clase c = CLASES.get(clase);
        return entityManager.createQuery("select new com.test.alboradaproject.dto.OpcionResponse(x.id, "
                        + c.nombre() + ") from " + c.entidad() + " x where x.id in :ids", OpcionResponse.class)
                .setParameter("ids", ids).getResultStream()
                .filter(o -> o.nombre() != null)
                .collect(Collectors.toMap(OpcionResponse::id, OpcionResponse::nombre));
    }

    private String traducir(RegistroResponse r, Map<String, Map<Long, String>> nombres) {
        String detalle = r.detalle();
        StringBuilder texto = new StringBuilder();
        int copiado = 0;
        for (MatchResult hallado : delSistema(r)) {
            if (hallado.start() < copiado) {
                continue;
            }
            texto.append(detalle, copiado, hallado.start());
            copiado = hallado.end();
            if (hallado.group(3) != null) {
                Map<Long, String> deudas = nombres.getOrDefault("deuda", Map.of());
                texto.append("deudas [").append(ids(hallado.group(4)).stream()
                        .map(id -> deudas.getOrDefault(id, String.valueOf(id)))
                        .collect(Collectors.joining(", "))).append(']');
                continue;
            }
            String clase = hallado.group(1);
            if (clase == null) {
                texto.append(ROLES.getOrDefault(hallado.group(), hallado.group()));
                continue;
            }
            String nombre = nombres.getOrDefault(clase, Map.of()).get(Long.valueOf(hallado.group(2)));
            if (nombre == null) {
                texto.append(hallado.group());
            } else if (detalle.startsWith(": " + nombre, copiado)) {
                // "evento 3: Bingo" queda "evento Bingo"
                texto.append(clase).append(' ').append(nombre);
                copiado += 2 + nombre.length();
            } else if (detalle.startsWith(" (" + nombre, copiado)) {
                texto.append(clase);
            } else if (clase.equals("beneficiario") || clase.equals("usuario")) {
                texto.append(nombre);
            } else {
                texto.append(clase).append(' ').append(nombre);
            }
        }
        return texto.append(detalle.substring(copiado)).toString();
    }

    private List<Long> ids(String lista) {
        return Arrays.stream(lista.split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .map(Long::valueOf).toList();
    }
}
