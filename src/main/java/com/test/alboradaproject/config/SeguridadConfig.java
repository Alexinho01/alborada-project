package com.test.alboradaproject.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import jakarta.servlet.DispatcherType;

@Configuration
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http, CsrfTokenRepository csrfRepo,
                                       SessionRegistry sesiones) throws Exception {
        http
                .authorizeHttpRequests(rutas -> rutas
                        // Sin esto los mensajes de error no llegan al cliente
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/sesion", "/api/contrasena").permitAll()
                        .requestMatchers("/api/usuarios/**", "/api/registro-cambios/**").hasAuthority("ROLE_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/valores")
                        .hasAnyAuthority("ROLE_TESORERO", "ROLE_ADMIN", "ROLE_RESPONSABLE_GRUPO")
                        // La corrección de la credencial: uno propone y otros dos confirman
                        .requestMatchers(HttpMethod.POST, "/api/valores/credencial").hasAuthority("ROLE_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/valores/*/confirmar")
                        .hasAnyAuthority("ROLE_TESORERO", "ROLE_RESPONSABLE_GRUPO")
                        .requestMatchers("/api/valores/**", "/api/credenciales/**", "/api/pagos/**",
                                "/api/cobros/**")
                        .hasAnyAuthority("ROLE_TESORERO", "ROLE_ADMIN")
                        .anyRequest().authenticated())
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfRepo))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                // Sin límite de sesiones: el registro sirve para cerrarlas al cambiar la contraseña
                .sessionManagement(s -> s.sessionConcurrency(c -> c
                        .maximumSessions(-1)
                        .sessionRegistry(sesiones)
                        .expiredSessionStrategy(evento -> evento.getResponse().setStatus(401))))
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    // El frontend lee la cookie XSRF-TOKEN y la devuelve en el encabezado X-XSRF-TOKEN
    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    // Avisa al registro cuando una sesión termina
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
