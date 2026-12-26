package com.rentapi.rentapi.service;

import com.rentapi.rentapi.model.Dispositivo;
import com.rentapi.rentapi.repository.DispositivoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class DispositivoService {

    private final DispositivoRepository repo;
    private final LimitadorPeticiones limitador;
    private final String codigoInvitacion;
    private final SecureRandom random = new SecureRandom();

    public DispositivoService(DispositivoRepository repo, LimitadorPeticiones limitador,
                              @Value("${APP_INVITE_CODE:}") String codigoInvitacion) {
        this.repo = repo;
        this.limitador = limitador;
        this.codigoInvitacion = codigoInvitacion;
    }

    public String registrar(String codigo) {
        // Límite global: no depende de una IP que se pueda falsear
        limitador.comprobar("registro", 5);
        Secretos.exigir(codigoInvitacion, codigo);

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        repo.save(Dispositivo.builder().tokenHash(hash(token)).build());
        return token;
    }

    public Dispositivo autenticar(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Falta el token del dispositivo");
        }
        Dispositivo dispositivo = repo.findByTokenHash(hash(token))
                .filter(d -> Boolean.TRUE.equals(d.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token no válido"));
        limitador.comprobar("dispositivo-" + dispositivo.getId(), 60);
        return dispositivo;
    }

    public void guardarTokenPush(Dispositivo dispositivo, String tokenPush) {
        if (tokenPush == null || !tokenPush.matches("Expo(nent)?PushToken\\[[A-Za-z0-9_-]{1,200}]")) {
            throw new IllegalArgumentException("Token push no válido");
        }
        if (tokenPush.equals(dispositivo.getTokenPush())) {
            return;
        }
        // El primer registro no debe disparar los avisos acumulados; quedan en el historial
        if (dispositivo.getTokenPush() == null) {
            repo.descartarPendientes(dispositivo.getId());
        }
        // Un móvil reinstalado no debe recibir los avisos por duplicado
        repo.olvidarTokenPush(tokenPush);
        dispositivo.setTokenPush(tokenPush);
        repo.save(dispositivo);
    }

    static String hash(String token) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
