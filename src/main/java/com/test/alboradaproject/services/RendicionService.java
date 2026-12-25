package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Boleta;
import com.test.alboradaproject.domain.entities.Gasto;
import com.test.alboradaproject.domain.entities.Gasto.Estado;
import com.test.alboradaproject.domain.entities.Gasto.SaleDe;
import com.test.alboradaproject.domain.entities.Transferencia;
import com.test.alboradaproject.domain.entities.Unidad;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Las compras de las unidades y su devolución. Todo cambio bloquea primero la unidad
@Service
public class RendicionService {

    // Lo del mes anterior se rinde hasta este día; desde el siguiente se transfiere
    private static final int ULTIMO_DIA_PARA_RENDIR = 7;

    @Autowired
    private Clock reloj;

    @Autowired
    private AlcanceUnidad alcance;

    @Autowired
    private GastoRepository gastoRepo;

    @Autowired
    private TransferenciaRepository transferenciaRepo;

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private BoletaService boletaService;

    @Autowired
    private DineroService dineroService;

    @Autowired
    private RegistroService registroService;

    @Transactional(readOnly = true)
    public RendicionResponse miUnidad(String mes, Long operadorId, String rol) {
        Unidad unidad = unidad(alcance.propia(operadorId));
        boolean responsable = rol.equals("ROLE_RESPONSABLE_UNIDAD");
        return rendicion(unidad, mes(mes), responsable ? dineroService.deUnidad(unidad.getId()) : null, responsable);
    }

    @Transactional(readOnly = true)
    public List<RendicionResponse> todas(String mes) {
        YearMonth pedido = mes(mes);
        Map<Long, DineroResponse.Unidad> dinero = dineroService.calcular().unidades().stream()
                .collect(Collectors.toMap(DineroResponse.Unidad::unidadId, u -> u));
        return unidadRepo.findAll(Sort.by("id")).stream()
                .map(unidad -> rendicion(unidad, pedido, dinero.get(unidad.getId()), false))
                .toList();
    }

    // Los meses con compras sin transferir, del más antiguo al más nuevo
    @Transactional(readOnly = true)
    public List<PendienteResponse> pendientes() {
        return gastoRepo.pendientes().stream().map(f -> {
            YearMonth mes = YearMonth.of(f.anio(), f.mes());
            return new PendienteResponse(f.unidadId(), f.unidad(), mes.toString(), plazo(mes), f.compras(),
                    f.total(), f.porRevisar(), plazo(mes).plusDays(1));
        }).toList();
    }

    @Transactional(readOnly = true)
    public RendicionResponse detalle(Long unidadId, String mes) {
        return rendicion(unidad(unidadId), mes(mes), dineroService.deUnidad(unidadId), false);
    }

    @Transactional
    public CompraFila subir(CompraRequest datos, MultipartFile boleta, Long operadorId, String rol) {
        Long unidadId = alcance.propia(operadorId);
        String que = Montos.texto(datos.que(), 200, "qué compraste");
        String paraQue = Montos.texto(datos.paraQue(), 300, "para qué");
        long monto = Montos.entero(datos.monto());
        LocalDate fecha = Montos.hastaHoy(datos.fecha(), LocalDate.now(reloj));
        YearMonth mes = YearMonth.from(fecha);
        Boleta archivo = boletaService.leer(boleta);
        Unidad unidad = unidadRepo.findConBloqueoById(unidadId).orElseThrow();
        if (!abierto(mes)) {
            throw Montos.malo("Ya pasó el plazo para rendir ese mes");
        }
        if (transferenciaRepo.existsByUnidadIdAndMes(unidadId, mes.toString())) {
            throw conflicto("Ese mes ya se transfirió");
        }

        Usuario autor = usuarioRepo.findById(operadorId).orElseThrow();
        Gasto gasto = new Gasto();
        gasto.setQue(que);
        gasto.setParaQue(paraQue);
        gasto.setMonto(monto);
        gasto.setFecha(fecha);
        gasto.setSaleDe(SaleDe.UNIDAD);
        gasto.setUnidad(unidad);
        gasto.setEstado(Estado.POR_REVISAR);
        gasto.setUsuario(autor);
        gastoRepo.save(gasto);
        boletaService.guardar(gasto, archivo);
        registroService.registrar(autor, rol, "ENVIAR_COMPRA",
                "gasto " + gasto.getId() + ", unidad " + unidadId + ", " + monto + ": " + que);
        return new CompraFila(gasto.getId(), fecha, que, paraQue, monto, gasto.getEstado(), null, autor.getNombre());
    }

    @Transactional
    public void elegirTesorero(Long usuarioId, Long operadorId, String rol) {
        Long unidadId = alcance.propia(operadorId);
        Unidad unidad = unidadRepo.findConBloqueoById(unidadId).orElseThrow();
        if (!esDirigente(unidadId, usuarioId)) {
            throw Montos.malo("Elige a un dirigente activo de tu unidad");
        }
        unidad.setTesorero(usuarioRepo.getReferenceById(usuarioId));
        registrar(operadorId, rol, "ELEGIR_TESORERO_UNIDAD", "unidad " + unidadId + ", usuario " + usuarioId);
    }

    @Transactional
    public void revisar(Long gastoId, RevisionRequest datos, Long operadorId, String rol) {
        // Solo las compras de unidad tienen revisión
        Long unidadId = gastoRepo.unidadDe(gastoId).orElseThrow(() -> noExiste("La compra no existe"));
        unidadRepo.findConBloqueoById(unidadId);
        Gasto gasto = gastoRepo.findById(gastoId).orElseThrow();
        exigirRevisable(gasto);

        boolean aceptar = datos.aceptar();
        String motivo = aceptar ? null : Montos.texto(datos.motivo(), 300, "el motivo del rechazo");
        gasto.setEstado(aceptar ? Estado.ACEPTADO : Estado.RECHAZADO);
        gasto.setMotivo(motivo);
        registrar(operadorId, rol, aceptar ? "ACEPTAR_COMPRA" : "RECHAZAR_COMPRA",
                "gasto " + gastoId + ", unidad " + unidadId + (aceptar ? "" : ": " + motivo));
    }

    // Se revisa cuando se quiera, mientras el mes no se haya transferido
    private void exigirRevisable(Gasto gasto) {
        if (transferenciaRepo.existsByUnidadIdAndMes(gasto.getUnidad().getId(),
                YearMonth.from(gasto.getFecha()).toString())) {
            throw conflicto("Ese mes ya se transfirió");
        }
    }

    @Transactional
    public TransferenciaResponse transferir(Long unidadId, String pedido, LocalDate fecha, Long operadorId,
                                            String rol) {
        YearMonth mes = mes(pedido);
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate dia = fecha == null ? hoy : Montos.hastaHoy(fecha, hoy);
        Unidad unidad = unidadRepo.findConBloqueoById(unidadId).orElseThrow(() -> noExiste("La unidad no existe"));
        if (!hoy.isAfter(plazo(mes))) {
            throw conflicto("El mes se transfiere desde el día 8 del mes siguiente");
        }
        if (dia.isBefore(mes.atDay(1))) {
            throw Montos.malo("La transferencia no puede ser anterior al mes que devuelve");
        }
        if (transferenciaRepo.existsByUnidadIdAndMes(unidadId, mes.toString())) {
            throw conflicto("Ese mes ya se transfirió");
        }
        if (!gastoRepo.findByUnidadIdAndEstadoAndFechaBetween(unidadId, Estado.POR_REVISAR, mes.atDay(1),
                mes.atEndOfMonth()).isEmpty()) {
            throw conflicto("Quedan compras por revisar");
        }
        List<Gasto> aceptados = gastoRepo.findByUnidadIdAndEstadoAndFechaBetween(unidadId, Estado.ACEPTADO,
                mes.atDay(1), mes.atEndOfMonth());
        long monto = aceptados.stream().mapToLong(Gasto::getMonto).sum();

        // Con bloqueo: nadie desactiva la cuenta mientras se le transfiere
        Usuario recibe = unidadRepo.tesoreroDe(unidadId)
                .flatMap(usuarioRepo::findConBloqueoById)
                .filter(u -> esDirigente(unidadId, u.getId()))
                .orElse(null);
        // Con total 0 solo se cierra el mes: no hace falta a quién pagarle
        if (monto > 0 && recibe == null) {
            throw conflicto("La unidad debe elegir a su tesorero de unidad");
        }
        if (monto > dineroService.deUnidad(unidadId).queda()) {
            throw conflicto("Supera lo que queda de la unidad");
        }

        Transferencia transferencia = new Transferencia();
        transferencia.setUnidad(unidad);
        transferencia.setMes(mes.toString());
        transferencia.setFecha(dia);
        transferencia.setMonto(monto);
        transferencia.setRecibe(recibe);
        transferencia.setRegistradaPor(usuarioRepo.getReferenceById(operadorId));
        transferenciaRepo.save(transferencia);
        aceptados.forEach(g -> g.setTransferencia(transferencia));
        registrar(operadorId, rol, "TRANSFERIR_RENDICION", "unidad " + unidadId + ", mes " + mes + ", " + monto
                + (recibe == null ? "" : ", usuario " + recibe.getId()));
        return respuesta(transferencia);
    }

    // Sin dinero, los montos de la unidad van vacíos
    private RendicionResponse rendicion(Unidad unidad, YearMonth mes, DineroResponse.Unidad dinero,
                                        boolean conDirigentes) {
        List<CompraFila> compras = gastoRepo.compras(unidad.getId(), mes.atDay(1), mes.atEndOfMonth());
        List<OpcionResponse> dirigentes = usuarioRepo.dirigentesDe(unidad.getId());
        Usuario tesorero = unidad.getTesorero();
        return new RendicionResponse(unidad.getId(), unidad.getNombre(), mes.toString(), plazo(mes), abierto(mes),
                tesorero == null ? null : new TesoreroUnidadResponse(tesorero.getId(), tesorero.getNombre(),
                        dirigentes.stream().anyMatch(d -> d.id().equals(tesorero.getId()))),
                conDirigentes ? dirigentes : List.of(), compras,
                suma(compras.stream().filter(c -> c.estado() != Estado.RECHAZADO).toList()),
                suma(compras.stream().filter(c -> c.estado() == Estado.ACEPTADO).toList()),
                (int) compras.stream().filter(c -> c.estado() == Estado.POR_REVISAR).count(),
                transferenciaRepo.findByUnidadIdAndMes(unidad.getId(), mes.toString()).map(this::respuesta)
                        .orElse(null),
                dinero == null ? null : dinero.recaudado(), dinero == null ? null : dinero.gastado(),
                dinero == null ? null : dinero.queda(), dinero == null ? null : dinero.aporte());
    }

    private TransferenciaResponse respuesta(Transferencia t) {
        return new TransferenciaResponse(t.getFecha(), t.getMonto(),
                t.getRecibe() == null ? null : t.getRecibe().getNombre());
    }

    private long suma(List<CompraFila> compras) {
        return compras.stream().mapToLong(CompraFila::monto).sum();
    }

    private LocalDate plazo(YearMonth mes) {
        return mes.plusMonths(1).atDay(ULTIMO_DIA_PARA_RENDIR);
    }

    // Se rinde el mes en curso y, hasta el plazo, el anterior
    private boolean abierto(YearMonth mes) {
        LocalDate hoy = LocalDate.now(reloj);
        return !mes.isAfter(YearMonth.from(hoy)) && !hoy.isAfter(plazo(mes));
    }

    // Sin mes, el actual
    private YearMonth mes(String mes) {
        if (mes == null) {
            return YearMonth.now(reloj);
        }
        try {
            return YearMonth.parse(mes);
        } catch (DateTimeParseException e) {
            throw Montos.malo("El mes va como 2026-12");
        }
    }

    private boolean esDirigente(Long unidadId, Long usuarioId) {
        return usuarioRepo.dirigentesDe(unidadId).stream().anyMatch(d -> d.id().equals(usuarioId));
    }

    private Unidad unidad(Long id) {
        return unidadRepo.findById(id).orElseThrow(() -> noExiste("La unidad no existe"));
    }

    private void registrar(Long operadorId, String rol, String accion, String detalle) {
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, accion, detalle);
    }

    private ResponseStatusException noExiste(String mensaje) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, mensaje);
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}
