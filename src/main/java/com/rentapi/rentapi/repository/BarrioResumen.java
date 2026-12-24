package com.rentapi.rentapi.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Proyección de {@link StatsBarrioMensualRepository#findResumenBarrios(String)}. */
public interface BarrioResumen {
    String getCiudadSlug();
    String getSlug();
    String getNombre();
    LocalDate getMes();
    BigDecimal getPrecioMedio();
    BigDecimal getPrecioMedioM2();
    Integer getTotalMuestras();
}
