package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.MovimientoSaldo;
import com.test.alboradaproject.domain.entities.Pago;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.BeneficiarioRepository;
import com.test.alboradaproject.repositories.CobroRepository;
import com.test.alboradaproject.repositories.MovimientoSaldoRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class SaldoService {

    // Lo que pasa al grupo al retirarse; DineroService lo suma por este texto
    public static final String RETIRO = "Retiro: queda para el grupo";

    @Autowired
    private Clock reloj;

    @Autowired
    private MovimientoSaldoRepository movimientoRepo;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    public List<SaldoResponse> listar() {
        return movimientoRepo.saldos();
    }

    // El propio primero y después los de sus hermanos (*)
    public List<SaldoDisponibleResponse> disponibles(Long beneficiarioId) {
        List<Long> familia = beneficiarioRepo.conSusHermanos(beneficiarioId);
        return movimientoRepo.saldos().stream()
                .filter(s -> familia.contains(s.beneficiarioId()) && s.saldo().signum() > 0)
                .sorted(Comparator.comparing((SaldoResponse s) -> !s.beneficiarioId().equals(beneficiarioId))
                        .thenComparing(SaldoResponse::nombre))
                .map(s -> new SaldoDisponibleResponse(s.beneficiarioId(), s.nombre(), s.saldo()))
                .toList();
    }

    // El tesorero, el administrador y sus apoderados; los dirigentes no
    public SaldoDetalleResponse deBeneficiario(Long id, Long operadorId, String rol) {
        boolean todo = rol.equals("ROLE_TESORERO") || rol.equals("ROLE_ADMIN");
        if (!todo && !(rol.equals("ROLE_APODERADO")
                && beneficiarioRepo.esVisible(id, false, null, operadorId))) {
            throw error(HttpStatus.FORBIDDEN, "No tienes permiso sobre este beneficiario");
        }
        if (!beneficiarioRepo.existsById(id)) {
            throw error(HttpStatus.NOT_FOUND, "El beneficiario no existe");
        }
        return new SaldoDetalleResponse(movimientoRepo.saldo(id), movimientoRepo.deBeneficiario(id));
    }

    // El saldo que trae de antes; un monto negativo corrige uno mal cargado
    @Transactional
    public void cargar(SaldoRequest datos, Long operadorId, String rol) {
        BigDecimal monto = datos.monto();
        ValorService.validarMonto(monto.abs());
        if (datos.motivo().strip().equals(RETIRO)) {
            throw error(HttpStatus.BAD_REQUEST, "Ese motivo lo usa el sistema al retirar a alguien");
        }
        beneficiarioRepo.findConBloqueoById(datos.beneficiarioId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El beneficiario no existe"));
        if (movimientoRepo.saldo(datos.beneficiarioId()).add(monto).signum() < 0) {
            throw error(HttpStatus.CONFLICT, "No se puede quitar más saldo del que tiene");
        }
        Usuario quien = usuarioRepo.getReferenceById(operadorId);
        agregar(datos.beneficiarioId(), monto, datos.motivo().strip(), null, null, quien);
        registroService.registrar(quien, rol, "CARGAR_SALDO", "beneficiario " + datos.beneficiarioId() + ", "
                + monto.stripTrailingZeros().toPlainString() + ": " + datos.motivo().strip());
    }

    // El dueño ya viene bloqueado: así dos usos a la vez no gastan el mismo saldo
    @Transactional
    public void usar(Long duenioId, BigDecimal monto, String motivo, Pago pago, Usuario quien) {
        if (movimientoRepo.saldo(duenioId).compareTo(monto) < 0) {
            throw error(HttpStatus.CONFLICT, "El saldo no alcanza");
        }
        agregar(duenioId, monto.negate(), motivo, null, pago, quien);
    }

    // Deja en cero lo ligado a ese pago: devuelve lo usado y quita lo que sus ventas sumaron.
    // El motivo escrito al anular va solo al registro: puede nombrar a otra familia
    @Transactional
    public void revertir(Pago pago, Usuario quien) {
        for (SaldoNeto neto : movimientoRepo.delPago(pago.getId())) {
            agregar(neto.beneficiarioId(), neto.monto().negate(), "Se anuló el pago", neto.cobroId(),
                    pago, quien);
        }
    }

    // Toda fila pasa por aquí: el saldo nunca queda bajo cero
    @Transactional
    public void agregar(Long beneficiarioId, BigDecimal monto, String motivo, Long cobroId, Pago pago, Usuario quien) {
        if (monto.signum() < 0 && movimientoRepo.saldo(beneficiarioId).add(monto).signum() < 0) {
            throw error(HttpStatus.CONFLICT, "Ese saldo ya se usó. Primero anula el pago donde se usó");
        }
        MovimientoSaldo movimiento = new MovimientoSaldo();
        movimiento.setBeneficiario(beneficiarioRepo.getReferenceById(beneficiarioId));
        movimiento.setFecha(LocalDateTime.now(reloj));
        movimiento.setMonto(monto);
        movimiento.setMotivo(motivo);
        movimiento.setCobro(cobroId == null ? null : cobroRepo.getReferenceById(cobroId));
        movimiento.setPago(pago);
        movimiento.setRegistradoPor(quien);
        movimientoRepo.save(movimiento);
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
