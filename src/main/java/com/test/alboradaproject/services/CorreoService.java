package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Usuario;
import com.test.alboradaproject.dto.EstadoCorreo;
import com.test.alboradaproject.repositories.UsuarioRepository;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

// Sin @Transactional: se llama cuando el enlace ya quedó guardado, sin nada bloqueado
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    // Texto plano: así el servicio de correo no cambia el enlace para contar clics
    private static final String TEXTO = """
            Hola %s:

            Ya tienes una cuenta en Alborada, la aplicación del Grupo Guías y Scouts Alborada. Para entrar, crea tu contraseña aquí:

            %s

            El enlace dura 48 horas y sirve una sola vez. Si venció, pídele otro al administrador.

            Si no esperabas este correo, no tienes que hacer nada.

            Este correo se envía solo. Nadie lee las respuestas.
            """;

    @Autowired
    private JavaMailSender correo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Value("${spring.mail.host:}")
    private String servidor;

    @Value("${app.correo.remitente}")
    private String remitente;

    // Devuelve null si no había nada que enviar
    public EstadoCorreo enviarEnlace(Long usuarioId, String enlace) {
        if (enlace == null || servidor.isBlank()) {
            return null;
        }
        try {
            Usuario usuario = usuarioRepo.findById(usuarioId).orElseThrow();
            if (usuario.getEmail() == null) {
                return null;
            }
            MimeMessage mensaje = correo.createMimeMessage();
            MimeMessageHelper datos = new MimeMessageHelper(mensaje, "UTF-8");
            datos.setFrom(remitente, "Guías y Scouts Alborada");
            // Estricto: una sola dirección y sin saltos de línea
            datos.setTo(new InternetAddress(usuario.getEmail(), true));
            datos.setSubject("Crea tu contraseña de Alborada");
            datos.setText(TEXTO.formatted(usuario.getNombre().replaceAll("\\R", " "), enlace));
            correo.send(mensaje);
            return EstadoCorreo.ENVIADO;
        } catch (Exception e) {
            // Solo la clase: el mensaje del error puede traer la dirección
            log.warn("No se pudo enviar el correo a la cuenta {}: {}", usuarioId, e.getClass().getSimpleName());
            return EstadoCorreo.FALLO;
        }
    }
}
