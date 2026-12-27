package com.rentapi.rentapi.controller;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.dto.PresupuestoDTO;
import com.rentapi.rentapi.dto.WebDTO;
import com.rentapi.rentapi.service.PresupuestoService;
import com.rentapi.rentapi.service.HistorialService;
import com.rentapi.rentapi.model.Usuario;
import com.rentapi.rentapi.service.RateLimitService;
import com.rentapi.rentapi.service.WebService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/web")
@RequiredArgsConstructor
@Tag(name = "Web", description = "Endpoints optimizados para el frontend")
@SecurityRequirement(name = "ApiKeyAuth")
public class WebController {

    private final WebService webService;
    private final RateLimitService rateLimitService;
    private final PresupuestoService presupuestoService;
    private final HistorialService historialService;

    @GetMapping("/ciudades")
    @Operation(
            summary = "Resumen de todas las ciudades",
            description = "Una fila por ciudad con el último mes disponible (todas las tipologías)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumen devuelto correctamente"),
            @ApiResponse(responseCode = "401", description = "API Key no válida o ausente")
    })
    public ResponseEntity<WebDTO.CiudadesResponse> getCiudades(HttpServletRequest request) {
        Usuario usuario = (Usuario) request.getAttribute("usuario");
        if (usuario == null) {
            throw new IllegalStateException("Usuario no autenticado.");
        }
        rateLimitService.registrar(usuario, "/api/v1/web/ciudades");
        return ResponseEntity.ok(webService.getCiudades());
    }

    @GetMapping("/barrios")
    @Operation(
            summary = "Resumen de barrios",
            description = "Una fila por barrio con el último mes disponible. Sin 'ciudad' devuelve todos."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumen devuelto correctamente"),
            @ApiResponse(responseCode = "401", description = "API Key no válida o ausente")
    })
    public ResponseEntity<WebDTO.BarriosResponse> getBarrios(
            @RequestParam(required = false) String ciudad,
            HttpServletRequest request) {
        Usuario usuario = (Usuario) request.getAttribute("usuario");
        if (usuario == null) {
            throw new IllegalStateException("Usuario no autenticado.");
        }
        rateLimitService.registrar(usuario, "/api/v1/web/barrios");
        return ResponseEntity.ok(webService.getBarrios(ciudad));
    }

    @GetMapping("/presupuesto")
    @Operation(summary = "Barrios con anuncios que caben en el presupuesto")
    public PresupuestoDTO.Respuesta getPresupuesto(
            @RequestParam String ciudad, @RequestParam BigDecimal precioMax,
            @RequestParam(required = false) Integer metrosMin,
            @RequestParam(required = false) Integer habitacionesMin,
            HttpServletRequest request) {
        registrar(request, "/api/v1/web/presupuesto");
        return presupuestoService.barrios(ciudad, precioMax, metrosMin, habitacionesMin);
    }

    @GetMapping("/presupuesto/anuncios")
    @Operation(summary = "Anuncios de un barrio que caben en el presupuesto (máx. 100)")
    public List<AppDTO.AnuncioResponse> getAnunciosPresupuesto(
            @RequestParam String barrio,
            @RequestParam String ciudad, @RequestParam BigDecimal precioMax,
            @RequestParam(required = false) Integer metrosMin,
            @RequestParam(required = false) Integer habitacionesMin,
            HttpServletRequest request) {
        registrar(request, "/api/v1/web/presupuesto/anuncios");
        return presupuestoService.anuncios(ciudad, barrio, precioMax, metrosMin, habitacionesMin);
    }

    @GetMapping("/pisos/{pisoId}/historial")
    @Operation(summary = "Desde cuándo se ve el anuncio y sus cambios de precio")
    public AppDTO.HistorialResponse getHistorial(@PathVariable Long pisoId, HttpServletRequest request) {
        registrar(request, "/api/v1/web/pisos/historial");
        return historialService.de(pisoId);
    }

    private void registrar(HttpServletRequest request, String endpoint) {
        Usuario usuario = (Usuario) request.getAttribute("usuario");
        if (usuario == null) {
            throw new IllegalStateException("Usuario no autenticado.");
        }
        rateLimitService.registrar(usuario, endpoint);
    }
}
