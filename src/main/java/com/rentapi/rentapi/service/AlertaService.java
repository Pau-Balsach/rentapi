package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.exception.ResourceNotFoundException;
import com.rentapi.rentapi.model.*;
import com.rentapi.rentapi.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AlertaService {

    // Un anuncio que lleva más días sin verse puede estar retirado
    private static final int DIAS_VISTO = 7;

    static final int MAX_ALERTAS = 20;

    private final AlertaRepository alertaRepo;
    private final NotificacionRepository notificacionRepo;
    private final CiudadRepository ciudadRepo;
    private final BarrioRepository barrioRepo;
    private final PisoRepository pisoRepo;
    private final DesviacionService desviaciones;

    @Transactional(readOnly = true)
    public List<AppDTO.AlertaResponse> listar(Long dispositivoId) {
        return alertaRepo.findByDispositivoIdOrderById(dispositivoId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public AppDTO.AlertaResponse crear(Long dispositivoId, AppDTO.AlertaRequest request) {
        if (alertaRepo.countByDispositivoId(dispositivoId) >= MAX_ALERTAS) {
            throw new IllegalArgumentException("Máximo " + MAX_ALERTAS + " alertas por dispositivo");
        }
        Alerta alerta = Alerta.builder().dispositivoId(dispositivoId).build();
        aplicar(alerta, request);
        return toResponse(alertaRepo.save(alerta));
    }

    @Transactional
    public AppDTO.AlertaResponse editar(Long dispositivoId, Long id, AppDTO.AlertaRequest request) {
        Alerta alerta = buscar(dispositivoId, id);
        aplicar(alerta, request);
        return toResponse(alertaRepo.save(alerta));
    }

    @Transactional
    public void borrar(Long dispositivoId, Long id) {
        alertaRepo.delete(buscar(dispositivoId, id));
    }

    // Anuncios activos que ya cumplen la alerta (no generan notificación)
    @Transactional(readOnly = true)
    public List<AppDTO.AnuncioResponse> coincidencias(Long dispositivoId, Long id) {
        Alerta a = buscar(dispositivoId, id);
        boolean todaLaCiudad = a.getBarrioIds().isEmpty();
        List<Piso> candidatos = pisoRepo.findCoincidencias(
                        a.getCiudadId(),
                        a.getPrecioMax(),
                        a.getHabitacionesMin() == null ? (short) 0 : a.getHabitacionesMin(),
                        a.getMetrosMin() == null ? 0 : a.getMetrosMin(),
                        todaLaCiudad,
                        todaLaCiudad ? Set.of(-1L) : a.getBarrioIds(),
                        // fecha_scraping se guarda en hora de Madrid
                        LocalDateTime.now(ZoneId.of("Europe/Madrid")).minusDays(DIAS_VISTO),
                        PisoService.pendienteLimite(),
                        // El filtro por mediana se aplica después: hay que pedir más de 50
                        PageRequest.of(0, a.getSoloBajoMediana() ? 500 : 50));
        Map<Long, Integer> d = desviaciones.de(candidatos.stream().map(Piso::getId).toList());
        return candidatos.stream()
                .filter(p -> !a.getSoloBajoMediana() || DesviacionService.porDebajo(d.get(p.getId())))
                .limit(50)
                .map(p -> toAnuncio(p, d.get(p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AppDTO.NotificacionResponse> notificaciones(Long dispositivoId) {
        List<Long> alertas = alertaRepo.findByDispositivoIdOrderById(dispositivoId)
                .stream().map(Alerta::getId).toList();
        if (alertas.isEmpty()) return List.of();

        List<Notificacion> lista = notificacionRepo.findTop100ByAlertaIdInOrderByIdDesc(alertas);
        Map<Long, Piso> pisos = pisoRepo.findAllById(lista.stream().map(Notificacion::getPisoId).toList())
                .stream().collect(Collectors.toMap(Piso::getId, Function.identity()));
        Map<Long, Integer> d = desviaciones.de(pisos.keySet());
        return lista.stream()
                .map(n -> {
                    Piso p = pisos.get(n.getPisoId());
                    return new AppDTO.NotificacionResponse(n.getId(), n.getAlertaId(), n.getTipo(),
                            n.getPrecio(), n.getEstado(), n.getCreatedAt(),
                            p == null ? null : toAnuncio(p, d.get(p.getId())),
                            p != null && !Boolean.FALSE.equals(p.getActivo()));
                })
                .toList();
    }

    private Alerta buscar(Long dispositivoId, Long id) {
        return alertaRepo.findByIdAndDispositivoId(id, dispositivoId)
                .orElseThrow(() -> new ResourceNotFoundException("Alerta no encontrada: " + id));
    }

    private void aplicar(Alerta alerta, AppDTO.AlertaRequest r) {
        if (r.precioMax() == null || r.precioMax().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("precioMax debe ser un valor positivo");
        }
        if (r.ciudad() == null || r.ciudad().isBlank()) {
            throw new IllegalArgumentException("La ciudad es obligatoria");
        }
        Ciudad ciudad = ciudadRepo.findBySlug(r.ciudad())
                .orElseThrow(() -> new ResourceNotFoundException("Ciudad no encontrada: " + r.ciudad()));

        Set<Long> barrios = new HashSet<>();
        for (String slug : r.barrios() == null ? List.<String>of() : r.barrios()) {
            barrios.add(barrioRepo.findBySlugAndCiudad_Slug(slug, r.ciudad())
                    .orElseThrow(() -> new ResourceNotFoundException("Barrio no encontrado: " + slug))
                    .getId());
        }

        alerta.setCiudadId(ciudad.getId());
        alerta.setPrecioMax(r.precioMax());
        alerta.setHabitacionesMin(r.habitacionesMin());
        alerta.setMetrosMin(r.metrosMin());
        alerta.setActiva(r.activa() == null || r.activa());
        // Si no llega (versión antigua de la app) se conserva lo que había
        if (r.soloBajoMediana() != null) alerta.setSoloBajoMediana(r.soloBajoMediana());
        alerta.getBarrioIds().clear();
        alerta.getBarrioIds().addAll(barrios);
    }

    private AppDTO.AlertaResponse toResponse(Alerta a) {
        String ciudad = ciudadRepo.findById(a.getCiudadId()).map(Ciudad::getSlug).orElse(null);
        List<String> barrios = barrioRepo.findAllById(a.getBarrioIds()).stream()
                .map(Barrio::getSlug).sorted().toList();
        return new AppDTO.AlertaResponse(a.getId(), ciudad, barrios, a.getPrecioMax(),
                a.getHabitacionesMin(), a.getMetrosMin(), a.getActiva(), a.getCreatedAt(),
                a.getSoloBajoMediana());
    }

    private AppDTO.AnuncioResponse toAnuncio(Piso p, Integer desviacion) {
        return new AppDTO.AnuncioResponse(p.getId(), p.getFuente(),
                p.getCiudad() != null ? p.getCiudad().getNombre() : null,
                p.getBarrio() != null ? p.getBarrio().getNombre() : null,
                p.getPrecioMes(), p.getMetrosCuadrados(), p.getHabitaciones(), p.getUrl(),
                desviacion);
    }
}
