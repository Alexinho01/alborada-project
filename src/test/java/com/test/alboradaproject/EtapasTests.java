package com.test.alboradaproject;

import com.test.alboradaproject.services.Etapas;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class EtapasTests {

    private static final LocalDate HOY = LocalDate.of(2026, 5, 10);

    @Test
    void correspondeSegunLaEdadCumplida() {
        assertThat(etapa("Golondrinas", 6)).isEqualTo("Pichón");
        assertThat(etapa("Golondrinas", 7)).isEqualTo("Pichón");
        assertThat(etapa("Golondrinas", 10)).isEqualTo("Guía de Vuelo");
        assertThat(etapa("Lobatos", 8)).isEqualTo("Saltador");
        assertThat(etapa("Guías", 12)).isEqualTo("Amanecer");
        assertThat(etapa("Scouts", 14)).isEqualTo("Cóndor");
        assertThat(etapa("Scouts", 18)).isEqualTo("Cóndor");
        // El día antes de cumplir sigue en la anterior
        assertThat(Etapas.corresponde("Scouts", HOY.minusYears(12).plusDays(1), HOY)).isEqualTo("Cernícalo");
    }

    @Test
    void sinEdadEnLaUnidadOSinFechaNoSeCalcula() {
        assertThat(etapa("Pioneros", 16)).isNull();
        assertThat(etapa("Caminantes", 19)).isNull();
        assertThat(Etapas.corresponde("Scouts", null, HOY)).isNull();
        assertThat(Etapas.esDe("Pioneros", "Cumbre")).isTrue();
        assertThat(Etapas.esDe("Pioneros", "Fuego")).isFalse();
    }

    private String etapa(String unidad, int edad) {
        return Etapas.corresponde(unidad, HOY.minusYears(edad), HOY);
    }
}
