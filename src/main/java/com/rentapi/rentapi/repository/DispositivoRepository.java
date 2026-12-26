package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Dispositivo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface DispositivoRepository extends JpaRepository<Dispositivo, Long> {
    Optional<Dispositivo> findByTokenHash(String tokenHash);

    @Transactional
    @Modifying
    @Query("UPDATE Dispositivo d SET d.tokenPush = null WHERE d.tokenPush = :tokenPush")
    void olvidarTokenPush(@Param("tokenPush") String tokenPush);

    @Transactional
    @Modifying
    @Query(value = "UPDATE notificaciones SET estado = 'DESCARTADA' WHERE estado = 'PENDIENTE' "
            + "AND alerta_id IN (SELECT id FROM alertas WHERE dispositivo_id = :id)", nativeQuery = true)
    void descartarPendientes(@Param("id") Long id);
}
