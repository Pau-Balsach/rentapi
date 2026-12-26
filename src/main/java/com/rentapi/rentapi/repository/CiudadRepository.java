package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Ciudad;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CiudadRepository extends JpaRepository<Ciudad, Long> {

    Optional<Ciudad> findBySlug(String slug);

    // La provincia se carga en la misma consulta para no lanzar una por ciudad
    @Override
    @EntityGraph(attributePaths = "provincia")
    List<Ciudad> findAll();

    @EntityGraph(attributePaths = "provincia")
    List<Ciudad> findByProvincia_Slug(String provinciaSlug);

    // Barrios de todas las ciudades en una sola consulta: [ciudadId, total]
    @Query("SELECT b.ciudad.id, COUNT(b) FROM Barrio b GROUP BY b.ciudad.id")
    List<Object[]> contarBarriosPorCiudad();
}
