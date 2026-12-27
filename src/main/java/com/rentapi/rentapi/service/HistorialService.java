package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/** Desde cuándo se ve un anuncio y cómo ha cambiado su precio. */
@Service
@RequiredArgsConstructor
public class HistorialService {

    private final JdbcTemplate jdbc;

    public AppDTO.HistorialResponse de(Long pisoId) {
        List<LocalDate> alta = jdbc.query("SELECT created_at::date AS dia FROM pisos WHERE id = ?",
                (rs, i) -> rs.getObject("dia", LocalDate.class), pisoId);
        if (alta.isEmpty()) {
            throw new ResourceNotFoundException("Anuncio no encontrado: " + pisoId);
        }
        List<AppDTO.CambioPrecio> cambios = jdbc.query("""
                SELECT (fecha AT TIME ZONE 'Europe/Madrid')::date AS dia, precio, precio_anterior
                FROM pisos_eventos
                WHERE piso_id = ? AND tipo IN ('BAJADA', 'SUBIDA')
                ORDER BY fecha DESC, id DESC
                LIMIT 20
                """, (rs, i) -> new AppDTO.CambioPrecio(rs.getObject("dia", LocalDate.class),
                rs.getBigDecimal("precio"), rs.getBigDecimal("precio_anterior")), pisoId);
        int dias = (int) java.time.temporal.ChronoUnit.DAYS.between(alta.get(0),
                LocalDate.now(java.time.ZoneId.of("Europe/Madrid")));
        return new AppDTO.HistorialResponse(alta.get(0), Math.max(0, dias), cambios);
    }
}
