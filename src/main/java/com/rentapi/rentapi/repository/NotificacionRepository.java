package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    List<Notificacion> findTop100ByAlertaIdInOrderByIdDesc(Collection<Long> alertaIds);
}
