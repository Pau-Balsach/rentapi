package com.rentapi.rentapi.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.ZoneId;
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
                     BigDecimal precio, String ciudad, String barrio, String url, Integer desviacion) {}

    record Mensaje(String to, String title, String body, Map<String, String> data,
                   String channelId, String sound) {}

    // Cambio en un piso seguido: bajada de precio o anuncio retirado
    record Cambio(long seguimientoId, long dispositivoId, String token, boolean retirado,
                  BigDecimal precio, BigDecimal antes, String lugar, String url) {}

    record Envio(Mensaje mensaje, long dispositivoId, List<Long> ids, Cambio cambio) {
        Envio(Mensaje mensaje, long dispositivoId, List<Long> ids) {
            this(mensaje, dispositivoId, ids, null);
        }
    }

    private final JdbcTemplate jdbc;
    private final RestClient http;

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private final Clock reloj;
    private final int silencioDesde;
    private final int silencioHasta;
    private final int maximoDiario;

    @Autowired
    public EnvioPushService(JdbcTemplate jdbc,
                            @Value("${APP_SILENCIO_DESDE:23}") int silencioDesde,
                            @Value("${APP_SILENCIO_HASTA:8}") int silencioHasta,
                            @Value("${APP_MAX_PUSH_DIA:10}") int maximoDiario) {
        this(jdbc, RestClient.builder().requestFactory(conTiempoLimite()), Clock.systemUTC(),
                silencioDesde, silencioHasta, maximoDiario);
    }

    EnvioPushService(JdbcTemplate jdbc, RestClient.Builder builder, Clock reloj,
                     int silencioDesde, int silencioHasta, int maximoDiario) {
        this.jdbc = jdbc;
        this.http = builder.baseUrl(EXPO).build();
        this.reloj = reloj;
        this.silencioDesde = silencioDesde;
        this.silencioHasta = silencioHasta;
        this.maximoDiario = maximoDiario;
    }

    /** Hora de Madrid en la que no se molesta. Desde = hasta desactiva el silencio. */
    boolean enSilencio() {
        int hora = reloj.instant().atZone(ZONA).getHour();
        return silencioDesde <= silencioHasta
                ? hora >= silencioDesde && hora < silencioHasta
                : hora >= silencioDesde || hora < silencioHasta;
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

        // Lo que no sale ahora sigue pendiente para la siguiente tanda
        if (enSilencio()) {
            return;
        }

        List<Pendiente> pendientes = jdbc.query("""
                SELECT n.id, n.alerta_id, d.id AS dispositivo_id, d.token_push, n.tipo, n.precio,
                       c.nombre AS ciudad, b.nombre AS barrio, p.url, pd.desviacion
                FROM notificaciones n
                JOIN alertas a ON a.id = n.alerta_id AND a.activa
                JOIN dispositivos d ON d.id = a.dispositivo_id AND d.activo AND d.token_push IS NOT NULL
                JOIN pisos p ON p.id = n.piso_id
                JOIN ciudades c ON c.id = a.ciudad_id
                LEFT JOIN barrios b ON b.id = p.barrio_id
                LEFT JOIN pisos_desviacion pd ON pd.piso_id = p.id
                WHERE n.estado = 'PENDIENTE'
                ORDER BY n.id
                """, (rs, i) -> new Pendiente(rs.getLong("id"), rs.getLong("alerta_id"),
                rs.getLong("dispositivo_id"), rs.getString("token_push"), rs.getString("tipo"),
                rs.getBigDecimal("precio"), rs.getString("ciudad"), rs.getString("barrio"), rs.getString("url"),
                rs.getObject("desviacion", Integer.class)));

        List<Envio> todos = new ArrayList<>(agrupar(pendientes));
        cambiosEnSeguidos().forEach(c -> todos.add(deSeguido(c)));
        List<Envio> envios = hastaElMaximo(todos, enviadosHoy());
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

    private List<Cambio> cambiosEnSeguidos() {
        // Si el precio sube o el anuncio reaparece, se vuelve a empezar desde ahí
        jdbc.update("UPDATE seguimientos s SET precio_visto = p.precio_mes FROM pisos p "
                + "WHERE p.id = s.piso_id AND p.precio_mes > s.precio_visto");
        jdbc.update("UPDATE seguimientos s SET retirado_avisado = false FROM pisos p "
                + "WHERE p.id = s.piso_id AND p.activo AND s.retirado_avisado");
        // Si una alerta ya avisa a ese móvil de la misma bajada, no se repite
        jdbc.update("""
                UPDATE seguimientos s SET precio_visto = p.precio_mes FROM pisos p
                WHERE p.id = s.piso_id AND p.precio_mes < s.precio_visto
                  AND EXISTS (SELECT 1 FROM notificaciones n JOIN alertas a ON a.id = n.alerta_id AND a.activa
                              WHERE a.dispositivo_id = s.dispositivo_id AND n.piso_id = s.piso_id
                                AND n.precio = p.precio_mes AND n.estado <> 'DESCARTADA'
                                AND n.created_at > now() - interval '48 hours')
                """);

        List<Cambio> cambios = new ArrayList<>();
        jdbc.query("""
                SELECT s.id, s.dispositivo_id, d.token_push, NOT p.activo AS retirado, p.precio_mes,
                       s.precio_visto, c.nombre AS ciudad, b.nombre AS barrio, p.url
                FROM seguimientos s
                JOIN dispositivos d ON d.id = s.dispositivo_id AND d.activo AND d.token_push IS NOT NULL
                JOIN pisos p ON p.id = s.piso_id
                JOIN ciudades c ON c.id = p.ciudad_id
                LEFT JOIN barrios b ON b.id = p.barrio_id
                WHERE (p.activo AND p.precio_mes < s.precio_visto) OR (NOT p.activo AND NOT s.retirado_avisado)
                ORDER BY s.id
                """, rs -> {
            String barrio = rs.getString("barrio");
            String ciudad = rs.getString("ciudad");
            cambios.add(new Cambio(rs.getLong("id"), rs.getLong("dispositivo_id"), rs.getString("token_push"),
                    rs.getBoolean("retirado"), rs.getBigDecimal("precio_mes"), rs.getBigDecimal("precio_visto"),
                    barrio == null ? ciudad : barrio + ", " + ciudad, rs.getString("url")));
        });
        return cambios;
    }

    static Envio deSeguido(Cambio c) {
        String titulo = c.retirado()
                ? "Un piso que sigues ya no está disponible"
                : "Ha bajado un piso que sigues: " + euros(c.precio()) + "/mes";
        String texto = c.retirado()
                ? c.lugar() + " · " + euros(c.precio()) + "/mes (seguramente ya ha sido alquilado)"
                : c.lugar() + " · antes " + euros(c.antes());
        Map<String, String> datos = c.retirado() || c.url() == null
                ? Map.of("pantalla", "seguidos") : Map.of("url", c.url());
        return new Envio(mensaje(c.token(), titulo, texto, datos), c.dispositivoId(), List.of(), c);
    }

    private Map<Long, Integer> enviadosHoy() {
        Map<Long, Integer> enviados = new HashMap<>();
        jdbc.query("SELECT dispositivo_id, COUNT(*) AS total FROM push_tickets WHERE created_at >= "
                        + "date_trunc('day', now() AT TIME ZONE 'Europe/Madrid') AT TIME ZONE 'Europe/Madrid' "
                        + "GROUP BY dispositivo_id",
                rs -> {
                    enviados.put(rs.getLong("dispositivo_id"), rs.getInt("total"));
                });
        return enviados;
    }

    private List<Envio> hastaElMaximo(List<Envio> envios, Map<Long, Integer> enviados) {
        List<Envio> admitidos = new ArrayList<>();
        for (Envio envio : envios) {
            int llevados = enviados.getOrDefault(envio.dispositivoId(), 0);
            if (llevados < maximoDiario) {
                admitidos.add(envio);
                enviados.put(envio.dispositivoId(), llevados + 1);
            }
        }
        return admitidos;
    }

    /** Aviso sobre el propio sistema, a todos los móviles; no cuenta para el máximo diario. */
    boolean avisarATodos(String titulo, String texto) {
        Map<Long, String> moviles = new LinkedHashMap<>();
        jdbc.query("SELECT id, token_push FROM dispositivos WHERE activo AND token_push IS NOT NULL",
                rs -> {
                    moviles.put(rs.getLong("id"), rs.getString("token_push"));
                });
        if (moviles.isEmpty()) {
            return false;
        }
        http.post().uri("/send")
                .contentType(MediaType.APPLICATION_JSON)
                .body(moviles.values().stream()
                        .map(token -> mensaje(token, titulo, texto, Map.of("pantalla", "avisos")))
                        .toList())
                .retrieve().toBodilessEntity();
        return true;
    }

    private void anotar(Envio envio, JsonNode ticket) {
        if ("ok".equals(ticket.path("status").asText())) {
            envio.ids().forEach(id ->
                    jdbc.update("UPDATE notificaciones SET estado = 'ENVIADA' WHERE id = ?", id));
            Cambio c = envio.cambio();
            if (c != null) {
                if (c.retirado()) {
                    jdbc.update("UPDATE seguimientos SET retirado_avisado = true WHERE id = ?", c.seguimientoId());
                } else {
                    jdbc.update("UPDATE seguimientos SET precio_visto = ? WHERE id = ?", c.precio(), c.seguimientoId());
                }
            }
            jdbc.update("INSERT INTO push_tickets (id, dispositivo_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    ticket.path("id").asText(), envio.dispositivoId());
        } else {
            tratarError(ticket, envio.dispositivoId());
        }
    }

    // Expo tarda unos minutos en saber si Google entregó el aviso; se mira en la siguiente tanda
    private void revisarRecibos() {
        // Se guardan dos días porque también sirven para contar lo enviado hoy
        jdbc.update("DELETE FROM push_tickets WHERE created_at < now() - interval '48 hours'");
        Map<String, Long> tickets = new LinkedHashMap<>();
        jdbc.query("SELECT id, dispositivo_id FROM push_tickets "
                        + "WHERE NOT revisado AND created_at < now() - interval '15 minutes' LIMIT 1000",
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
            jdbc.update("UPDATE push_tickets SET revisado = true WHERE id = ?", recibo.getKey());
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
                    String etiqueta = DesviacionService.etiqueta(p.desviacion());
                    if (etiqueta != null) lugar += " · " + etiqueta;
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
