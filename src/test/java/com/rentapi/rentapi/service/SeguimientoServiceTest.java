package com.rentapi.rentapi.service;

import com.rentapi.rentapi.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SeguimientoServiceTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final SeguimientoService service = new SeguimientoService(jdbc, mock(DesviacionService.class));

    @Test
    void noSePuedeSeguirMasDelMaximo() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(9L), eq(5L))).thenReturn(0);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(9L))).thenReturn(SeguimientoService.MAXIMO);

        assertThatThrownBy(() -> service.seguir(9L, 5L)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unAnuncioRetiradoNoSePuedeSeguir() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);

        assertThatThrownBy(() -> service.seguir(9L, 5L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
