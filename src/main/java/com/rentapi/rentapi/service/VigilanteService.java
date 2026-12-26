package com.rentapi.rentapi.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/** Avisa cuando un portal lleva demasiado tiempo sin traer anuncios. */
@Slf4j
@Service
public class VigilanteService {

    private final JdbcTemplate jdbc;
    private final EnvioPushService envio;
    private final int horasMaximas;

    public VigilanteService(JdbcTemplate jdbc, EnvioPushService envio,
                            @Value("${APP_HORAS_SIN_DATOS:12}") int horasMaximas) {
        this.jdbc = jdbc;
        this.envio = envio;
        this.horasMaximas = horasMaximas;
    }

    public void revisar() {
        try {
            // fecha_scraping se guarda en la hora local del PC que ejecuta el scraper
            Map<String, Integer> horas = new LinkedHashMap<>();
            jdbc.query("SELECT fuente, FLOOR(EXTRACT(EPOCH FROM (now() AT TIME ZONE 'Europe/Madrid') "
                            + "- MAX(fecha_scraping)) / 3600) AS horas FROM pisos "
                            + "WHERE fuente IN ('idealista', 'habitaclia') GROUP BY fuente",
                    rs -> {
                        horas.put(rs.getString("fuente"), rs.getInt("horas"));
                    });
            horas.forEach(this::revisarPortal);
        } catch (RuntimeException e) {
            log.warn("No se ha podido revisar los portales: {}", e.getMessage());
        }
    }

    void revisarPortal(String fuente, int horas) {
        if (horas < horasMaximas) {
            jdbc.update("DELETE FROM avisos_portal WHERE fuente = ?", fuente);
            return;
        }
        if (envio.enSilencio()) {
            return;
        }
        // Como mucho un aviso al día por portal
        Integer recientes = jdbc.queryForObject("SELECT COUNT(*) FROM avisos_portal "
                + "WHERE fuente = ? AND avisado_at > now() - interval '24 hours'", Integer.class, fuente);
        if (recientes != null && recientes > 0) {
            return;
        }
        String nombre = Character.toUpperCase(fuente.charAt(0)) + fuente.substring(1);
        if (envio.avisarATodos(nombre + " sin datos",
                "Hace " + horas + " horas que no entran anuncios. Revisa el PC del scraper.")) {
            jdbc.update("INSERT INTO avisos_portal (fuente) VALUES (?) "
                    + "ON CONFLICT (fuente) DO UPDATE SET avisado_at = now()", fuente);
        }
    }
}
