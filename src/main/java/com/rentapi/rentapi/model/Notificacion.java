package com.rentapi.rentapi.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

// Las filas las crea ProcesadorAlertasService; desde JPA solo se leen
@Entity
@Table(name = "notificaciones")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alerta_id", nullable = false)
    private Long alertaId;

    @Column(name = "piso_id", nullable = false)
    private Long pisoId;

    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false)
    private BigDecimal precio;

    @Column(nullable = false)
    private String estado;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
}
