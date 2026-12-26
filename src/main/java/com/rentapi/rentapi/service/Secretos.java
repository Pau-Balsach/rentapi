package com.rentapi.rentapi.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class Secretos {

    private Secretos() {}

    // Sin secreto configurado, la función queda desactivada
    public static void exigir(String esperado, String recibido) {
        if (esperado == null || esperado.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Función no configurada");
        }
        if (recibido == null || !MessageDigest.isEqual(
                esperado.getBytes(StandardCharsets.UTF_8), recibido.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credencial no válida");
        }
    }
}
