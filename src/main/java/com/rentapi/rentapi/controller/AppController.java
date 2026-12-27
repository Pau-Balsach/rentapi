package com.rentapi.rentapi.controller;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.dto.PresupuestoDTO;
import com.rentapi.rentapi.service.PresupuestoService;
import com.rentapi.rentapi.service.AlertaService;
import com.rentapi.rentapi.service.DispositivoService;
import com.rentapi.rentapi.service.HistorialService;
import com.rentapi.rentapi.service.SeguimientoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/app")
@RequiredArgsConstructor
@Tag(name = "App de alertas", description = "Dispositivos y alertas de precio")
public class AppController {

    private static final String TOKEN = "X-Device-Token";

    private final DispositivoService dispositivos;
    private final AlertaService alertas;
    private final SeguimientoService seguimientos;
    private final PresupuestoService presupuesto;
    private final HistorialService historial;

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

    @GetMapping("/seguidos")
    @Operation(summary = "Pisos seguidos", security = @SecurityRequirement(name = "deviceToken"))
    public List<AppDTO.SeguidoResponse> seguidos(@RequestHeader(value = TOKEN, required = false) String token) {
        return seguimientos.listar(id(token));
    }

    @PutMapping("/seguidos/{pisoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sigue un piso (máx. 50)", security = @SecurityRequirement(name = "deviceToken"))
    public void seguir(@RequestHeader(value = TOKEN, required = false) String token, @PathVariable Long pisoId) {
        seguimientos.seguir(id(token), pisoId);
    }

    @DeleteMapping("/seguidos/{pisoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deja de seguir un piso", security = @SecurityRequirement(name = "deviceToken"))
    public void dejar(@RequestHeader(value = TOKEN, required = false) String token, @PathVariable Long pisoId) {
        seguimientos.dejar(id(token), pisoId);
    }

    @GetMapping("/presupuesto")
    @Operation(summary = "Barrios con anuncios que caben en el presupuesto",
            security = @SecurityRequirement(name = "deviceToken"))
    public PresupuestoDTO.Respuesta presupuesto(@RequestHeader(value = TOKEN, required = false) String token,
            @RequestParam String ciudad, @RequestParam BigDecimal precioMax,
            @RequestParam(required = false) Integer metrosMin,
            @RequestParam(required = false) Integer habitacionesMin) {
        id(token);
        return presupuesto.barrios(ciudad, precioMax, metrosMin, habitacionesMin);
    }

    @GetMapping("/presupuesto/anuncios")
    @Operation(summary = "Anuncios de un barrio que caben en el presupuesto (máx. 100)",
            security = @SecurityRequirement(name = "deviceToken"))
    public List<AppDTO.AnuncioResponse> anunciosPresupuesto(
            @RequestHeader(value = TOKEN, required = false) String token, @RequestParam String barrio,
            @RequestParam String ciudad, @RequestParam BigDecimal precioMax,
            @RequestParam(required = false) Integer metrosMin,
            @RequestParam(required = false) Integer habitacionesMin) {
        id(token);
        return presupuesto.anuncios(ciudad, barrio, precioMax, metrosMin, habitacionesMin);
    }

    @GetMapping("/pisos/{pisoId}/historial")
    @Operation(summary = "Desde cuándo se ve el anuncio y sus cambios de precio",
            security = @SecurityRequirement(name = "deviceToken"))
    public AppDTO.HistorialResponse historial(@RequestHeader(value = TOKEN, required = false) String token,
                                              @PathVariable Long pisoId) {
        id(token);
        return historial.de(pisoId);
    }

    private Long id(String token) {
        return dispositivos.autenticar(token).getId();
    }
}
