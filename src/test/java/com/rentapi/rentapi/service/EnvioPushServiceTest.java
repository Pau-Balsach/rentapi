package com.rentapi.rentapi.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class EnvioPushServiceTest {

    private static EnvioPushService.Pendiente pendiente(long id, String tipo, String precio) {
        return new EnvioPushService.Pendiente(id, 3L, 9L, "ExponentPushToken[abc]", tipo,
                new BigDecimal(precio), "Girona", "Palau", "https://ejemplo/" + id, null);
    }

    @Test
    void pocosAvisos_unoPorAnuncioConSuEnlace() {
        var envios = EnvioPushService.agrupar(List.of(pendiente(1, "NUEVO", "700"), pendiente(2, "BAJADA", "800")));

        assertThat(envios).hasSize(2);
        assertThat(envios.get(0).mensaje().title()).isEqualTo("Nuevo: 700 €/mes");
        assertThat(envios.get(1).mensaje().data()).containsEntry("url", "https://ejemplo/2");
    }

    @Test
    void muchosAvisos_unSoloResumen() {
        var envios = EnvioPushService.agrupar(List.of(pendiente(1, "NUEVO", "700"), pendiente(2, "BAJADA", "650"),
                pendiente(3, "BAJADA", "800"), pendiente(4, "BAJADA", "900")));

        assertThat(envios).hasSize(1);
        assertThat(envios.get(0).mensaje().title()).isEqualTo("Girona: 1 nuevo, 3 bajadas");
        assertThat(envios.get(0).mensaje().body()).isEqualTo("Desde 650 €/mes");
        assertThat(envios.get(0).ids()).containsExactly(1L, 2L, 3L, 4L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void marcaEnviadasYOlvidaLosMovilesDadosDeBaja() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class)))
                .thenReturn(List.of(pendiente(1, "NUEVO", "700"), pendiente(2, "NUEVO", "800")));
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer expo = MockRestServiceServer.bindTo(builder).build();
        expo.expect(requestTo("https://exp.host/--/api/v2/push/send"))
                .andExpect(jsonPath("$[0].to").value("ExponentPushToken[abc]"))
                .andRespond(withSuccess("""
                        {"data":[{"status":"ok","id":"t1"},
                                 {"status":"error","message":"x","details":{"error":"DeviceNotRegistered"}}]}
                        """, MediaType.APPLICATION_JSON));

        servicio(jdbc, builder, "2026-12-26T12:00:00Z").enviarPendientes();

        expo.verify();
        verify(jdbc).update("UPDATE notificaciones SET estado = 'ENVIADA' WHERE id = ?", 1L);
        verify(jdbc, never()).update("UPDATE notificaciones SET estado = 'ENVIADA' WHERE id = ?", 2L);
        verify(jdbc).update("UPDATE dispositivos SET token_push = NULL WHERE id = ?", 9L);
    }

    private static EnvioPushService servicio(JdbcTemplate jdbc, RestClient.Builder builder, String ahora) {
        return new EnvioPushService(jdbc, builder, Clock.fixed(Instant.parse(ahora), ZoneOffset.UTC), 23, 8, 10);
    }

    @Test
    void avisosDeUnPisoSeguido() {
        var bajada = EnvioPushService.deSeguido(new EnvioPushService.Cambio(1L, 9L, "t", false,
                new BigDecimal("650"), new BigDecimal("700"), "Palau, Girona", "https://ejemplo/1"));
        var retirado = EnvioPushService.deSeguido(new EnvioPushService.Cambio(2L, 9L, "t", true,
                new BigDecimal("650"), new BigDecimal("650"), "Palau, Girona", "https://ejemplo/2"));

        assertThat(bajada.mensaje().title()).isEqualTo("Ha bajado un piso que sigues: 650 €/mes");
        assertThat(bajada.mensaje().body()).isEqualTo("Palau, Girona · antes 700 €");
        assertThat(bajada.mensaje().data()).containsEntry("url", "https://ejemplo/1");
        assertThat(retirado.mensaje().data()).containsEntry("pantalla", "seguidos");
    }

    @Test
    void deNocheNoSeEnviaNada() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer expo = MockRestServiceServer.bindTo(builder).build();

        // 22:30 UTC son las 23:30 en Madrid
        servicio(jdbc, builder, "2026-12-26T22:30:00Z").enviarPendientes();

        expo.verify();
        assertThat(servicio(jdbc, builder, "2026-12-26T06:59:00Z").enSilencio()).isTrue();
        assertThat(servicio(jdbc, builder, "2026-12-26T07:00:00Z").enSilencio()).isFalse();
    }
}
