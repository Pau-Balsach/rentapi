package com.rentapi.rentapi.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "alertas")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Alerta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispositivo_id", nullable = false)
    private Long dispositivoId;

    @Column(name = "ciudad_id", nullable = false)
    private Long ciudadId;

    @Column(name = "precio_max", nullable = false)
    private BigDecimal precioMax;

    @Column(name = "habitaciones_min")
    private Short habitacionesMin;

    @Column(name = "metros_min")
    private Integer metrosMin;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activa = true;

    @Column(name = "solo_bajo_mediana", nullable = false)
    @Builder.Default
    private Boolean soloBajoMediana = false;

    // Vacío = toda la ciudad
    @ElementCollection
    @CollectionTable(name = "alerta_barrios", joinColumns = @JoinColumn(name = "alerta_id"))
    @Column(name = "barrio_id")
    @Builder.Default
    private Set<Long> barrioIds = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = OffsetDateTime.now();
    }
}
