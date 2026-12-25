package com.rentapi.rentapi.controller;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.service.ProcesadorAlertasService;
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

    @PostMapping("/alertas/procesar")
    @Operation(summary = "Cruza los eventos pendientes con las alertas",
            security = @SecurityRequirement(name = "internalSecret"))
    public AppDTO.ProcesadoResponse procesar(
            @RequestHeader(value = "X-Internal-Secret", required = false) String secreto) {
        return procesador.procesar(secreto);
    }
}
