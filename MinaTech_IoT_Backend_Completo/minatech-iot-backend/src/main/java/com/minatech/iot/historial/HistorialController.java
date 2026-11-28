package com.minatech.iot.historial;

import com.minatech.iot.common.ApiException;
import com.minatech.iot.repository.LecturaTelemetriaRepository;
import com.minatech.iot.repository.ResumenDiarioSensorRepository;
import com.minatech.iot.repository.SensorMinaRepository;
import com.minatech.iot.reporte.DatosEjemploService;
import com.minatech.iot.retencion.RetencionService;
import com.minatech.iot.retencion.dto.ResultadoRetencion;
import com.minatech.iot.sensor.dto.LecturaHistorialResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Historial de datos de sensores por rango de fechas + disparo manual de la retencion (solo Administrador). */
@RestController
@RequestMapping("/api")
public class HistorialController {

    private static final int MAX_LECTURAS = 2000;

    private final SensorMinaRepository sensorRepository;
    private final LecturaTelemetriaRepository lecturaRepository;
    private final ResumenDiarioSensorRepository resumenRepository;
    private final RetencionService retencionService;
    private final DatosEjemploService datosEjemploService;

    public HistorialController(SensorMinaRepository sensorRepository,
                               LecturaTelemetriaRepository lecturaRepository,
                               ResumenDiarioSensorRepository resumenRepository,
                               RetencionService retencionService,
                               DatosEjemploService datosEjemploService) {
        this.datosEjemploService = datosEjemploService;
        this.sensorRepository = sensorRepository;
        this.lecturaRepository = lecturaRepository;
        this.resumenRepository = resumenRepository;
        this.retencionService = retencionService;
    }

    /** GET /api/sensores/{id}/resumen-diario?desde=2026-11-01&hasta=2026-11-27 (dias cerrados, para siempre). */
    @GetMapping("/sensores/{id}/resumen-diario")
    public ResponseEntity<List<ResumenDiarioResponse>> resumenDiario(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        validar(id, desde, hasta);
        return ResponseEntity.ok(resumenRepository
                .findBySensorMinaIdAndFechaBetweenOrderByFechaAsc(id, desde, hasta).stream()
                .map(ResumenDiarioResponse::desde)
                .toList());
    }

    /**
     * GET /api/sensores/{id}/lecturas-rango?desde=2026-11-25&hasta=2026-11-27 - lecturas crudas de los dias
     * pedidos (ambos incluidos). Solo existen los ultimos dias de retencion (y las que originaron alertas).
     * Devuelve como maximo 2000, desde la mas antigua.
     */
    @GetMapping("/sensores/{id}/lecturas-rango")
    public ResponseEntity<List<LecturaHistorialResponse>> lecturasRango(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        validar(id, desde, hasta);
        return ResponseEntity.ok(lecturaRepository
                .findBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByFechaHoraAsc(
                        id, desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay(), PageRequest.of(0, MAX_LECTURAS))
                .stream()
                .map(LecturaHistorialResponse::desde)
                .toList());
    }

    /** POST /api/admin/retencion/ejecutar - corre ahora el resumen + limpieza (solo Administrador). */
    @PostMapping("/admin/retencion/ejecutar")
    public ResponseEntity<ResultadoRetencion> ejecutarRetencion() {
        return ResponseEntity.ok(retencionService.ejecutar());
    }

    /** GET /api/admin/datos-ejemplo - cuantos resumenes de PRUEBA hay cargados. */
    @GetMapping("/admin/datos-ejemplo")
    public ResponseEntity<java.util.Map<String, Long>> contarEjemplos() {
        return ResponseEntity.ok(java.util.Map.of("resumenes", datosEjemploService.contar()));
    }

    /** POST /api/admin/datos-ejemplo - genera ~400 dias de resumenes de PRUEBA por sensor (solo Administrador). */
    @PostMapping("/admin/datos-ejemplo")
    public ResponseEntity<java.util.Map<String, Integer>> generarEjemplos() {
        return ResponseEntity.ok(java.util.Map.of("creados", datosEjemploService.generar()));
    }

    /** DELETE /api/admin/datos-ejemplo - borra todos los resumenes de PRUEBA; los datos reales no se tocan. */
    @DeleteMapping("/admin/datos-ejemplo")
    public ResponseEntity<java.util.Map<String, Integer>> borrarEjemplos() {
        return ResponseEntity.ok(java.util.Map.of("borrados", datosEjemploService.borrar()));
    }

    private void validar(Long id, LocalDate desde, LocalDate hasta) {
        if (!sensorRepository.existsById(id)) {
            throw new ApiException("No existe un sensor con id " + id, HttpStatus.NOT_FOUND);
        }
        if (hasta.isBefore(desde)) {
            throw new ApiException("La fecha 'hasta' no puede ser anterior a 'desde'.");
        }
        if (desde.plusDays(800).isBefore(hasta)) {
            throw new ApiException("El rango maximo es de 800 dias.");
        }
    }
}
