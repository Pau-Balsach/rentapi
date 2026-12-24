package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.WebDTO;
import com.rentapi.rentapi.repository.BarrioResumen;
import com.rentapi.rentapi.repository.StatsBarrioMensualRepository;
import com.rentapi.rentapi.repository.CiudadResumen;
import com.rentapi.rentapi.repository.StatsCiudadMensualRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebServiceTest {

    @Mock private StatsCiudadMensualRepository ciudadStatsRepo;

    @Mock private StatsBarrioMensualRepository barrioStatsRepo;

    @InjectMocks private WebService webService;

    private CiudadResumen fila(String slug, LocalDate mes) {
        CiudadResumen f = mock(CiudadResumen.class);
        when(f.getSlug()).thenReturn(slug);
        when(f.getNombre()).thenReturn(slug);
        when(f.getMes()).thenReturn(mes);
        when(f.getPrecioMedio()).thenReturn(new BigDecimal("900.00"));
        when(f.getTotalMuestras()).thenReturn(7);
        return f;
    }

    @Test
    void getCiudades_ordenaPorSlugYDevuelveElMesMasReciente() {
        List<CiudadResumen> filas = List.of(
                fila("vic", LocalDate.of(2026, 7, 1)),
                fila("girona", LocalDate.of(2026, 12, 1)));
        when(ciudadStatsRepo.findResumenCiudades()).thenReturn(filas);

        WebDTO.CiudadesResponse r = webService.getCiudades();

        assertThat(r.mes()).isEqualTo("2026-12");
        assertThat(r.ciudades()).extracting(WebDTO.CiudadItem::slug).containsExactly("girona", "vic");
        assertThat(r.ciudades().get(1).mes()).isEqualTo("2026-07");
    }

    @Test
    void getCiudades_sinDatos() {
        when(ciudadStatsRepo.findResumenCiudades()).thenReturn(List.of());

        WebDTO.CiudadesResponse r = webService.getCiudades();

        assertThat(r.mes()).isNull();
        assertThat(r.ciudades()).isEmpty();
    }

    @Test
    void getBarrios_filtraPorCiudad() {
        BarrioResumen f = mock(BarrioResumen.class);
        when(f.getCiudadSlug()).thenReturn("girona");
        when(f.getSlug()).thenReturn("centre");
        when(f.getMes()).thenReturn(LocalDate.of(2026, 12, 1));
        when(barrioStatsRepo.findResumenBarrios("girona")).thenReturn(List.of(f));

        WebDTO.BarriosResponse r = webService.getBarrios("girona");

        assertThat(r.mes()).isEqualTo("2026-12");
        assertThat(r.barrios()).extracting(WebDTO.BarrioItem::slug).containsExactly("centre");
    }

    @Test
    void getBarrios_ciudadEnBlanco_pideTodos() {
        when(barrioStatsRepo.findResumenBarrios(null)).thenReturn(List.of());

        WebDTO.BarriosResponse r = webService.getBarrios(" ");

        assertThat(r.mes()).isNull();
        assertThat(r.barrios()).isEmpty();
    }
}
