package com.rentapi.rentapi.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

// Límite por minuto en memoria: suficiente con una sola instancia
@Component
public class LimitadorPeticiones {

    private final Clock clock;
    private final Map<String, Integer> cuenta = new HashMap<>();
    private long minutoActual;

    public LimitadorPeticiones() {
        this(Clock.systemUTC());
    }

    LimitadorPeticiones(Clock clock) {
        this.clock = clock;
    }

    public synchronized void comprobar(String clave, int maximoPorMinuto) {
        long minuto = clock.millis() / 60_000;
        if (minuto != minutoActual) {
            cuenta.clear();
            minutoActual = minuto;
        }
        if (cuenta.merge(clave, 1, Integer::sum) > maximoPorMinuto) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Demasiadas peticiones");
        }
    }
}
