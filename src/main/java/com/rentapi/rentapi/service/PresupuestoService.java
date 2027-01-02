package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.dto.PresupuestoDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Barrios de una ciudad con anuncios que caben en un presupuesto. */
@Service
@RequiredArgsConstructor
public class PresupuestoService {

    static final int MAX_ANUNCIOS = 100;

    // El mismo piso suele estar en dos portales: por cada barrio, precio, metros y habitaciones
    // cuentan tantos como tenga el portal que más tenga. Sin metros o habitaciones no se unen.
    static final String UNICOS = """
        WITH f AS (
            SELECT p.id, p.fuente, p.precio_mes, p.metros_cuadrados, p.habitaciones, p.url,
                   b.slug, b.nombre AS barrio, c.nombre AS ciudad,
                   CASE WHEN p.metros_cuadrados IS NULL OR p.habitaciones IS NULL THEN p.id ELSE 0 END AS solo,
                   row_number() OVER (PARTITION BY p.barrio_id, p.precio_mes, p.metros_cuadrados,
                                      p.habitaciones, p.fuente ORDER BY p.url IS NULL, p.id) AS copia
            FROM pisos_validos p
            JOIN ciudades c ON c.id = p.ciudad_id
            JOIN barrios b ON b.id = p.barrio_id
            WHERE c.slug = ?
              AND b.slug !~ '^[0-9-]+$' AND b.slug <> 's-n'
              AND NOT EXISTS (SELECT 1 FROM pisos x WHERE x.id = p.id
                              AND x.pendiente_desde <= (now() AT TIME ZONE 'Europe/Madrid') - INTERVAL '24 hours')
              AND p.precio_mes <= ?
              AND (? = 0 OR p.metros_cuadrados >= ?)
              AND (? = 0 OR p.habitaciones >= ?)
        ), unicos AS (
            SELECT DISTINCT ON (slug, precio_mes, metros_cuadrados, habitaciones, solo, copia) *
            FROM f
            ORDER BY slug, precio_mes, metros_cuadrados, habitaciones, solo, copia, url IS NULL, id
        )
        """;

    private final JdbcTemplate jdbc;
    private final DesviacionService desviaciones;

    public PresupuestoDTO.Respuesta barrios(String ciudad, BigDecimal precioMax,
                                            Integer metrosMin, Integer habitacionesMin) {
        Object[] filtros = filtros(ciudad, precioMax, metrosMin, habitacionesMin);
        List<PresupuestoDTO.Barrio> barrios = jdbc.query(UNICOS + """
                SELECT slug, barrio, COUNT(*) AS anuncios,
                       ROUND(percentile_cont(0.5) WITHIN GROUP (ORDER BY precio_mes)::numeric, 0) AS mediana
                FROM unicos
                GROUP BY slug, barrio
                ORDER BY anuncios DESC, mediana, barrio
                """, (rs, i) -> new PresupuestoDTO.Barrio(rs.getString("slug"), rs.getString("barrio"),
                rs.getInt("anuncios"), rs.getBigDecimal("mediana")), filtros);
        int total = barrios.stream().mapToInt(PresupuestoDTO.Barrio::anuncios).sum();
        return new PresupuestoDTO.Respuesta(ciudad, total, barrios);
    }

    public List<AppDTO.AnuncioResponse> anuncios(String ciudad, String barrio, BigDecimal precioMax,
                                                 Integer metrosMin, Integer habitacionesMin) {
        Object[] base = filtros(ciudad, precioMax, metrosMin, habitacionesMin);
        Object[] parametros = java.util.Arrays.copyOf(base, base.length + 1);
        parametros[base.length] = barrio;
        List<AppDTO.AnuncioResponse> lista = jdbc.query(UNICOS + """
                SELECT * FROM unicos WHERE slug = ?
                ORDER BY precio_mes, id
                LIMIT %d
                """.formatted(MAX_ANUNCIOS), (rs, i) -> new AppDTO.AnuncioResponse(rs.getLong("id"),
                rs.getString("fuente"), rs.getString("ciudad"), rs.getString("barrio"),
                rs.getBigDecimal("precio_mes"), rs.getObject("metros_cuadrados", Integer.class),
                rs.getObject("habitaciones", Short.class), rs.getString("url"), null), parametros);

        Map<Long, Integer> d = desviaciones.de(lista.stream().map(AppDTO.AnuncioResponse::pisoId).toList());
        return lista.stream().map(a -> new AppDTO.AnuncioResponse(a.pisoId(), a.fuente(), a.ciudad(),
                a.barrio(), a.precioMes(), a.metrosCuadrados(), a.habitaciones(), a.url(),
                d.get(a.pisoId()))).toList();
    }

    private static Object[] filtros(String ciudad, BigDecimal precioMax, Integer metrosMin, Integer habitacionesMin) {
        if (ciudad == null || ciudad.isBlank()) {
            throw new IllegalArgumentException("La ciudad es obligatoria");
        }
        if (precioMax == null || precioMax.signum() <= 0) {
            throw new IllegalArgumentException("precioMax debe ser un valor positivo");
        }
        // 0 significa "sin filtro"
        int metros = metrosMin == null ? 0 : metrosMin;
        int habitaciones = habitacionesMin == null ? 0 : habitacionesMin;
        return new Object[]{ciudad, precioMax, metros, metros, habitaciones, habitaciones};
    }
}
