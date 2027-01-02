package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.PisoDTO;
import com.rentapi.rentapi.model.Piso;
import com.rentapi.rentapi.repository.PisoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PisoService {

    private final PisoRepository pisoRepository;
    private final DesviacionService desviaciones;

    // Igual que las estadísticas y las alertas: un anuncio sin ver en 7 días se da por retirado
    private static final int DIAS_VISTO = 7;

    // Un anuncio marcado que no se ha podido comprobar en este tiempo deja de mostrarse
    static final int HORAS_PENDIENTE = 24;

    static LocalDateTime pendienteLimite() {
        return LocalDateTime.now(ZoneId.of("Europe/Madrid")).minusHours(HORAS_PENDIENTE);
    }

    // fecha_scraping se guarda en hora de Madrid
    private static LocalDateTime vistoDesde() {
        return LocalDateTime.now(ZoneId.of("Europe/Madrid")).minusDays(DIAS_VISTO);
    }

    // ─────────────────────────────────────────────────────────────
    // Pisos por ciudad
    // ─────────────────────────────────────────────────────────────

    public PisoDTO.PisoListResponse getPisosByCiudad(String ciudadSlug) {
        List<Piso> pisos = pisoRepository.findActivosByCiudadSlug(ciudadSlug, vistoDesde(), pendienteLimite());
        if (pisos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No se encontraron pisos activos para la ciudad: " + ciudadSlug);
        }
        return PisoDTO.PisoListResponse.builder()
                .total(pisos.size())
                .filtroAplicado("ciudad=" + ciudadSlug)
                .pisos(pisos.stream().map(this::toResponse).toList())
                .build();
    }

    // ─────────────────────────────────────────────────────────────
    // Pisos por barrio
    // ─────────────────────────────────────────────────────────────

    public PisoDTO.PisoListResponse getPisosByBarrio(String ciudadSlug, String barrioSlug) {
        List<Piso> pisos = pisoRepository.findActivosByCiudadSlugAndBarrioSlug(ciudadSlug, barrioSlug, vistoDesde(), pendienteLimite());
        if (pisos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No se encontraron pisos activos para el barrio: " + barrioSlug + " en " + ciudadSlug);
        }
        Map<Long, Integer> d = desviaciones.de(pisos.stream().map(Piso::getId).toList());
        return PisoDTO.PisoListResponse.builder()
                .total(pisos.size())
                .filtroAplicado("ciudad=" + ciudadSlug + ", barrio=" + barrioSlug)
                .pisos(pisos.stream().map(p -> {
                    PisoDTO.PisoResponse r = toResponse(p);
                    r.setDesviacionBarrio(d.get(p.getId()));
                    return r;
                }).toList())
                .build();
    }

    // ─────────────────────────────────────────────────────────────
    // Pisos por precio (con ciudad obligatoria y barrio opcional)
    // ─────────────────────────────────────────────────────────────

    /**
     * Devuelve pisos con precio <= precioMax.
     * Si se indica barrioSlug, filtra también por barrio.
     */
    public PisoDTO.PisoListResponse getPisosByPrecioMaximo(String ciudadSlug,
                                                            String barrioSlug,
                                                            BigDecimal precioMax) {
        List<Piso> pisos = pisoRepository.findActivosByPrecioMaximo(ciudadSlug, barrioSlug, precioMax, vistoDesde(), pendienteLimite());
        if (pisos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No se encontraron pisos con precio <= " + precioMax + " en la zona indicada.");
        }
        String filtro = construirDescripcionFiltro(ciudadSlug, barrioSlug)
                + ", precio_max=" + precioMax + "€";
        return PisoDTO.PisoListResponse.builder()
                .total(pisos.size())
                .filtroAplicado(filtro)
                .pisos(pisos.stream().map(this::toResponse).toList())
                .build();
    }

    /**
     * Devuelve pisos con precio >= precioMin.
     * Si se indica barrioSlug, filtra también por barrio.
     */
    public PisoDTO.PisoListResponse getPisosByPrecioMinimo(String ciudadSlug,
                                                            String barrioSlug,
                                                            BigDecimal precioMin) {
        List<Piso> pisos = pisoRepository.findActivosByPrecioMinimo(ciudadSlug, barrioSlug, precioMin, vistoDesde(), pendienteLimite());
        if (pisos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No se encontraron pisos con precio >= " + precioMin + " en la zona indicada.");
        }
        String filtro = construirDescripcionFiltro(ciudadSlug, barrioSlug)
                + ", precio_min=" + precioMin + "€";
        return PisoDTO.PisoListResponse.builder()
                .total(pisos.size())
                .filtroAplicado(filtro)
                .pisos(pisos.stream().map(this::toResponse).toList())
                .build();
    }

    /**
     * Devuelve pisos dentro del rango [precioMin, precioMax].
     * Si se indica barrioSlug, filtra también por barrio.
     */
    public PisoDTO.PisoListResponse getPisosByRangoPrecio(String ciudadSlug,
                                                           String barrioSlug,
                                                           BigDecimal precioMin,
                                                           BigDecimal precioMax) {
        List<Piso> pisos = pisoRepository.findActivosByRangoPrecio(ciudadSlug, barrioSlug, precioMin, precioMax, vistoDesde(), pendienteLimite());
        if (pisos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No se encontraron pisos en el rango " + precioMin + "€ - " + precioMax + "€ en la zona indicada.");
        }
        String filtro = construirDescripcionFiltro(ciudadSlug, barrioSlug)
                + ", precio_min=" + precioMin + "€, precio_max=" + precioMax + "€";
        return PisoDTO.PisoListResponse.builder()
                .total(pisos.size())
                .filtroAplicado(filtro)
                .pisos(pisos.stream().map(this::toResponse).toList())
                .build();
    }

    // ─────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────

    private PisoDTO.PisoResponse toResponse(Piso p) {
        return PisoDTO.PisoResponse.builder()
                .id(p.getId())
                .fuente(p.getFuente())
                .ciudad(p.getCiudad() != null ? p.getCiudad().getNombre() : null)
                .ciudadSlug(p.getCiudad() != null ? p.getCiudad().getSlug() : null)
                .barrio(p.getBarrio() != null ? p.getBarrio().getNombre() : null)
                .barrioSlug(p.getBarrio() != null ? p.getBarrio().getSlug() : null)
                .precioMes(p.getPrecioMes())
                .metrosCuadrados(p.getMetrosCuadrados())
                .habitaciones(p.getHabitaciones())
                .planta(p.getPlanta())
                .amueblado(p.getAmueblado())
                .permiteMascotas(p.getPermiteMascotas())
                .fechaPublicacion(p.getFechaPublicacion())
                .fechaScraping(p.getFechaScraping())
                .build();
    }

    private String construirDescripcionFiltro(String ciudadSlug, String barrioSlug) {
        String filtro = "ciudad=" + ciudadSlug;
        if (barrioSlug != null) filtro += ", barrio=" + barrioSlug;
        return filtro;
    }
}
