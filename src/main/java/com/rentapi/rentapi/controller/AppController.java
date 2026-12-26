package com.rentapi.rentapi.controller;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.service.AlertaService;
import com.rentapi.rentapi.service.DispositivoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/app")
@RequiredArgsConstructor
@Tag(name = "App de alertas", description = "Dispositivos y alertas de precio")
public class AppController {

    private static final String TOKEN = "X-Device-Token";

    private final DispositivoService dispositivos;
    private final AlertaService alertas;

    @PostMapping("/dispositivos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra un dispositivo con el código de invitación. El token solo se muestra aquí")
    public AppDTO.RegistroResponse registrar(@RequestBody AppDTO.RegistroRequest request) {
        return new AppDTO.RegistroResponse(dispositivos.registrar(request.codigo()));
    }

    @PutMapping("/dispositivos/push")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Guarda el token push del dispositivo", security = @SecurityRequirement(name = "deviceToken"))
    public void push(@RequestHeader(value = TOKEN, required = false) String token,
                     @RequestBody AppDTO.PushRequest request) {
        dispositivos.guardarTokenPush(dispositivos.autenticar(token), request.token());
    }

    @GetMapping("/alertas")
    @Operation(summary = "Lista las alertas", security = @SecurityRequirement(name = "deviceToken"))
    public List<AppDTO.AlertaResponse> listar(@RequestHeader(value = TOKEN, required = false) String token) {
        return alertas.listar(id(token));
    }

    @PostMapping("/alertas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una alerta", security = @SecurityRequirement(name = "deviceToken"))
    public AppDTO.AlertaResponse crear(@RequestHeader(value = TOKEN, required = false) String token,
                                       @RequestBody AppDTO.AlertaRequest request) {
        return alertas.crear(id(token), request);
    }

    @PutMapping("/alertas/{alertaId}")
    @Operation(summary = "Edita, activa o pausa una alerta", security = @SecurityRequirement(name = "deviceToken"))
    public AppDTO.AlertaResponse editar(@RequestHeader(value = TOKEN, required = false) String token,
                                        @PathVariable Long alertaId,
                                        @RequestBody AppDTO.AlertaRequest request) {
        return alertas.editar(id(token), alertaId, request);
    }

    @DeleteMapping("/alertas/{alertaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borra una alerta", security = @SecurityRequirement(name = "deviceToken"))
    public void borrar(@RequestHeader(value = TOKEN, required = false) String token,
                       @PathVariable Long alertaId) {
        alertas.borrar(id(token), alertaId);
    }

    @GetMapping("/alertas/{alertaId}/coincidencias")
    @Operation(summary = "Anuncios activos que ya cumplen la alerta (máx. 50)",
            security = @SecurityRequirement(name = "deviceToken"))
    public List<AppDTO.AnuncioResponse> coincidencias(@RequestHeader(value = TOKEN, required = false) String token,
                                                      @PathVariable Long alertaId) {
        return alertas.coincidencias(id(token), alertaId);
    }

    @GetMapping("/notificaciones")
    @Operation(summary = "Últimos 100 avisos", security = @SecurityRequirement(name = "deviceToken"))
    public List<AppDTO.NotificacionResponse> notificaciones(
            @RequestHeader(value = TOKEN, required = false) String token) {
        return alertas.notificaciones(id(token));
    }

    private Long id(String token) {
        return dispositivos.autenticar(token).getId();
    }
}
