package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.AppDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ProcesadorAlertasService {

    // Una sola sentencia: marca los eventos y crea las notificaciones, o ninguna de las dos cosas.
    // Solo cuentan los eventos posteriores a la creación de la alerta.
    static final String SQL = """
        WITH ev AS (
            UPDATE pisos_eventos SET procesado = true WHERE NOT procesado
            RETURNING piso_id, tipo, precio, fecha
        ), avisables AS (
            -- Las subidas solo son para el historial
            SELECT * FROM ev WHERE tipo IN ('NUEVO', 'BAJADA')
        ), baratos AS (
            SELECT piso_id FROM pisos_desviacion WHERE desviacion < -5
        ), nuevas AS (
            INSERT INTO notificaciones (alerta_id, piso_id, tipo, precio)
            SELECT a.id, p.id, ev.tipo, ev.precio
            FROM avisables ev
            JOIN pisos p ON p.id = ev.piso_id AND p.activo
            JOIN alertas a ON a.ciudad_id = p.ciudad_id AND a.activa
            WHERE ev.precio <= a.precio_max
              AND ev.fecha >= a.created_at
              AND (a.habitaciones_min IS NULL OR p.habitaciones >= a.habitaciones_min)
              AND (a.metros_min IS NULL OR p.metros_cuadrados >= a.metros_min)
              AND (NOT a.solo_bajo_mediana OR p.id IN (SELECT piso_id FROM baratos))
              AND (NOT EXISTS (SELECT 1 FROM alerta_barrios b WHERE b.alerta_id = a.id)
                   OR EXISTS (SELECT 1 FROM alerta_barrios b
                              WHERE b.alerta_id = a.id AND b.barrio_id = p.barrio_id))
              -- El mismo piso en dos portales: misma zona, precio, metros y habitaciones.
              -- Si entran a la vez se queda Idealista; si falta algún dato no se unen.
              AND NOT EXISTS (SELECT 1 FROM avisables e2
                              JOIN pisos g ON g.id = e2.piso_id AND g.activo
                              WHERE g.fuente > p.fuente AND e2.precio = ev.precio
                                AND g.ciudad_id = p.ciudad_id AND g.barrio_id = p.barrio_id
                                AND g.metros_cuadrados = p.metros_cuadrados
                                AND g.habitaciones = p.habitaciones)
              AND NOT EXISTS (SELECT 1 FROM notificaciones n
                              JOIN pisos g ON g.id = n.piso_id
                              WHERE n.alerta_id = a.id AND n.precio = ev.precio
                                AND n.created_at > now() - interval '30 days'
                                AND g.fuente <> p.fuente
                                AND g.ciudad_id = p.ciudad_id AND g.barrio_id = p.barrio_id
                                AND g.metros_cuadrados = p.metros_cuadrados
                                AND g.habitaciones = p.habitaciones)
            ON CONFLICT (alerta_id, piso_id, precio) DO NOTHING
            RETURNING id
        )
        SELECT (SELECT COUNT(*) FROM ev) AS eventos, (SELECT COUNT(*) FROM nuevas) AS notificaciones
        """;

    private final JdbcTemplate jdbc;
    private final String secreto;

    public ProcesadorAlertasService(JdbcTemplate jdbc, @Value("${APP_INTERNAL_SECRET:}") String secreto) {
        this.jdbc = jdbc;
        this.secreto = secreto;
    }

    public AppDTO.ProcesadoResponse procesar(String secretoRecibido) {
        Secretos.exigir(secreto, secretoRecibido);
        return jdbc.queryForObject(SQL, (rs, i) ->
                new AppDTO.ProcesadoResponse(rs.getLong("eventos"), rs.getLong("notificaciones")));
    }
}
