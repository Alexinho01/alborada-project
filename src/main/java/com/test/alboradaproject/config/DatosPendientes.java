package com.test.alboradaproject.config;

import com.test.alboradaproject.dto.Sesion;
import com.test.alboradaproject.repositories.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Mientras a un apoderado le falten datos, solo puede entrar, salir, cambiar de rol y completarlos (HU051)
@Configuration
public class DatosPendientes implements WebMvcConfigurer, HandlerInterceptor {

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(this)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/sesion/**", "/api/contrasena", "/api/mis-datos");
    }

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse respuesta, Object destino) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Sesion sesion
                && Sesion.rol(auth).equals("ROLE_APODERADO") && usuarioRepo.faltanDatos(sesion.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Completa tus datos para seguir");
        }
        return true;
    }
}
