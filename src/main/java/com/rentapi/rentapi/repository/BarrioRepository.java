package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Barrio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BarrioRepository extends JpaRepository<Barrio, Long> {

    // Usado en GeoService — listar barrios de una ciudad
    List<Barrio> findByCiudad_Slug(String ciudadSlug);

    // Usado en StatsCalculator — listar barrios de una ciudad por id
    List<Barrio> findByCiudad_Id(Long ciudadId);

    // Usado en StatsService.getStatsBarrio() y evaluar()
    Optional<Barrio> findBySlugAndCiudad_Slug(String slug, String ciudadSlug);

    // Pisos activos de todos los barrios de una ciudad en una sola consulta: [barrioId, total]
    @Query("SELECT p.barrio.id, COUNT(p) FROM Piso p "
            + "WHERE p.barrio.ciudad.slug = :ciudadSlug AND p.activo = true GROUP BY p.barrio.id")
    List<Object[]> contarPisosActivosPorBarrio(@Param("ciudadSlug") String ciudadSlug);
}