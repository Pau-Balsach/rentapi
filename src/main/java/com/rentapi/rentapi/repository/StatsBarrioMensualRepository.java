package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.StatsBarrioMensual;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface StatsBarrioMensualRepository extends JpaRepository<StatsBarrioMensual, Long> {

    Optional<StatsBarrioMensual> findByBarrio_IdAndMesAndHabitaciones(
            Long barrioId, LocalDate mes, Short habitaciones);

    List<StatsBarrioMensual> findByBarrio_SlugAndHabitacionesOrderByMesAsc(
            String barrioSlug, Short habitaciones);

    List<StatsBarrioMensual> findByBarrio_Ciudad_SlugAndMesAndHabitaciones(
            String ciudadSlug, LocalDate mes, Short habitaciones);

    List<StatsBarrioMensual> findByBarrio_Ciudad_SlugAndMesAndHabitacionesOrderByPrecioMedioM2Desc(
            String ciudadSlug, LocalDate mes, Short habitaciones);

    // ── Ranking de barrios: una query que hace todo en la BD ───────────────────
    @Query(value = """
            SELECT s.*
            FROM stats_barrio_mensual s
            INNER JOIN (
                SELECT barrio_id, MAX(id) AS max_id
                FROM stats_barrio_mensual
                WHERE EXTRACT(YEAR FROM mes)  = EXTRACT(YEAR FROM CAST(:mes AS date))
                  AND EXTRACT(MONTH FROM mes) = EXTRACT(MONTH FROM CAST(:mes AS date))
                  AND habitaciones IS NULL
                  AND precio_medio_m2 IS NOT NULL
                  AND precio_medio_m2 > 0
                  AND precio_medio_m2 <= 100
                GROUP BY barrio_id
            ) dedup ON s.id = dedup.max_id
            ORDER BY s.precio_medio_m2 DESC
            LIMIT :limite
            """, nativeQuery = true)
    List<StatsBarrioMensual> findRankingDesc(@Param("mes") LocalDate mes,
                                             @Param("limite") int limite);

    @Query(value = """
            SELECT s.*
            FROM stats_barrio_mensual s
            INNER JOIN (
                SELECT barrio_id, MAX(id) AS max_id
                FROM stats_barrio_mensual
                WHERE EXTRACT(YEAR FROM mes)  = EXTRACT(YEAR FROM CAST(:mes AS date))
                  AND EXTRACT(MONTH FROM mes) = EXTRACT(MONTH FROM CAST(:mes AS date))
                  AND habitaciones IS NULL
                  AND precio_medio_m2 IS NOT NULL
                  AND precio_medio_m2 > 0
                  AND precio_medio_m2 <= 100
                GROUP BY barrio_id
            ) dedup ON s.id = dedup.max_id
            ORDER BY s.precio_medio_m2 ASC
            LIMIT :limite
            """, nativeQuery = true)
    List<StatsBarrioMensual> findRankingAsc(@Param("mes") LocalDate mes,
                                            @Param("limite") int limite);
}