package com.rentapi.rentapi.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class PresupuestoServiceTest {

    private final PresupuestoService service =
            new PresupuestoService(mock(JdbcTemplate.class), mock(DesviacionService.class));

    @Test
    void exigeCiudadYPrecioPositivo() {
        assertThatThrownBy(() -> service.barrios(" ", BigDecimal.TEN, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.barrios("girona", BigDecimal.ZERO, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sinAnunciosElTotalEsCero() {
        assertThat(service.barrios("girona", BigDecimal.TEN, null, null).total()).isZero();
    }
}
