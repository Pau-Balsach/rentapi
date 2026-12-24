package com.rentapi.rentapi.dto;

import java.math.BigDecimal;
import java.util.List;

/** DTOs de los endpoints /web, pensados para pintar el frontend con una sola petición. */
public class WebDTO {

    public record CiudadItem(
            String slug,
            String nombre,
            String mes,               // "2026-12": mes del dato de esta ciudad
            BigDecimal precioMedio,
            BigDecimal precioMedioM2,
            Integer totalMuestras) {
    }

    public record CiudadesResponse(
            String mes,               // mes más reciente entre todas las ciudades
            List<CiudadItem> ciudades) {
    }

    public record BarrioItem(
            String ciudadSlug,
            String slug,
            String nombre,
            String mes,
            BigDecimal precioMedio,
            BigDecimal precioMedioM2,
            Integer totalMuestras) {
    }

    public record BarriosResponse(
            String mes,               // mes más reciente entre los barrios devueltos
            List<BarrioItem> barrios) {
    }
}
