package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Dispositivo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DispositivoRepository extends JpaRepository<Dispositivo, Long> {
    Optional<Dispositivo> findByTokenHash(String tokenHash);
}
