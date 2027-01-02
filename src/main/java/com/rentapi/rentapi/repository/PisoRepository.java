package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Piso;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PisoRepository extends JpaRepository<Piso, Long> {

    Optional<Piso> findByFuenteAndFuenteId(String fuente, String fuenteId);

    // Para las alertas: habitacionesMin y metrosMin a 0 significan "sin filtro"
    @Query("""
        SELECT p FROM Piso p
        WHERE p.ciudad.id = :ciudadId
          AND p.activo = true
          AND p.fechaScraping >= :vistoDesde
          AND (p.pendienteDesde IS NULL OR p.pendienteDesde > :pendienteLimite)
          AND p.precioMes >= 300
          AND p.precioMes <= :precioMax
          AND (:habitacionesMin = 0 OR p.habitaciones >= :habitacionesMin)
          AND (:metrosMin = 0 OR p.metrosCuadrados >= :metrosMin)
          AND (:todaLaCiudad = true OR p.barrio.id IN :barrioIds)
        ORDER BY p.createdAt DESC, p.id DESC
    """)
    List<Piso> findCoincidencias(@Param("ciudadId") Long ciudadId,
                                 @Param("precioMax") BigDecimal precioMax,
                                 @Param("habitacionesMin") short habitacionesMin,
                                 @Param("metrosMin") int metrosMin,
                                 @Param("todaLaCiudad") boolean todaLaCiudad,
                                 @Param("barrioIds") java.util.Collection<Long> barrioIds,
                                 @Param("vistoDesde") LocalDateTime vistoDesde,
                                 @Param("pendienteLimite") LocalDateTime pendienteLimite,
                                 Pageable pageable);

    // ─────────────────────────────────────────────────────────────
    // QUERIES EXISTENTES — estadísticas agregadas
    // ─────────────────────────────────────────────────────────────

    @Query(value = """
        SELECT AVG(p.precio_mes) FROM pisos p
        WHERE p.ciudad_id = :ciudadId
          AND p.activo = true
          AND (CAST(:habitaciones AS smallint) IS NULL OR p.habitaciones = CAST(:habitaciones AS smallint))
          AND (CAST(:desde AS timestamp) IS NULL OR p.fecha_scraping >= CAST(:desde AS timestamp))
          AND (CAST(:hasta AS timestamp) IS NULL OR p.fecha_scraping <= CAST(:hasta AS timestamp))
    """, nativeQuery = true)
    BigDecimal avgPrecioMesByCiudad(@Param("ciudadId") Long ciudadId,
                                    @Param("habitaciones") Short habitaciones,
                                    @Param("desde") LocalDateTime desde,
                                    @Param("hasta") LocalDateTime hasta);

    @Query(value = """
        SELECT COUNT(*) FROM pisos p
        WHERE p.ciudad_id = :ciudadId
          AND p.activo = true
          AND (CAST(:habitaciones AS smallint) IS NULL OR p.habitaciones = CAST(:habitaciones AS smallint))
          AND (CAST(:desde AS timestamp) IS NULL OR p.fecha_scraping >= CAST(:desde AS timestamp))
          AND (CAST(:hasta AS timestamp) IS NULL OR p.fecha_scraping <= CAST(:hasta AS timestamp))
    """, nativeQuery = true)
    Long countByCiudad(@Param("ciudadId") Long ciudadId,
                       @Param("habitaciones") Short habitaciones,
                       @Param("desde") LocalDateTime desde,
                       @Param("hasta") LocalDateTime hasta);

    @Query(value = """
        SELECT AVG(p.precio_mes / p.metros_cuadrados) FROM pisos p
        WHERE p.ciudad_id = :ciudadId
          AND p.activo = true
          AND p.metros_cuadrados IS NOT NULL
          AND p.metros_cuadrados BETWEEN 15 AND 600
          AND (CAST(:habitaciones AS smallint) IS NULL OR p.habitaciones = CAST(:habitaciones AS smallint))
          AND (CAST(:desde AS timestamp) IS NULL OR p.fecha_scraping >= CAST(:desde AS timestamp))
          AND (CAST(:hasta AS timestamp) IS NULL OR p.fecha_scraping <= CAST(:hasta AS timestamp))
    """, nativeQuery = true)
    BigDecimal avgPrecioM2ByCiudad(@Param("ciudadId") Long ciudadId,
                                   @Param("habitaciones") Short habitaciones,
                                   @Param("desde") LocalDateTime desde,
                                   @Param("hasta") LocalDateTime hasta);

    @Query(value = """
        SELECT p.precio_mes FROM pisos p
        WHERE p.ciudad_id = :ciudadId
          AND p.activo = true
          AND (CAST(:habitaciones AS smallint) IS NULL OR p.habitaciones = CAST(:habitaciones AS smallint))
          AND (CAST(:desde AS timestamp) IS NULL OR p.fecha_scraping >= CAST(:desde AS timestamp))
          AND (CAST(:hasta AS timestamp) IS NULL OR p.fecha_scraping <= CAST(:hasta AS timestamp))
        ORDER BY p.precio_mes ASC
    """, nativeQuery = true)
    List<BigDecimal> findPreciosMesByCiudadOrdered(@Param("ciudadId") Long ciudadId,
                                                   @Param("habitaciones") Short habitaciones,
                                                   @Param("desde") LocalDateTime desde,
                                                   @Param("hasta") LocalDateTime hasta);

    @Query(value = """
        SELECT AVG(p.precio_mes) FROM pisos p
        WHERE p.barrio_id = :barrioId
          AND p.activo = true
          AND (CAST(:habitaciones AS smallint) IS NULL OR p.habitaciones = CAST(:habitaciones AS smallint))
          AND (CAST(:desde AS timestamp) IS NULL OR p.fecha_scraping >= CAST(:desde AS timestamp))
          AND (CAST(:hasta AS timestamp) IS NULL OR p.fecha_scraping <= CAST(:hasta AS timestamp))
    """, nativeQuery = true)
    BigDecimal avgPrecioMesByBarrio(@Param("barrioId") Long barrioId,
                                    @Param("habitaciones") Short habitaciones,
                                    @Param("desde") LocalDateTime desde,
                                    @Param("hasta") LocalDateTime hasta);

    @Query(value = """
        SELECT AVG(p.precio_mes / p.metros_cuadrados) FROM pisos p
        WHERE p.barrio_id = :barrioId
          AND p.activo = true
          AND p.metros_cuadrados IS NOT NULL
          AND p.metros_cuadrados BETWEEN 15 AND 600
          AND (CAST(:habitaciones AS smallint) IS NULL OR p.habitaciones = CAST(:habitaciones AS smallint))
          AND (CAST(:desde AS timestamp) IS NULL OR p.fecha_scraping >= CAST(:desde AS timestamp))
          AND (CAST(:hasta AS timestamp) IS NULL OR p.fecha_scraping <= CAST(:hasta AS timestamp))
    """, nativeQuery = true)
    BigDecimal avgPrecioM2ByBarrio(@Param("barrioId") Long barrioId,
                                   @Param("habitaciones") Short habitaciones,
                                   @Param("desde") LocalDateTime desde,
                                   @Param("hasta") LocalDateTime hasta);

    @Query(value = """
        SELECT p.precio_mes FROM pisos p
        WHERE p.barrio_id = :barrioId
          AND p.activo = true
          AND (CAST(:habitaciones AS smallint) IS NULL OR p.habitaciones = CAST(:habitaciones AS smallint))
          AND (CAST(:desde AS timestamp) IS NULL OR p.fecha_scraping >= CAST(:desde AS timestamp))
          AND (CAST(:hasta AS timestamp) IS NULL OR p.fecha_scraping <= CAST(:hasta AS timestamp))
        ORDER BY p.precio_mes ASC
    """, nativeQuery = true)
    List<BigDecimal> findPreciosMesByBarrioOrdered(@Param("barrioId") Long barrioId,
                                                   @Param("habitaciones") Short habitaciones,
                                                   @Param("desde") LocalDateTime desde,
                                                   @Param("hasta") LocalDateTime hasta);

    @Query("SELECT COUNT(p) FROM Piso p WHERE p.barrio.id = :barrioId AND p.activo = true")
    Long countActivosByBarrio(@Param("barrioId") Long barrioId);

    // ─────────────────────────────────────────────────────────────
    // NUEVAS QUERIES — listado de pisos individuales
    // ─────────────────────────────────────────────────────────────

    /*
     * Los listados solo devuelven anuncios vistos desde :vistoDesde; los demás
     * probablemente ya están retirados aunque sigan marcados como activos.
     * Tampoco los que llevan desde antes de :pendienteLimite sin poder comprobarse.
     */

    /**
     * Todos los pisos activos de una ciudad, ordenados por precio ASC.
     */
    @Query("SELECT p FROM Piso p WHERE p.ciudad.slug = :ciudadSlug AND p.activo = true AND p.fechaScraping >= :vistoDesde AND (p.pendienteDesde IS NULL OR p.pendienteDesde > :pendienteLimite) ORDER BY p.precioMes ASC")
    List<Piso> findActivosByCiudadSlug(@Param("ciudadSlug") String ciudadSlug, @Param("vistoDesde") LocalDateTime vistoDesde,
            @Param("pendienteLimite") LocalDateTime pendienteLimite);

    /**
     * Todos los pisos activos de un barrio concreto dentro de una ciudad, ordenados por precio ASC.
     */
    @Query("""
        SELECT p FROM Piso p
        WHERE p.ciudad.slug = :ciudadSlug
          AND p.barrio.slug = :barrioSlug
          AND p.activo = true AND p.fechaScraping >= :vistoDesde AND (p.pendienteDesde IS NULL OR p.pendienteDesde > :pendienteLimite)
        ORDER BY p.precioMes ASC
    """)
    List<Piso> findActivosByCiudadSlugAndBarrioSlug(@Param("ciudadSlug") String ciudadSlug,
                                                    @Param("barrioSlug") String barrioSlug, @Param("vistoDesde") LocalDateTime vistoDesde,
            @Param("pendienteLimite") LocalDateTime pendienteLimite);

    /**
     * Pisos activos con precio mensual menor o igual a precioMax, ordenados por precio ASC.
     * Ciudad obligatoria; barrio opcional (null = toda la ciudad).
     */
    @Query("""
        SELECT p FROM Piso p
        WHERE p.ciudad.slug = :ciudadSlug
          AND (:barrioSlug IS NULL OR p.barrio.slug = :barrioSlug)
          AND p.precioMes <= :precioMax
          AND p.activo = true AND p.fechaScraping >= :vistoDesde AND (p.pendienteDesde IS NULL OR p.pendienteDesde > :pendienteLimite)
        ORDER BY p.precioMes ASC
    """)
    List<Piso> findActivosByPrecioMaximo(@Param("ciudadSlug") String ciudadSlug,
                                         @Param("barrioSlug") String barrioSlug,
                                         @Param("precioMax") BigDecimal precioMax, @Param("vistoDesde") LocalDateTime vistoDesde,
            @Param("pendienteLimite") LocalDateTime pendienteLimite);

    /**
     * Pisos activos con precio mensual mayor o igual a precioMin, ordenados por precio ASC.
     * Ciudad obligatoria; barrio opcional (null = toda la ciudad).
     */
    @Query("""
        SELECT p FROM Piso p
        WHERE p.ciudad.slug = :ciudadSlug
          AND (:barrioSlug IS NULL OR p.barrio.slug = :barrioSlug)
          AND p.precioMes >= :precioMin
          AND p.activo = true AND p.fechaScraping >= :vistoDesde AND (p.pendienteDesde IS NULL OR p.pendienteDesde > :pendienteLimite)
        ORDER BY p.precioMes ASC
    """)
    List<Piso> findActivosByPrecioMinimo(@Param("ciudadSlug") String ciudadSlug,
                                         @Param("barrioSlug") String barrioSlug,
                                         @Param("precioMin") BigDecimal precioMin, @Param("vistoDesde") LocalDateTime vistoDesde,
            @Param("pendienteLimite") LocalDateTime pendienteLimite);

    /**
     * Pisos activos dentro de un rango de precio [precioMin, precioMax], ordenados por precio ASC.
     * Ciudad obligatoria; barrio opcional (null = toda la ciudad).
     */
    @Query("""
        SELECT p FROM Piso p
        WHERE p.ciudad.slug = :ciudadSlug
          AND (:barrioSlug IS NULL OR p.barrio.slug = :barrioSlug)
          AND p.precioMes >= :precioMin
          AND p.precioMes <= :precioMax
          AND p.activo = true AND p.fechaScraping >= :vistoDesde AND (p.pendienteDesde IS NULL OR p.pendienteDesde > :pendienteLimite)
        ORDER BY p.precioMes ASC
    """)
    List<Piso> findActivosByRangoPrecio(@Param("ciudadSlug") String ciudadSlug,
                                        @Param("barrioSlug") String barrioSlug,
                                        @Param("precioMin") BigDecimal precioMin,
                                        @Param("precioMax") BigDecimal precioMax, @Param("vistoDesde") LocalDateTime vistoDesde,
            @Param("pendienteLimite") LocalDateTime pendienteLimite);
}