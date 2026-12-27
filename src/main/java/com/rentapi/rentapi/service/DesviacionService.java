package com.rentapi.rentapi.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** % de diferencia del precio por m² respecto a la mediana del barrio (vista pisos_desviacion). */
@Service
@RequiredArgsConstructor
public class DesviacionService {

    // Hasta este margen se considera "en la media"
    static final int MARGEN = 5;

    private final JdbcTemplate jdbc;

    /** Los pisos sin datos suficientes no aparecen en el mapa. */
    public Map<Long, Integer> de(Collection<Long> pisoIds) {
        Map<Long, Integer> resultado = new HashMap<>();
        if (pisoIds.isEmpty()) return resultado;
        String huecos = String.join(",", Collections.nCopies(pisoIds.size(), "?"));
        jdbc.query("SELECT piso_id, desviacion FROM pisos_desviacion WHERE piso_id IN (" + huecos + ")",
                rs -> {
                    resultado.put(rs.getLong("piso_id"), rs.getInt("desviacion"));
                }, pisoIds.toArray());
        return resultado;
    }

    static boolean porDebajo(Integer desviacion) {
        return desviacion != null && desviacion < -MARGEN;
    }

    static String etiqueta(Integer desviacion) {
        if (desviacion == null) return null;
        if (Math.abs(desviacion) <= MARGEN) return "en la media del barrio";
        return Math.abs(desviacion) + " % por " + (desviacion < 0 ? "debajo" : "encima") + " del barrio";
    }
}
