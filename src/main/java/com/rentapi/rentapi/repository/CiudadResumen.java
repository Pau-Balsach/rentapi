package com.rentapi.rentapi.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Proyección de {@link StatsCiudadMensualRepository#findResumenCiudades()}. */
public interface CiudadResumen {
    String getSlug();
    String getNombre();
    LocalDate getMes();
    BigDecimal getPrecioMedio();
    BigDecimal getPrecioMedioM2();
    Integer getTotalMuestras();
}
