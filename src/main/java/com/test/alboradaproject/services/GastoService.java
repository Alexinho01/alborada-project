package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Boleta;
import com.test.alboradaproject.domain.entities.Gasto;
import com.test.alboradaproject.domain.entities.Gasto.Estado;
import com.test.alboradaproject.domain.entities.Gasto.SaleDe;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.GastoRepository;
import com.test.alboradaproject.repositories.UnidadRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;

// Los gastos del grupo y de formación
@Service
public class GastoService {

    @Autowired
    private Clock reloj;

    @Autowired
    private GastoRepository gastoRepo;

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
    public GastosResponse listar() {
        DineroResponse dinero = dineroService.calcular();
        return new GastosResponse(dinero.grupo(), dinero.formacion(), gastoRepo.delTesorero());
    }

    @Transactional
    public GastoFila anotar(GastoRequest datos, MultipartFile boleta, Long operadorId, String rol) {
        SaleDe saleDe = datos.saleDe();
        if (datos.cobroId() != null || saleDe != SaleDe.GRUPO && saleDe != SaleDe.FORMACION) {
            throw Montos.malo("El gasto sale del grupo o de formación");
        }
        String que = Montos.texto(datos.que(), 200, "en qué se gastó");
        String paraQue = datos.paraQue() == null || datos.paraQue().isBlank()
                ? null : Montos.texto(datos.paraQue(), 300, "para qué");
        long monto = Montos.entero(datos.monto());
        LocalDate fecha = Montos.hastaHoy(datos.fecha(), LocalDate.now(reloj));

        Boleta archivo = boletaService.leer(boleta);

        bloquearCaja();
        DineroResponse dinero = dineroService.calcular();
        long queda = (saleDe == SaleDe.GRUPO ? dinero.grupo() : dinero.formacion()).queda();
        if (monto > queda) {
            throw conflicto("Supera lo que queda: " + queda);
        }

        Usuario autor = usuarioRepo.findById(operadorId).orElseThrow();
        Gasto gasto = new Gasto();
        gasto.setQue(que);
        gasto.setParaQue(paraQue);
        gasto.setMonto(monto);
        gasto.setFecha(fecha);
        gasto.setSaleDe(saleDe);
        gasto.setEstado(Estado.ACEPTADO);
        gasto.setUsuario(autor);
        gastoRepo.save(gasto);
        boletaService.guardar(gasto, archivo);
        registroService.registrar(autor, rol, "ANOTAR_GASTO", "gasto " + gasto.getId() + ", " + monto
                + ", sale de " + (saleDe == SaleDe.GRUPO ? "grupo" : "formación") + ": " + que);
        return new GastoFila(gasto.getId(), fecha, que, paraQue, monto, saleDe, gasto.getEstado(), null,
                autor.getNombre());
    }

    @Transactional
    public void anular(Long id, String motivo, Long operadorId, String rol) {
        bloquearCaja();
        // Las compras de unidad no se anulan: se rechazan en la revisión
        Gasto gasto = gastoRepo.findById(id)
                .filter(g -> g.getSaleDe() == SaleDe.GRUPO || g.getSaleDe() == SaleDe.FORMACION)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El gasto no existe"));
        if (gasto.getEstado() == Estado.ANULADO) {
            throw conflicto("El gasto ya está anulado");
        }
        String texto = Montos.texto(motivo, 300, "el motivo");
        gasto.setEstado(Estado.ANULADO);
        gasto.setMotivo(texto);
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, "ANULAR_GASTO",
                "gasto " + id + ": " + texto);
    }

    // Un solo candado para lo del grupo y formación: dos gastos a la vez no pasan lo que queda
    private void bloquearCaja() {
        unidadRepo.findConBloqueoByOrderById();
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}
