package com.rentapi.rentapi.controller;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.service.EnvioPushService;
import com.rentapi.rentapi.service.ProcesadorAlertasService;
import com.rentapi.rentapi.service.Secretos;
import com.rentapi.rentapi.service.VigilanteService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/internal")
@RequiredArgsConstructor
@Tag(name = "Interno", description = "Lo llama el workflow del scraper")
public class InternalController {

    private final ProcesadorAlertasService procesador;
    private final EnvioPushService envio;
    private final VigilanteService vigilante;

    @Value("${APP_INTERNAL_SECRET:}")
    private String secretoInterno;

    @PostMapping("/alertas/procesar")
    @Operation(summary = "Cruza los eventos pendientes con las alertas y envía los avisos",
            security = @SecurityRequirement(name = "internalSecret"))
    public AppDTO.ProcesadoResponse procesar(
            @RequestHeader(value = "X-Internal-Secret", required = false) String secreto) {
        AppDTO.ProcesadoResponse resultado = procesador.procesar(secreto);
        vigilante.revisar();
        envio.enviarPendientes();
        return resultado;
    }

    // Lo llama un workflow programado, que funciona aunque el PC del scraper esté apagado
    @PostMapping("/vigilancia")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revisa los portales y envía lo pendiente",
            security = @SecurityRequirement(name = "internalSecret"))
    public void vigilancia(@RequestHeader(value = "X-Internal-Secret", required = false) String secreto) {
        Secretos.exigir(secretoInterno, secreto);
        vigilante.revisar();
        envio.enviarPendientes();
    }
}
