package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.RegistroCambio;
import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.RegistroResponse;
import com.test.alboradaproject.repositories.RegistroCambioRepository;
import com.test.alboradaproject.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class RegistroService {

    @Autowired
    private Clock reloj;

    @Autowired
    private RegistroCambioRepository registroRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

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
    public List<RegistroResponse> listar(int pagina, Long adminId, String rol) {
        List<RegistroResponse> registros = registroRepo.listar(PageRequest.of(pagina, 50));
        // Después de consultar, para que la propia consulta no salga en su resultado
        registrar(usuarioRepo.getReferenceById(adminId), rol, "VER_REGISTRO", "página " + pagina);
        return registros;
    }
}
