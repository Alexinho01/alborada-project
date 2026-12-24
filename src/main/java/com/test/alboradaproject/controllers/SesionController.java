package com.test.alboradaproject.controllers;

import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.services.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfLogoutHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SesionController {

    @Autowired
    private SesionService sesionService;

    @Autowired
    private CsrfTokenRepository csrfRepo;

    @Autowired
    private SessionRegistry registro;

    private final HttpSessionSecurityContextRepository sesiones = new HttpSessionSecurityContextRepository();

    @PostMapping("/sesion")
    public SesionResponse entrar(@Valid @RequestBody LoginRequest datos,
                                 HttpServletRequest request, HttpServletResponse response) {
        SesionResponse sesion = sesionService.entrar(datos.usuario(), datos.contrasena());
        Authentication auth = abrirSesion(sesion, request, response);
        // Si cambió mientras se abría la sesión, el cierre de sesiones no alcanzó a verla
        if (!sesionService.contrasenaVigente(sesion.id(), datos.contrasena())) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La contraseña cambió, vuelve a entrar");
        }
        new CsrfAuthenticationStrategy(csrfRepo).onAuthentication(auth, request, response);
        return sesion;
    }

    @GetMapping("/sesion")
    public SesionResponse ver(@AuthenticationPrincipal Sesion sesion, Authentication auth) {
        return sesionService.ver(sesion.id(), Sesion.rol(auth));
    }

    @DeleteMapping("/sesion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void salir(@AuthenticationPrincipal Sesion sesion, Authentication auth,
                      HttpServletRequest request, HttpServletResponse response) {
        sesionService.salir(sesion.id(), Sesion.rol(auth));
        new SecurityContextLogoutHandler().logout(request, response, auth);
        new CsrfLogoutHandler(csrfRepo).logout(request, response, auth);
    }

    @PutMapping("/sesion/rol")
    public SesionResponse cambiarRol(@Valid @RequestBody RolRequest datos,
                                     @AuthenticationPrincipal Sesion sesion, Authentication auth,
                                     HttpServletRequest request) {
        SesionResponse nueva = sesionService.cambiarRol(sesion.id(), Sesion.rol(auth), datos.rol());
        // No se vuelve a registrar: reviviría una sesión vencida durante esta petición
        HttpSession actual = request.getSession(false);
        if (actual == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        actual.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, contexto(nueva));
        return nueva;
    }

    @PostMapping("/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void crearContrasena(@Valid @RequestBody ContrasenaRequest datos) {
        Long usuarioId = sesionService.crearContrasena(datos.codigo(), datos.contrasena());
        // Recién aquí la transacción ya terminó bien
        cerrarSesiones(usuarioId);
    }

    private void cerrarSesiones(Long usuarioId) {
        for (Object principal : registro.getAllPrincipals()) {
            if (principal instanceof Sesion sesion && sesion.id().equals(usuarioId)) {
                registro.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
            }
        }
    }

    private Authentication abrirSesion(SesionResponse sesion,
                                       HttpServletRequest request, HttpServletResponse response) {
        SecurityContext contexto = contexto(sesion);
        SecurityContextHolder.setContext(contexto);
        Authentication auth = contexto.getAuthentication();

        // Id nuevo para que no sirva uno fijado antes de entrar
        String idAnterior = request.getSession().getId();
        String idNuevo = request.changeSessionId();
        // El login es propio: nadie más anota la sesión en el registro
        registro.removeSessionInformation(idAnterior);
        registro.registerNewSession(idNuevo, auth.getPrincipal());
        sesiones.saveContext(contexto, request, response);
        return auth;
    }

    private SecurityContext contexto(SesionResponse sesion) {
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new Sesion(sesion.id(), sesion.nombre()), null,
                List.of(new SimpleGrantedAuthority(sesion.rol()))));
        return contexto;
    }
}
