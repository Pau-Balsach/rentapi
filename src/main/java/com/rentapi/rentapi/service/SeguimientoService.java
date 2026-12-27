package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** Pisos que un móvil sigue para saber si bajan de precio o se retiran. */
@Service
@RequiredArgsConstructor
public class SeguimientoService {

    static final int MAXIMO = 50;

    private final JdbcTemplate jdbc;
    private final DesviacionService desviaciones;

    public List<AppDTO.SeguidoResponse> listar(Long dispositivoId) {
        List<AppDTO.SeguidoResponse> lista = jdbc.query("""
                SELECT s.precio_inicial, p.activo,
                       GREATEST(0, (now() AT TIME ZONE 'Europe/Madrid')::date - p.fecha_scraping::date) AS dias,
                       p.id, p.fuente, c.nombre AS ciudad, b.nombre AS barrio, p.precio_mes,
                       p.metros_cuadrados, p.habitaciones, p.url
                FROM seguimientos s
                JOIN pisos p ON p.id = s.piso_id
                JOIN ciudades c ON c.id = p.ciudad_id
                LEFT JOIN barrios b ON b.id = p.barrio_id
                WHERE s.dispositivo_id = ?
                ORDER BY s.id DESC
                """, (rs, i) -> new AppDTO.SeguidoResponse(rs.getBigDecimal("precio_inicial"),
                rs.getBoolean("activo"), rs.getInt("dias"),
                new AppDTO.AnuncioResponse(rs.getLong("id"), rs.getString("fuente"), rs.getString("ciudad"),
                        rs.getString("barrio"), rs.getBigDecimal("precio_mes"),
                        rs.getObject("metros_cuadrados", Integer.class), rs.getObject("habitaciones", Short.class),
                        rs.getString("url"), null)), dispositivoId);

        Map<Long, Integer> d = desviaciones.de(lista.stream().map(s -> s.anuncio().pisoId()).toList());
        return lista.stream().map(s -> conDesviacion(s, d.get(s.anuncio().pisoId()))).toList();
    }

    /** Seguir dos veces el mismo piso no hace nada. */
    @Transactional
    public void seguir(Long dispositivoId, Long pisoId) {
        if (contar("SELECT COUNT(*) FROM seguimientos WHERE dispositivo_id = ? AND piso_id = ?",
                dispositivoId, pisoId) > 0) {
            return;
        }
        if (contar("SELECT COUNT(*) FROM seguimientos WHERE dispositivo_id = ?", dispositivoId) >= MAXIMO) {
            throw new IllegalArgumentException("Máximo " + MAXIMO + " pisos seguidos");
        }
        int nuevos = jdbc.update("""
                INSERT INTO seguimientos (dispositivo_id, piso_id, precio_inicial, precio_visto)
                SELECT ?, id, precio_mes, precio_mes FROM pisos WHERE id = ? AND activo
                ON CONFLICT (dispositivo_id, piso_id) DO NOTHING
                """, dispositivoId, pisoId);
        if (nuevos == 0) {
            throw new ResourceNotFoundException("El anuncio ya no está disponible");
        }
    }

    public void dejar(Long dispositivoId, Long pisoId) {
        jdbc.update("DELETE FROM seguimientos WHERE dispositivo_id = ? AND piso_id = ?", dispositivoId, pisoId);
    }

    private int contar(String sql, Object... parametros) {
        Integer total = jdbc.queryForObject(sql, Integer.class, parametros);
        return total == null ? 0 : total;
    }

    private static AppDTO.SeguidoResponse conDesviacion(AppDTO.SeguidoResponse s, Integer desviacion) {
        AppDTO.AnuncioResponse a = s.anuncio();
        return new AppDTO.SeguidoResponse(s.precioAlSeguir(), s.publicado(), s.diasSinVer(),
                new AppDTO.AnuncioResponse(a.pisoId(), a.fuente(), a.ciudad(), a.barrio(), a.precioMes(),
                        a.metrosCuadrados(), a.habitaciones(), a.url(), desviacion));
    }
}
