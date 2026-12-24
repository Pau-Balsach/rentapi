package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.WebDTO;
import com.rentapi.rentapi.repository.BarrioResumen;
import com.rentapi.rentapi.repository.CiudadResumen;
import com.rentapi.rentapi.repository.StatsBarrioMensualRepository;
import com.rentapi.rentapi.repository.StatsCiudadMensualRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WebService {

    private static final DateTimeFormatter MES_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final StatsCiudadMensualRepository ciudadStatsRepo;
    private final StatsBarrioMensualRepository barrioStatsRepo;

    @Transactional(readOnly = true)
    public WebDTO.CiudadesResponse getCiudades() {
        List<WebDTO.CiudadItem> ciudades = ciudadStatsRepo.findResumenCiudades().stream()
                .sorted(Comparator.comparing(CiudadResumen::getSlug))
                .map(f -> new WebDTO.CiudadItem(
                        f.getSlug(),
                        f.getNombre(),
                        f.getMes().format(MES_FMT),
                        f.getPrecioMedio(),
                        f.getPrecioMedioM2(),
                        f.getTotalMuestras()))
                .toList();

        String mes = ciudades.stream()
                .map(WebDTO.CiudadItem::mes)
                .max(Comparator.naturalOrder())
                .orElse(null);

        return new WebDTO.CiudadesResponse(mes, ciudades);
    }

    /** @param ciudad slug de la ciudad; vacío o null devuelve todos los barrios. */
    @Transactional(readOnly = true)
    public WebDTO.BarriosResponse getBarrios(String ciudad) {
        String filtro = (ciudad == null || ciudad.isBlank()) ? null : ciudad;
        List<WebDTO.BarrioItem> barrios = barrioStatsRepo.findResumenBarrios(filtro).stream()
                .sorted(Comparator.comparing(BarrioResumen::getCiudadSlug)
                        .thenComparing(BarrioResumen::getSlug))
                .map(f -> new WebDTO.BarrioItem(
                        f.getCiudadSlug(),
                        f.getSlug(),
                        f.getNombre(),
                        f.getMes().format(MES_FMT),
                        f.getPrecioMedio(),
                        f.getPrecioMedioM2(),
                        f.getTotalMuestras()))
                .toList();

        String mes = barrios.stream()
                .map(WebDTO.BarrioItem::mes)
                .max(Comparator.naturalOrder())
                .orElse(null);

        return new WebDTO.BarriosResponse(mes, barrios);
    }
}
