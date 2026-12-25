package com.rentapi.rentapi.service;

import com.rentapi.rentapi.exception.ResourceNotFoundException;
import com.rentapi.rentapi.model.*;
import com.rentapi.rentapi.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StatsServiceEvaluarRankingTest {

    @Mock private StatsCiudadMensualRepository ciudadStatsRepo;
    @Mock private StatsBarrioMensualRepository barrioStatsRepo;
    @Mock private CiudadRepository ciudadRepo;
    @Mock private BarrioRepository barrioRepo;

    @InjectMocks
    private StatsService statsService;

    private final Ciudad barcelona = Ciudad.builder()
            .id(1L).nombre("Barcelona").slug("barcelona").build();

    private final Barrio gracia = Barrio.builder()
            .id(10L).nombre("Gràcia").slug("gracia").ciudad(barcelona).build();

    private final StatsCiudadMensual statsCiudad = StatsCiudadMensual.builder()
            .ciudad(barcelona)
            .precioMedio(new BigDecimal("1500.00"))
            .precioMedioM2(new BigDecimal("17.50"))
            .percentil25(new BigDecimal("1100.00"))
            .percentil75(new BigDecimal("1900.00"))
            .build();

    private final StatsBarrioMensual statsBarrio = StatsBarrioMensual.builder()
            .barrio(gracia)
            .precioMedio(new BigDecimal("1700.00"))
            .precioMedioM2(new BigDecimal("19.20"))
            .percentil25(new BigDecimal("1300.00"))
            .percentil75(new BigDecimal("2100.00"))
            .build();

    // ─── evaluar ─────────────────────────────────────────────────

    private void stubCiudad() {
        when(ciudadRepo.findBySlug("barcelona")).thenReturn(Optional.of(barcelona));
        when(ciudadStatsRepo.findFirstByCiudad_IdAndHabitacionesOrderByMesDescIdDesc(eq(1L), any()))
                .thenReturn(Optional.of(statsCiudad));
    }

    @Test
    void evaluar_precioEnRango() {
        stubCiudad();

        var result = statsService.evaluar("barcelona", null, new BigDecimal("1500"), null, null);

        assertThat(result.getValoracion()).isEqualTo("en_rango");
        assertThat(result.getPercentilZona()).isEqualTo(50);
        assertThat(result.getDiferenciaPorcentaje()).isEqualTo("+0.0%");
    }

    @Test
    void evaluar_precioPorEncima() {
        stubCiudad();

        var result = statsService.evaluar("barcelona", null, new BigDecimal("2000"), (short) 1, null);

        assertThat(result.getValoracion()).isEqualTo("por_encima");
        assertThat(result.getRecomendacion()).contains("pisos de 1 habitación");
    }

    @Test
    void evaluar_precioPorDebajo() {
        stubCiudad();

        var result = statsService.evaluar("barcelona", null, new BigDecimal("900"), (short) 0, null);

        assertThat(result.getValoracion()).isEqualTo("por_debajo");
        assertThat(result.getDiferenciaPorcentaje()).isEqualTo("-40.0%");
    }

    @Test
    void evaluar_conBarrio_usaDatosDelBarrio() {
        when(barrioRepo.findBySlugAndCiudad_Slug("gracia", "barcelona"))
                .thenReturn(Optional.of(gracia));
        when(barrioStatsRepo.findFirstByBarrio_IdAndHabitacionesOrderByMesDescIdDesc(eq(10L), any()))
                .thenReturn(Optional.of(statsBarrio));

        var result = statsService.evaluar("barcelona", "gracia", new BigDecimal("1700"), (short) 2, null);

        assertThat(result.getPrecioMedioZona()).isEqualByComparingTo("1700.00");
        assertThat(result.getRecomendacion()).contains("Gràcia");
    }

    @Test
    void evaluar_ciudadNoExiste_lanzaNotFoundException() {
        when(ciudadRepo.findBySlug("noexiste")).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                statsService.evaluar("noexiste", null, BigDecimal.TEN, null, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ─── getRanking ──────────────────────────────────────────────

    @Test
    void getRanking_ciudadAsc() {
        when(ciudadStatsRepo.findMesMasReciente()).thenReturn(Optional.of(LocalDate.now()));
        when(ciudadStatsRepo.findRankingAsc(any(), eq(10))).thenReturn(List.of(statsCiudad));

        var result = statsService.getRanking("ciudad", "asc", null, 10);

        assertThat(result.getRanking()).hasSize(1);
        assertThat(result.getRanking().get(0).getZona()).isEqualTo("Barcelona");
    }

    @Test
    void getRanking_ciudadDescPorProvincia_limitaA350() {
        when(ciudadStatsRepo.findMesMasReciente()).thenReturn(Optional.empty());
        when(ciudadStatsRepo.findRankingByProvinciaDesc(any(), eq("barcelona"), eq(350)))
                .thenReturn(List.of(statsCiudad));

        var result = statsService.getRanking("ciudad", "desc", "barcelona", 1000);

        assertThat(result.getRanking()).hasSize(1);
    }

    @Test
    void getRanking_barrioDesc() {
        when(ciudadStatsRepo.findMesMasReciente()).thenReturn(Optional.of(LocalDate.now()));
        when(barrioStatsRepo.findRankingDesc(any(), eq(10))).thenReturn(List.of(statsBarrio));

        var result = statsService.getRanking("barrio", "desc", null, 10);

        assertThat(result.getRanking().get(0).getZona()).isEqualTo("Gràcia");
    }
}
