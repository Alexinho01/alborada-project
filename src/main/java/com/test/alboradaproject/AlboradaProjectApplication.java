package com.test.alboradaproject;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// El login es propio: sin esto Spring crea un usuario por defecto y muestra su clave en el log
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AlboradaProjectApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlboradaProjectApplication.class, args);
    }

}
