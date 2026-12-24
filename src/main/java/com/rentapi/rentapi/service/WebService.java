package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.WebDTO;
import com.rentapi.rentapi.repository.CiudadResumen;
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
}
