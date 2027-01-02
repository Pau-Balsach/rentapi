package com.rentapi.rentapi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public class AppDTO {

    public record RegistroRequest(String codigo) {}

    public record RegistroResponse(String token) {}

    // Token de Expo Push del móvil
    public record PushRequest(String token) {}

    // barrios: slugs; vacío o null = toda la ciudad. activa: null = true
    public record AlertaRequest(String ciudad, List<String> barrios, BigDecimal precioMax,
                                Short habitacionesMin, Integer metrosMin, Boolean activa,
                                Boolean soloBajoMediana) {}

    public record AlertaResponse(Long id, String ciudad, List<String> barrios, BigDecimal precioMax,
                                 Short habitacionesMin, Integer metrosMin, boolean activa,
                                 OffsetDateTime creada, boolean soloBajoMediana) {}

    public record AnuncioResponse(Long pisoId, String fuente, String ciudad, String barrio,
                                  BigDecimal precioMes, Integer metrosCuadrados, Short habitaciones,
                                  String url, Integer desviacion) {}

    public record NotificacionResponse(Long id, Long alertaId, String tipo, BigDecimal precio,
                                       String estado, OffsetDateTime fecha, AnuncioResponse anuncio,
                                       boolean publicado) {}

    // diasSinVer: días desde la última vez que el scraper vio el anuncio
    public record SeguidoResponse(BigDecimal precioAlSeguir, boolean publicado, int diasSinVer,
                                  AnuncioResponse anuncio) {}

    public record CambioPrecio(LocalDate fecha, BigDecimal precio, BigDecimal precioAnterior) {}

    // vistoDesde: primera vez que lo vio el scraper, no la fecha de publicación
    public record HistorialResponse(LocalDate vistoDesde, int diasDesdeEntonces, List<CambioPrecio> cambios) {}

    public record ProcesadoResponse(long eventos, long notificaciones) {}
}
