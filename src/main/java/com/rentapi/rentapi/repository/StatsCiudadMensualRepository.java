package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.StatsCiudadMensual;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface StatsCiudadMensualRepository extends JpaRepository<StatsCiudadMensual, Long> {

    Optional<StatsCiudadMensual> findByCiudad_IdAndMesAndHabitaciones(
            Long ciudadId, LocalDate mes, Short habitaciones);

    // Último mes disponible (habitaciones null = todas las tipologías)
    Optional<StatsCiudadMensual> findFirstByCiudad_IdAndHabitacionesOrderByMesDescIdDesc(
            Long ciudadId, Short habitaciones);

    List<StatsCiudadMensual> findByCiudad_SlugAndHabitacionesOrderByMesAsc(
            String slug, Short habitaciones);

    List<StatsCiudadMensual> findByCiudad_SlugAndMesAndHabitaciones(
            String slug, LocalDate mes, Short habitaciones);

    // ── Mes más reciente disponible (una sola fila, sin cargar toda la tabla) ──
    @Query(value = """
            SELECT DISTINCT mes FROM stats_ciudad_mensual
            WHERE mes <= CURRENT_DATE
            ORDER BY mes DESC
            LIMIT 1
            """, nativeQuery = true)
    Optional<LocalDate> findMesMasReciente();

    // ── Ranking de ciudades: una query que hace todo en la BD ──────────────────
    // Deduplica por ciudad_id (MAX id = fila más reciente si hay duplicados),
    // filtra precios absurdos (> 100 €/m²) y ordena en BD.
    @Query(value = """
            SELECT s.*
            FROM stats_ciudad_mensual s
            INNER JOIN (
                SELECT ciudad_id, MAX(id) AS max_id
                FROM stats_ciudad_mensual
                WHERE EXTRACT(YEAR FROM mes)  = EXTRACT(YEAR FROM CAST(:mes AS date))
                  AND EXTRACT(MONTH FROM mes) = EXTRACT(MONTH FROM CAST(:mes AS date))
                  AND habitaciones IS NULL
                  AND precio_medio_m2 IS NOT NULL
                  AND precio_medio_m2 > 0
                  AND precio_medio_m2 <= 100
                GROUP BY ciudad_id
            ) dedup ON s.id = dedup.max_id
            ORDER BY s.precio_medio_m2 DESC
            LIMIT :limite
            """, nativeQuery = true)
    List<StatsCiudadMensual> findRankingDesc(@Param("mes") LocalDate mes,
                                             @Param("limite") int limite);

    @Query(value = """
            SELECT s.*
            FROM stats_ciudad_mensual s
            INNER JOIN (
                SELECT ciudad_id, MAX(id) AS max_id
                FROM stats_ciudad_mensual
                WHERE EXTRACT(YEAR FROM mes)  = EXTRACT(YEAR FROM CAST(:mes AS date))
                  AND EXTRACT(MONTH FROM mes) = EXTRACT(MONTH FROM CAST(:mes AS date))
                  AND habitaciones IS NULL
                  AND precio_medio_m2 IS NOT NULL
                  AND precio_medio_m2 > 0
                  AND precio_medio_m2 <= 100
                GROUP BY ciudad_id
            ) dedup ON s.id = dedup.max_id
            ORDER BY s.precio_medio_m2 ASC
            LIMIT :limite
            """, nativeQuery = true)
    List<StatsCiudadMensual> findRankingAsc(@Param("mes") LocalDate mes,
                                            @Param("limite") int limite);

    // ── Ranking filtrado por provincia ─────────────────────────────────────────
    @Query(value = """
            SELECT s.*
            FROM stats_ciudad_mensual s
            INNER JOIN (
                SELECT scm.ciudad_id, MAX(scm.id) AS max_id
                FROM stats_ciudad_mensual scm
                JOIN ciudades c ON c.id = scm.ciudad_id
                JOIN provincias p ON p.id = c.provincia_id
                WHERE EXTRACT(YEAR FROM scm.mes)  = EXTRACT(YEAR FROM CAST(:mes AS date))
                  AND EXTRACT(MONTH FROM scm.mes) = EXTRACT(MONTH FROM CAST(:mes AS date))
                  AND scm.habitaciones IS NULL
                  AND scm.precio_medio_m2 IS NOT NULL
                  AND scm.precio_medio_m2 > 0
                  AND scm.precio_medio_m2 <= 100
                  AND p.slug = :provinciaSlug
                GROUP BY scm.ciudad_id
            ) dedup ON s.id = dedup.max_id
            ORDER BY s.precio_medio_m2 DESC
            LIMIT :limite
            """, nativeQuery = true)
    List<StatsCiudadMensual> findRankingByProvinciaDesc(@Param("mes") LocalDate mes,
                                                        @Param("provinciaSlug") String provinciaSlug,
                                                        @Param("limite") int limite);

    @Query(value = """
            SELECT s.*
            FROM stats_ciudad_mensual s
            INNER JOIN (
                SELECT scm.ciudad_id, MAX(scm.id) AS max_id
                FROM stats_ciudad_mensual scm
                JOIN ciudades c ON c.id = scm.ciudad_id
                JOIN provincias p ON p.id = c.provincia_id
                WHERE EXTRACT(YEAR FROM scm.mes)  = EXTRACT(YEAR FROM CAST(:mes AS date))
                  AND EXTRACT(MONTH FROM scm.mes) = EXTRACT(MONTH FROM CAST(:mes AS date))
                  AND scm.habitaciones IS NULL
                  AND scm.precio_medio_m2 IS NOT NULL
                  AND scm.precio_medio_m2 > 0
                  AND scm.precio_medio_m2 <= 100
                  AND p.slug = :provinciaSlug
                GROUP BY scm.ciudad_id
            ) dedup ON s.id = dedup.max_id
            ORDER BY s.precio_medio_m2 ASC
            LIMIT :limite
            """, nativeQuery = true)
    List<StatsCiudadMensual> findRankingByProvinciaAsc(@Param("mes") LocalDate mes,
                                                       @Param("provinciaSlug") String provinciaSlug,
                                                       @Param("limite") int limite);

    // ── Resumen para la web: último mes disponible de cada ciudad ──────────────
    @Query(value = """
            SELECT DISTINCT ON (s.ciudad_id)
                   c.slug            AS "slug",
                   c.nombre          AS "nombre",
                   s.mes             AS "mes",
                   s.precio_medio    AS "precioMedio",
                   s.precio_medio_m2 AS "precioMedioM2",
                   s.total_muestras  AS "totalMuestras"
            FROM stats_ciudad_mensual s
            JOIN ciudades c ON c.id = s.ciudad_id
            WHERE s.habitaciones IS NULL
              AND s.precio_medio IS NOT NULL
              AND (s.precio_medio_m2 IS NULL OR s.precio_medio_m2 <= 100)
            ORDER BY s.ciudad_id, s.mes DESC, s.id DESC
            """, nativeQuery = true)
    List<CiudadResumen> findResumenCiudades();
}
