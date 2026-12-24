package com.test.alboradaproject.config;

import com.test.alboradaproject.services.CobroService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Al arrancar recupera lo que no se creó mientras la app estuvo apagada
@Component
@Order(2)
public class TareaCobros implements ApplicationRunner {

    @Autowired
    private CobroService cobroService;

    @Override
    public void run(ApplicationArguments args) {
        cobroService.crearPendientes();
    }

    @Scheduled(cron = "0 10 0 * * *", zone = "America/Santiago")
    public void cadaDia() {
        cobroService.crearPendientes();
    }
}
