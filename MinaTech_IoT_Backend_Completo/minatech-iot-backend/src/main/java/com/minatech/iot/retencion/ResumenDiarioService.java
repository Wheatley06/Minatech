package com.minatech.iot.retencion;

import com.minatech.iot.domain.AlertaRiesgo;
import com.minatech.iot.domain.LecturaTelemetria;
import com.minatech.iot.domain.NivelRiesgo;
import com.minatech.iot.domain.ResumenDiarioSensor;
import com.minatech.iot.domain.SensorMina;
import com.minatech.iot.repository.AlertaRiesgoRepository;
import com.minatech.iot.repository.LecturaTelemetriaRepository;
import com.minatech.iot.repository.ResumenDiarioSensorRepository;
import com.minatech.iot.repository.SensorMinaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones de UN dia de UN sensor, cada una en su propia transaccion:
 * calcular el resumen y borrar las lecturas crudas. Se mantienen separadas
 * para que un fallo en un dia no afecte a los demas (ver RetencionService).
 */
@Service
public class ResumenDiarioService {

    private final LecturaTelemetriaRepository lecturaRepository;
    private final AlertaRiesgoRepository alertaRepository;
    private final ResumenDiarioSensorRepository resumenRepository;
    private final SensorMinaRepository sensorRepository;

    public ResumenDiarioService(LecturaTelemetriaRepository lecturaRepository,
                                AlertaRiesgoRepository alertaRepository,
                                ResumenDiarioSensorRepository resumenRepository,
                                SensorMinaRepository sensorRepository) {
        this.lecturaRepository = lecturaRepository;
        this.alertaRepository = alertaRepository;
        this.resumenRepository = resumenRepository;
        this.sensorRepository = sensorRepository;
    }

    /**
     * Crea el resumen del dia si todavia no existe y hay lecturas.
     * @return true si despues de la llamada el dia tiene resumen (nuevo o ya existente);
     *         false si ese dia no tiene lecturas (no hay nada que resumir).
     */
    @Transactional
    public boolean generarSiFalta(Long sensorId, LocalDate dia) {
        var existente = resumenRepository.findBySensorMinaIdAndFecha(sensorId, dia);
        if (existente.isPresent() && !existente.get().isEjemplo()) {
            return true;
        }
        ResumenDiarioSensor r = construir(sensorId, dia);
        if (r == null) {
            return false; // sin lecturas reales ese dia (si hay un resumen de PRUEBA, se deja tal cual)
        }
        if (existente.isPresent()) {
            // Un resumen de PRUEBA nunca debe tapar un dia con datos reales: se descarta y se reemplaza.
            resumenRepository.delete(existente.get());
            resumenRepository.flush();
        }
        resumenRepository.save(r);
        return true;
    }

    /**
     * Calcula (sin guardar) el resumen de un dia a partir de las lecturas crudas.
     * Devuelve null si ese dia no tiene lecturas. Lo usan tambien los reportes
     * para incluir el dia de hoy, que aun no tiene resumen guardado.
     */
    @Transactional(readOnly = true)
    public ResumenDiarioSensor construir(Long sensorId, LocalDate dia) {
        LocalDateTime desde = dia.atStartOfDay();
        LocalDateTime hasta = dia.plusDays(1).atStartOfDay();

        List<Object[]> filas = lecturaRepository.estadisticasDelRango(sensorId, desde, hasta);
        Object[] f = filas.isEmpty() ? null : filas.get(0);
        long total = f == null || f[0] == null ? 0 : ((Number) f[0]).longValue();
        if (total == 0) {
            return null;
        }

        SensorMina sensor = sensorRepository.getReferenceById(sensorId);
        ResumenDiarioSensor r = new ResumenDiarioSensor();
        r.setSensorMina(sensor);
        r.setFecha(dia);
        r.setTotalLecturas(total);
        r.setSumaValores(numero(f[1]));
        r.setSumaCuadrados(numero(f[2]));
        r.setValorMinimo(f[3] == null ? null : ((Number) f[3]).doubleValue());
        r.setValorMaximo(f[4] == null ? null : ((Number) f[4]).doubleValue());
        r.setLecturasEnRiesgo(f[5] == null ? 0 : ((Number) f[5]).longValue());
        r.setPrimeraLectura((LocalDateTime) f[6]);
        r.setUltimaLectura((LocalDateTime) f[7]);

        lecturaRepository.findFirstBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByValorAsc(sensorId, desde, hasta)
                .ifPresent(l -> r.setFechaHoraMinimo(l.getFechaHora()));
        lecturaRepository.findFirstBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByValorDesc(sensorId, desde, hasta)
                .ifPresent(l -> r.setFechaHoraMaximo(l.getFechaHora()));
        lecturaRepository.findFirstBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByFechaHoraDesc(sensorId, desde, hasta)
                .map(LecturaTelemetria::getValor)
                .ifPresent(r::setUltimoValor);

        Double umbral = sensor.getUmbralCritico();
        r.setUmbralCritico(umbral);
        if (umbral != null) {
            r.setLecturasSobreUmbral(lecturaRepository.contarSobreUmbral(sensorId, desde, hasta, umbral));
        }

        List<AlertaRiesgo> alertas = alertaRepository
                .findByLecturaTelemetria_SensorMina_IdAndFechaGeneracionGreaterThanEqualAndFechaGeneracionLessThan(
                        sensorId, desde, hasta);
        r.setAlertasGeneradas(alertas.size());
        r.setAlertasAtendidas((int) alertas.stream().filter(AlertaRiesgo::isAtendida).count());
        NivelRiesgo maximo = null;
        for (AlertaRiesgo a : alertas) {
            switch (a.getNivelRiesgo()) {
                case BAJO -> r.setAlertasBajo(r.getAlertasBajo() + 1);
                case MEDIO -> r.setAlertasMedio(r.getAlertasMedio() + 1);
                case ALTO -> r.setAlertasAlto(r.getAlertasAlto() + 1);
                case CRITICO -> r.setAlertasCritico(r.getAlertasCritico() + 1);
            }
            if (maximo == null || a.getNivelRiesgo().ordinal() > maximo.ordinal()) {
                maximo = a.getNivelRiesgo();
            }
        }
        r.setNivelMaximoRiesgo(maximo);
        return r;
    }

    /** Borra las lecturas crudas del dia, salvo las que originaron una alerta. Devuelve cuantas borro. */
    @Transactional
    public int borrarCrudas(Long sensorId, LocalDate dia) {
        return lecturaRepository.borrarCrudasSinAlerta(sensorId, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());
    }

    private double numero(Object valor) {
        return valor == null ? 0.0 : ((Number) valor).doubleValue();
    }
}
