package com.rentapi.rentapi.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/** Envía por Expo Push las notificaciones pendientes. */
@Slf4j
@Service
public class EnvioPushService {

    private static final String EXPO = "https://exp.host/--/api/v2/push";
    // Con más avisos que esto para una alerta se manda un solo resumen
    private static final int MAX_SUELTOS = 3;

    record Pendiente(long id, long alertaId, long dispositivoId, String token, String tipo,
                     BigDecimal precio, String ciudad, String barrio, String url) {}

    record Mensaje(String to, String title, String body, Map<String, String> data,
                   String channelId, String sound) {}

    record Envio(Mensaje mensaje, long dispositivoId, List<Long> ids) {}

    private final JdbcTemplate jdbc;
    private final RestClient http;

    @Autowired
    public EnvioPushService(JdbcTemplate jdbc) {
        this(jdbc, RestClient.builder().requestFactory(conTiempoLimite()));
    }

    EnvioPushService(JdbcTemplate jdbc, RestClient.Builder builder) {
        this.jdbc = jdbc;
        this.http = builder.baseUrl(EXPO).build();
    }

    private static SimpleClientHttpRequestFactory conTiempoLimite() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(20_000);
        return factory;
    }

    /** Un fallo al enviar no debe hacer fallar el procesado: lo no enviado sigue pendiente. */
    public void enviarPendientes() {
        try {
            revisarRecibos();
            enviar();
        } catch (RuntimeException e) {
            log.warn("No se han podido enviar los avisos push: {}", e.getMessage());
        }
    }

    private void enviar() {
        // Lo que lleva más de un día esperando ya no interesa como aviso
        jdbc.update("UPDATE notificaciones SET estado = 'DESCARTADA' "
                + "WHERE estado = 'PENDIENTE' AND created_at < now() - interval '24 hours'");

        List<Pendiente> pendientes = jdbc.query("""
                SELECT n.id, n.alerta_id, d.id AS dispositivo_id, d.token_push, n.tipo, n.precio,
                       c.nombre AS ciudad, b.nombre AS barrio, p.url
                FROM notificaciones n
                JOIN alertas a ON a.id = n.alerta_id AND a.activa
                JOIN dispositivos d ON d.id = a.dispositivo_id AND d.activo AND d.token_push IS NOT NULL
                JOIN pisos p ON p.id = n.piso_id
                JOIN ciudades c ON c.id = a.ciudad_id
                LEFT JOIN barrios b ON b.id = p.barrio_id
                WHERE n.estado = 'PENDIENTE'
                ORDER BY n.id
                """, (rs, i) -> new Pendiente(rs.getLong("id"), rs.getLong("alerta_id"),
                rs.getLong("dispositivo_id"), rs.getString("token_push"), rs.getString("tipo"),
                rs.getBigDecimal("precio"), rs.getString("ciudad"), rs.getString("barrio"), rs.getString("url")));

        List<Envio> envios = agrupar(pendientes);
        // Expo admite hasta 100 mensajes por petición
        for (int i = 0; i < envios.size(); i += 100) {
            List<Envio> lote = envios.subList(i, Math.min(i + 100, envios.size()));
            JsonNode respuesta = http.post().uri("/send")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(lote.stream().map(Envio::mensaje).toList())
                    .retrieve().body(JsonNode.class);
            JsonNode tickets = respuesta == null ? null : respuesta.path("data");
            for (int j = 0; tickets != null && j < Math.min(lote.size(), tickets.size()); j++) {
                anotar(lote.get(j), tickets.get(j));
            }
        }
    }

    private void anotar(Envio envio, JsonNode ticket) {
        if ("ok".equals(ticket.path("status").asText())) {
            envio.ids().forEach(id ->
                    jdbc.update("UPDATE notificaciones SET estado = 'ENVIADA' WHERE id = ?", id));
            jdbc.update("INSERT INTO push_tickets (id, dispositivo_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    ticket.path("id").asText(), envio.dispositivoId());
        } else {
            tratarError(ticket, envio.dispositivoId());
        }
    }

    // Expo tarda unos minutos en saber si Google entregó el aviso; se mira en la siguiente tanda
    private void revisarRecibos() {
        jdbc.update("DELETE FROM push_tickets WHERE created_at < now() - interval '24 hours'");
        Map<String, Long> tickets = new LinkedHashMap<>();
        jdbc.query("SELECT id, dispositivo_id FROM push_tickets "
                        + "WHERE created_at < now() - interval '15 minutes' LIMIT 1000",
                rs -> {
                    tickets.put(rs.getString("id"), rs.getLong("dispositivo_id"));
                });
        if (tickets.isEmpty()) {
            return;
        }
        JsonNode respuesta = http.post().uri("/getReceipts")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", tickets.keySet()))
                .retrieve().body(JsonNode.class);
        if (respuesta == null) {
            return;
        }
        respuesta.path("data").fields().forEachRemaining(recibo -> {
            Long dispositivo = tickets.get(recibo.getKey());
            if (dispositivo == null) {
                return;
            }
            if (!"ok".equals(recibo.getValue().path("status").asText())) {
                tratarError(recibo.getValue(), dispositivo);
            }
            jdbc.update("DELETE FROM push_tickets WHERE id = ?", recibo.getKey());
        });
    }

    private void tratarError(JsonNode resultado, long dispositivoId) {
        String error = resultado.path("details").path("error").asText();
        log.warn("Aviso push rechazado (dispositivo {}): {} {}",
                dispositivoId, error, resultado.path("message").asText());
        if ("DeviceNotRegistered".equals(error)) {
            jdbc.update("UPDATE dispositivos SET token_push = NULL WHERE id = ?", dispositivoId);
        }
    }

    static List<Envio> agrupar(List<Pendiente> pendientes) {
        List<Envio> envios = new ArrayList<>();
        Map<Long, List<Pendiente>> porAlerta = pendientes.stream()
                .collect(Collectors.groupingBy(Pendiente::alertaId, LinkedHashMap::new, Collectors.toList()));

        for (List<Pendiente> grupo : porAlerta.values()) {
            if (grupo.size() <= MAX_SUELTOS) {
                for (Pendiente p : grupo) {
                    String titulo = ("NUEVO".equals(p.tipo()) ? "Nuevo: " : "Ha bajado: ") + euros(p.precio()) + "/mes";
                    String lugar = p.barrio() == null ? p.ciudad() : p.barrio() + ", " + p.ciudad();
                    Map<String, String> datos = p.url() == null
                            ? Map.of("pantalla", "avisos") : Map.of("url", p.url());
                    envios.add(new Envio(mensaje(p.token(), titulo, lugar, datos),
                            p.dispositivoId(), List.of(p.id())));
                }
            } else {
                Pendiente primero = grupo.get(0);
                long nuevos = grupo.stream().filter(p -> "NUEVO".equals(p.tipo())).count();
                long bajadas = grupo.size() - nuevos;
                List<String> partes = new ArrayList<>();
                if (nuevos > 0) partes.add(nuevos + (nuevos == 1 ? " nuevo" : " nuevos"));
                if (bajadas > 0) partes.add(bajadas + (bajadas == 1 ? " bajada" : " bajadas"));
                BigDecimal minimo = grupo.stream().map(Pendiente::precio).min(Comparator.naturalOrder()).orElseThrow();
                envios.add(new Envio(
                        mensaje(primero.token(), primero.ciudad() + ": " + String.join(", ", partes),
                                "Desde " + euros(minimo) + "/mes", Map.of("pantalla", "avisos")),
                        primero.dispositivoId(), grupo.stream().map(Pendiente::id).toList()));
            }
        }
        return envios;
    }

    private static Mensaje mensaje(String token, String titulo, String texto, Map<String, String> datos) {
        return new Mensaje(token, titulo, texto, datos, "avisos", "default");
    }

    private static String euros(BigDecimal precio) {
        return precio.setScale(0, RoundingMode.HALF_UP).toPlainString() + " €";
    }
}
