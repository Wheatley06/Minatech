package com.minatech.iot.retencion;

import com.minatech.iot.domain.SensorMina;
import com.minatech.iot.repository.LecturaTelemetriaRepository;
import com.minatech.iot.repository.ResumenDiarioSensorRepository;
import com.minatech.iot.repository.SensorMinaRepository;
import com.minatech.iot.retencion.dto.ResultadoRetencion;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Politica de retencion de lecturas:
 *  1. Para cada sensor y cada dia CERRADO (anterior a hoy, hora de Lima) se genera el resumen diario.
 *  2. Solo para los dias que YA tienen resumen y son mas antiguos que {dias-retencion}, se borran las
 *     lecturas crudas (excepto las que originaron una alerta, que se conservan como dato clave).
 *  Si el resumen de un dia falla, ese dia NO se borra y se reintenta en la siguiente corrida.
 */
@Service
public class RetencionService {

    private static final Logger log = LoggerFactory.getLogger(RetencionService.class);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final SensorMinaRepository sensorRepository;
    private final LecturaTelemetriaRepository lecturaRepository;
    private final ResumenDiarioService resumenService;
    private final ResumenDiarioSensorRepository resumenRepository;
    private final int diasRetencion;
    private final AtomicBoolean enCurso = new AtomicBoolean(false);

    public RetencionService(SensorMinaRepository sensorRepository,
                            LecturaTelemetriaRepository lecturaRepository,
                            ResumenDiarioService resumenService,
                            ResumenDiarioSensorRepository resumenRepository,
                            @Value("${minatech.retencion.dias-lecturas-crudas:7}") int diasRetencion) {
        this.sensorRepository = sensorRepository;
        this.lecturaRepository = lecturaRepository;
        this.resumenService = resumenService;
        this.resumenRepository = resumenRepository;
        this.diasRetencion = Math.max(1, diasRetencion);
    }

    /** Corrida nocturna (02:10, hora de Lima). */
    @Scheduled(cron = "${minatech.retencion.cron:0 10 2 * * *}", zone = "America/Lima")
    public void corridaNocturna() {
        ejecutar();
    }

    /** Al arrancar, recupera lo que se haya quedado pendiente si el servidor estuvo apagado a las 02:10. */
    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        ejecutar();
    }

    public ResultadoRetencion ejecutar() {
        ResultadoRetencion resultado = new ResultadoRetencion();
        if (!enCurso.compareAndSet(false, true)) {
            resultado.registrarFallo("Ya hay una corrida en curso; se omite esta.");
            return resultado;
        }
        try {
            LocalDate hoy = LocalDate.now(LIMA);
            LocalDate primerDiaQueSeConserva = hoy.minusDays(diasRetencion);
            for (SensorMina sensor : sensorRepository.findAll()) {
                procesarSensor(sensor.getId(), hoy, primerDiaQueSeConserva, resultado);
            }
            log.info("Retencion: {} resumenes creados, {} lecturas crudas borradas, {} fallos.",
                    resultado.getResumenesCreados(), resultado.getLecturasBorradas(), resultado.getFallos().size());
        } catch (Exception ex) {
            log.error("Fallo inesperado en la corrida de retencion: {}", ex.getMessage(), ex);
            resultado.registrarFallo("Error inesperado: " + ex.getMessage());
        } finally {
            enCurso.set(false);
        }
        return resultado;
    }

    private void procesarSensor(Long sensorId, LocalDate hoy, LocalDate primerDiaQueSeConserva, ResultadoRetencion resultado) {
        var primera = lecturaRepository.findFirstBySensorMinaIdOrderByFechaHoraAsc(sensorId);
        if (primera.isEmpty()) {
            return;
        }
        LocalDate dia = primera.get().getFechaHora().toLocalDate();
        // Solo dias cerrados: el de hoy sigue recibiendo lecturas.
        for (; dia.isBefore(hoy); dia = dia.plusDays(1)) {
            try {
                boolean teniaResumen = resumenRepository.existsBySensorMinaIdAndFecha(sensorId, dia);
                boolean tieneResumen = resumenService.generarSiFalta(sensorId, dia);
                if (tieneResumen && !teniaResumen) {
                    resultado.sumarResumen();
                }
                // Borrar SOLO si el dia ya tiene resumen y quedo fuera de la ventana de retencion.
                if (tieneResumen && dia.isBefore(primerDiaQueSeConserva)) {
                    resultado.sumarBorradas(resumenService.borrarCrudas(sensorId, dia));
                }
            } catch (Exception ex) {
                String detalle = "sensor " + sensorId + ", dia " + dia + ": " + ex.getMessage();
                log.error("Retencion: no se pudo procesar {} (no se borra nada de ese dia).", detalle, ex);
                resultado.registrarFallo(detalle);
            }
        }
    }
}
