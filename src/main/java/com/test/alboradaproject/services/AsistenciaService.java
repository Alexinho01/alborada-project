package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Asistencia;
import com.test.alboradaproject.domain.entities.Asistencia.Marca;
import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Reunion;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AsistenciaService {

    @Autowired
    private Clock reloj;

    @Autowired
    private AlcanceUnidad alcance;

    @Autowired
    private ReunionRepository reunionRepo;

    @Autowired
    private AsistenciaRepository asistenciaRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private ConsultaService consultaService;

    // Sin fechas, los últimos 12 meses
    @Transactional(readOnly = true)
    public AsistenciaResponse ver(Long pedida, LocalDate desde, LocalDate hasta, Long operadorId, String rol) {
        Long unidadId = alcance.consultar(pedida, operadorId, rol);
        if (unidadId == null) {
            throw error(HttpStatus.BAD_REQUEST, "Indica la unidad");
        }
        LocalDate fin = fin(hasta);
        LocalDate inicio = inicio(desde, fin);

        Map<Long, List<MarcaFila>> marcas = asistenciaRepo.marcas(unidadId, inicio, fin).stream()
                .collect(Collectors.groupingBy(MarcaFila::beneficiarioId));
        return new AsistenciaResponse(unidadId,
                reunionRepo.findByUnidadIdAndFechaBetweenOrderByFecha(unidadId, inicio, fin).stream()
                        .map(r -> new AsistenciaResponse.Dia(r.getFecha(), r.isHuboActividad()))
                        .toList(),
                beneficiarioRepo.activosDe(unidadId).stream()
                        .map(b -> persona(b, marcas.getOrDefault(b.id(), List.of())))
                        .toList());
    }

    // Sus marcas en todas las unidades donde estuvo; lo ve quien ve su ficha
    @Transactional(readOnly = true)
    public AsistenciaResponse dePersona(Long id, LocalDate desde, LocalDate hasta, Long operadorId, String rol) {
        consultaService.exigirVisible(id, operadorId, rol);
        Beneficiario b = beneficiarioRepo.findById(id).orElseThrow();
        LocalDate fin = fin(hasta);
        LocalDate inicio = inicio(desde, fin);
        List<MarcaFila> marcas = asistenciaRepo.deBeneficiario(id, inicio, fin);
        return new AsistenciaResponse(b.getUnidad().getId(),
                marcas.stream().map(m -> new AsistenciaResponse.Dia(m.fecha(), true)).distinct().toList(),
                List.of(persona(new OpcionResponse(id, b.getNombre()), marcas)));
    }

    private LocalDate fin(LocalDate hasta) {
        return hasta != null ? hasta : LocalDate.now(reloj);
    }

    private LocalDate inicio(LocalDate desde, LocalDate fin) {
        LocalDate inicio = desde != null ? desde : fin.minusMonths(12);
        if (fin.isBefore(inicio) || fin.isAfter(inicio.plusMonths(12))) {
            throw error(HttpStatus.BAD_REQUEST, "El período es de hasta 12 meses");
        }
        return inicio;
    }

    // Guarda la lista completa de un día; repetirlo la corrige
    @Transactional
    public void guardar(LocalDate fecha, AsistenciaRequest datos, Long operadorId, String rol) {
        if (!alcance.deUnidad(rol)) {
            throw alcance.sinPermiso();
        }
        Long unidadId = alcance.propia(operadorId);
        if (fecha.isAfter(LocalDate.now(reloj))) {
            throw error(HttpStatus.BAD_REQUEST, "No se pasa lista de una fecha futura");
        }
        // Dos dirigentes a la vez se hacen en fila
        Unidad unidad = unidadRepo.findConBloqueoById(unidadId).orElseThrow();

        Reunion reunion = reunionRepo.findByUnidadIdAndFecha(unidadId, fecha).orElseGet(Reunion::new);
        Map<Long, Asistencia> anteriores = reunion.getId() == null ? Map.of()
                : asistenciaRepo.findByReunionId(reunion.getId()).stream()
                        .collect(Collectors.toMap(a -> a.getBeneficiario().getId(), a -> a));

        List<AsistenciaRequest.Fila> filas = datos.marcas() == null ? List.of() : datos.marcas();
        Set<Long> marcados = filas.stream().map(AsistenciaRequest.Fila::beneficiarioId).collect(Collectors.toSet());
        if (!datos.huboActividad() && !filas.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "Un día sin actividad no lleva marcas");
        }
        if (datos.huboActividad()) {
            Set<Long> activos = beneficiarioRepo.activosDe(unidadId).stream()
                    .map(OpcionResponse::id).collect(Collectors.toSet());
            // Al corregir, quien entró después de esa lista es opcional: no le baja el porcentaje
            Set<Long> obligatorios = activos.stream().filter(anteriores::containsKey).collect(Collectors.toSet());
            if (obligatorios.isEmpty()) {
                obligatorios = activos;
            }
            if (marcados.size() < filas.size() || !activos.containsAll(marcados)
                    || !marcados.containsAll(obligatorios)) {
                throw error(HttpStatus.BAD_REQUEST,
                        "Marca una vez a cada beneficiario de la lista, solo activos de la unidad");
            }
        }

        reunion.setUnidad(unidad);
        reunion.setFecha(fecha);
        reunion.setHuboActividad(datos.huboActividad());
        reunionRepo.save(reunion);

        if (!datos.huboActividad()) {
            asistenciaRepo.deleteAll(anteriores.values());
        }
        // Las marcas de quien ya no está activo se conservan
        for (AsistenciaRequest.Fila fila : filas) {
            Asistencia asistencia = anteriores.getOrDefault(fila.beneficiarioId(), new Asistencia());
            asistencia.setReunion(reunion);
            asistencia.setBeneficiario(beneficiarioRepo.getReferenceById(fila.beneficiarioId()));
            asistencia.setMarca(fila.marca());
            asistenciaRepo.save(asistencia);
        }
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "PASAR_LISTA",
                "unidad " + unidadId + ", " + fecha + ", "
                        + (datos.huboActividad() ? filas.size() + " marcas" : "sin actividad"));
    }

    // El porcentaje es sobre los días en que tiene marca: quien entró después no baja
    private AsistenciaResponse.Persona persona(OpcionResponse b, List<MarcaFila> marcas) {
        int vino = (int) marcas.stream().filter(m -> m.marca() == Marca.VINO).count();
        return new AsistenciaResponse.Persona(b.id(), b.nombre(),
                marcas.stream().map(m -> new AsistenciaResponse.Anotada(m.fecha(), m.marca())).toList(),
                vino, marcas.isEmpty() ? null : Math.round(vino * 100f / marcas.size()));
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
