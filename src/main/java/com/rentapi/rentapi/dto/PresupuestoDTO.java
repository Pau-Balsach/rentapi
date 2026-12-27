package com.rentapi.rentapi.dto;

import java.math.BigDecimal;
import java.util.List;

public class PresupuestoDTO {

    public record Barrio(String slug, String nombre, int anuncios, BigDecimal precioMediano) {}

    public record Respuesta(String ciudad, int total, List<Barrio> barrios) {}
}
