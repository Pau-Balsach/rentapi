package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Alerta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlertaRepository extends JpaRepository<Alerta, Long> {
    List<Alerta> findByDispositivoIdOrderById(Long dispositivoId);

    Optional<Alerta> findByIdAndDispositivoId(Long id, Long dispositivoId);

    long countByDispositivoId(Long dispositivoId);
}
