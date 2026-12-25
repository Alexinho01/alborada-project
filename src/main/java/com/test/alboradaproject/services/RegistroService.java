package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.RegistroResponse;
import com.test.alboradaproject.dto.TipoRegistro;
import com.test.alboradaproject.repositories.RegistroCambioRepository;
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
import java.util.Locale;

@Service
public class RegistroService {

    @Autowired
    private Clock reloj;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private NombresRegistro nombresRegistro;

    @Transactional
    public void registrar(Usuario usuario, String rol, String accion, String detalle) {
        RegistroCambio registro = new RegistroCambio();
        registro.setUsuario(usuario);
        registro.setRol(rol);
        registro.setFecha(LocalDateTime.now(reloj));
        registro.setAccion(accion);
        registro.setDetalle(detalle);
        registroRepo.save(registro);
    }

    @Transactional
    public List<RegistroResponse> listar(int pagina, TipoRegistro tipo, String buscar, Long usuarioId,
                                         Long adminId, String rol) {
        String texto = buscar == null ? "" : buscar.strip().toLowerCase(Locale.ROOT);
        if (texto.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Busca con hasta 100 caracteres");
        }
        // % y _ se buscan tal cual
        String como = "%" + texto.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        TipoRegistro pedido = tipo == null ? TipoRegistro.ENTRADAS : tipo;

        List<RegistroResponse> registros = nombresRegistro.poner(registroRepo.listar(tipo == null,
                pedido.acciones(), pedido == TipoRegistro.ENTRADAS, usuarioId == null,
                usuarioId == null ? 0 : usuarioId, texto.isEmpty(), como,
                texto.isEmpty() ? "(?!)" : nombresRegistro.patron(como), PageRequest.of(pagina, 50)));
        // Después de consultar, para que la propia consulta no salga en su resultado
        registrar(usuarioRepo.getReferenceById(adminId), rol, "VER_REGISTRO", "página " + pagina);
        return registros;
    }
}
