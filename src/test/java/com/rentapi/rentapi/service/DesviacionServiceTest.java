package com.rentapi.rentapi.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DesviacionServiceTest {

    @Test
    void etiquetas() {
        assertThat(DesviacionService.etiqueta(null)).isNull();
        assertThat(DesviacionService.etiqueta(-12)).isEqualTo("12 % por debajo del barrio");
        assertThat(DesviacionService.etiqueta(-5)).isEqualTo("en la media del barrio");
        assertThat(DesviacionService.etiqueta(8)).isEqualTo("8 % por encima del barrio");
        assertThat(DesviacionService.porDebajo(-6)).isTrue();
        assertThat(DesviacionService.porDebajo(-5)).isFalse();
        assertThat(DesviacionService.porDebajo(null)).isFalse();
    }
}
