package com.rentapi.rentapi.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VigilanteServiceTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final EnvioPushService envio = mock(EnvioPushService.class);
    private final VigilanteService vigilante = new VigilanteService(jdbc, envio, 12);

    @Test
    void avisaSiUnPortalLlevaDemasiadoSinDatos() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq("idealista"))).thenReturn(0);
        when(envio.avisarATodos(anyString(), anyString())).thenReturn(true);

        vigilante.revisarPortal("idealista", 14);

        verify(envio).avisarATodos(eq("Idealista sin datos"), contains("14 horas"));
    }

    @Test
    void noRepiteElAvisoDelMismoDiaNiAvisaSiHayDatos() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq("idealista"))).thenReturn(1);

        vigilante.revisarPortal("idealista", 14);
        vigilante.revisarPortal("habitaclia", 2);

        verify(envio, never()).avisarATodos(anyString(), anyString());
    }
}
