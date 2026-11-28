package com.minatech.iot.reporte;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/reportes?tipo=MENSUAL&anio=2026&periodo=11[&equipoId=1][&sensorId=3]. Solo Jefe y Administrador (ver SecurityConfig). */
@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    private final ReporteService servicio;

    public ReporteController(ReporteService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public ResponseEntity<ReporteResponse> reporte(
            @RequestParam String tipo,
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false, defaultValue = "1") int periodo,
            @RequestParam(required = false) Long equipoId,
            @RequestParam(required = false) Long sensorId) {
        int anioFinal = anio != null ? anio : LocalDate.now(ZoneId.of("America/Lima")).getYear();
        return ResponseEntity.ok(servicio.generar(tipo, anioFinal, periodo, equipoId, sensorId));
    }
}
