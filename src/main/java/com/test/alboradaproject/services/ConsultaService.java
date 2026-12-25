package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.DeudaRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

// Lo que cada rol puede ver
@Service
@Transactional(readOnly = true)
public class ConsultaService {

    // todo, la unidad del dirigente o los beneficiarios a cargo; con todo vacío no se ve nada
    private record Alcance(boolean todo, Long unidadId, Long apoderadoId) {
    }

    @Autowired
    private Clock reloj;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private CambioService cambioService;

    public List<BeneficiarioResumenResponse> beneficiarios(Long operadorId, String rol) {
        Alcance alcance = alcance(operadorId, rol);
        boolean sinMontos = rol.equals("ROLE_ASISTENTE_UNIDAD");
        var filas = beneficiarioRepo.visibles(alcance.todo(), alcance.unidadId(), alcance.apoderadoId(),
                temporada(), LocalDate.now(reloj));
        Map<Long, CambiosResponse.Estancia> inactivos = cambioService
                .estancias(filas.stream().filter(b -> !b.activo()).map(b -> b.id()).toList());
        return filas.stream()
                .map(b -> {
                    CambiosResponse.Estancia estancia = inactivos.getOrDefault(b.id(), CambioService.PARTICIPA);
                    return new BeneficiarioResumenResponse(b.id(), b.nombre(), b.unidad(), b.activo(),
                            b.credencialesPagadas() > 0,
                            sinMontos ? null : Objects.requireNonNullElse(b.deudaPendiente(), BigDecimal.ZERO),
                            estancia.situacion(), estancia.desde());
                })
                .toList();
    }

    public List<UnidadResponse> unidades() {
        return unidadRepo.findAll(Sort.by("id")).stream().map(UnidadResponse::de).toList();
    }

    public BeneficiarioDetalleResponse beneficiario(Long id, Long operadorId, String rol) {
        exigirVisible(id, operadorId, rol);
        Beneficiario b = beneficiarioRepo.findById(id).orElseThrow();
        boolean pagada = deudaRepo.existsByBeneficiarioIdAndTipoAndMesRefAndEstado(
                id, TipoDeuda.REGISTRO, temporada(), "PAGADO");
        // El tesorero ve a todos, pero no sus datos personales
        boolean sinDatos = rol.equals("ROLE_TESORERO");
        List<BeneficiarioDetalleResponse.Apoderado> apoderados = b.getApoderados().stream()
                .sorted(Comparator.comparing(Usuario::getId))
                .map(a -> new BeneficiarioDetalleResponse.Apoderado(a.getId(), a.getNombre()))
                .toList();
        return new BeneficiarioDetalleResponse(b.getId(), b.getNombre(), UnidadResponse.de(b.getUnidad()),
                b.isActivo(), pagada, sinDatos ? null : b.getRut(), sinDatos ? null : b.getFechaNacimiento(),
                sinDatos ? null : b.getDireccion(), apoderados);
    }

    public List<DeudaDetalleResponse> deudas(Long beneficiarioId, Long operadorId, String rol) {
        if (rol.equals("ROLE_ASISTENTE_UNIDAD")) {
            throw sinPermiso();
        }
        exigirVisible(beneficiarioId, operadorId, rol);
        LocalDate hoy = LocalDate.now(reloj);
        return deudaRepo.deBeneficiario(beneficiarioId).stream()
                .map(d -> DeudaDetalleResponse.de(d, hoy))
                .toList();
    }

    // Las propias, como la credencial de un dirigente; el id sale de la sesión
    public List<DeudaDetalleResponse> misDeudas(Long usuarioId) {
        LocalDate hoy = LocalDate.now(reloj);
        return deudaRepo.deUsuario(usuarioId).stream()
                .map(d -> DeudaDetalleResponse.de(d, hoy))
                .toList();
    }

    public List<CredencialResponse> credenciales() {
        LocalDate hoy = LocalDate.now(reloj);
        return deudaRepo.credenciales(temporada()).stream()
                .map(c -> Deuda.credencialVencida(TipoDeuda.REGISTRO, c.estado(), c.vence(), hoy)
                        ? new CredencialResponse(c.deudaId(), c.usuarioId(), c.nombre(), "VENCIDA", c.vence())
                        : c)
                .toList();
    }

    public List<AtrasadoResponse> atrasados(Long operadorId, String rol) {
        if (rol.equals("ROLE_ASISTENTE_UNIDAD") || rol.equals("ROLE_APODERADO")) {
            throw sinPermiso();
        }
        Alcance alcance = alcance(operadorId, rol);
        LocalDate hoy = LocalDate.now(reloj);
        return deudaRepo.atrasadas(hoy, alcance.todo(), alcance.unidadId()).stream()
                .collect(Collectors.groupingBy(DeudaFila::beneficiarioId, LinkedHashMap::new, Collectors.toList()))
                .values().stream()
                .map(filas -> atrasado(filas, hoy))
                .sorted(Comparator.comparing(AtrasadoResponse::total).reversed()
                        .thenComparing(AtrasadoResponse::nombre))
                .toList();
    }

    private AtrasadoResponse atrasado(List<DeudaFila> filas, LocalDate hoy) {
        DeudaFila primera = filas.getFirst();
        return new AtrasadoResponse(primera.beneficiarioId(), primera.beneficiario(), primera.unidad(),
                filas.stream().map(DeudaFila::falta).reduce(BigDecimal.ZERO, BigDecimal::add),
                filas.stream().map(d -> DeudaDetalleResponse.de(d, hoy)).toList());
    }

    void exigirVisible(Long beneficiarioId, Long operadorId, String rol) {
        Alcance alcance = alcance(operadorId, rol);
        if (!beneficiarioRepo.esVisible(beneficiarioId, alcance.todo(), alcance.unidadId(), alcance.apoderadoId())) {
            // Solo quien ve todo puede saber que no existe
            if (alcance.todo()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El beneficiario no existe");
            }
            throw sinPermiso();
        }
    }

    // Vale el rol elegido en la sesión, no todos los que tenga la persona
    private Alcance alcance(Long operadorId, String rol) {
        return switch (rol) {
            case "ROLE_ADMIN", "ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO", "ROLE_ASISTENTE_GRUPO" ->
                    new Alcance(true, null, null);
            case "ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD" -> {
                Unidad unidad = usuarioRepo.findById(operadorId).orElseThrow().getUnidad();
                yield new Alcance(false, unidad == null ? null : unidad.getId(), null);
            }
            case "ROLE_APODERADO" -> new Alcance(false, null, operadorId);
            default -> throw sinPermiso();
        };
    }

    // La temporada vigente, o la recién terminada en febrero y marzo
    private String temporada() {
        LocalDate hoy = LocalDate.now(reloj);
        int anio = hoy.getMonthValue() <= 3 ? hoy.getYear() - 1 : hoy.getYear();
        return YearMonth.of(anio, Month.APRIL).toString();
    }

    private ResponseStatusException sinPermiso() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso sobre este beneficiario");
    }
}
