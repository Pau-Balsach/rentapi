package com.rentapi.rentapi.controller;

import com.rentapi.rentapi.dto.WebDTO;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/web")
@RequiredArgsConstructor
@Tag(name = "Web", description = "Endpoints optimizados para el frontend")
@SecurityRequirement(name = "ApiKeyAuth")
public class WebController {

    private final WebService webService;
    private final RateLimitService rateLimitService;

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
}
