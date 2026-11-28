package com.minatech.iot.reporte;

import com.minatech.iot.domain.NivelRiesgo;
import com.minatech.iot.domain.ResumenDiarioSensor;
import com.minatech.iot.domain.SensorMina;
import com.minatech.iot.repository.ResumenDiarioSensorRepository;
import com.minatech.iot.repository.SensorMinaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Genera resumenes diarios de PRUEBA (marcados con ejemplo = true) para poder ver los reportes
 * mensual / semestral / anual llenos en una demostracion. Solo toca la tabla de resumenes: no
 * crea lecturas ni alertas falsas, y nunca pisa un dia que ya tenga datos reales. Se pueden
 * borrar todos de una vez sin afectar nada real.
 */
@Service
public class DatosEjemploService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final int DIAS_ATRAS = 400;

    private final SensorMinaRepository sensorRepository;
    private final ResumenDiarioSensorRepository resumenRepository;
    private final int diasRetencion;

    public DatosEjemploService(SensorMinaRepository sensorRepository,
                               ResumenDiarioSensorRepository resumenRepository,
                               @Value("${minatech.retencion.dias-lecturas-crudas:7}") int diasRetencion) {
        this.sensorRepository = sensorRepository;
        this.resumenRepository = resumenRepository;
        this.diasRetencion = Math.max(1, diasRetencion);
    }

    /** Crea ~400 dias de resumenes de prueba por sensor, hasta antes de la ventana de lecturas crudas. Devuelve cuantos creo. */
    @Transactional
    public int generar() {
        LocalDate hoy = LocalDate.now(LIMA);
        LocalDate ultimo = hoy.minusDays(diasRetencion + 2L); // los dias recientes son (o seran) datos reales
        LocalDate primero = ultimo.minusDays(DIAS_ATRAS - 1L);
        int creados = 0;

        for (SensorMina sensor : sensorRepository.findAll()) {
            Random azar = new Random(1000L + sensor.getId());
            double[] perfil = perfil(sensor);
            double base = perfil[0];
            double dispersion = perfil[1];
            List<ResumenDiarioSensor> lote = new ArrayList<>();

            for (LocalDate dia = primero; !dia.isAfter(ultimo); dia = dia.plusDays(1)) {
                if (resumenRepository.existsBySensorMinaIdAndFecha(sensor.getId(), dia)) {
                    continue;
                }
                if (azar.nextInt(100) < 3) {
                    continue; // algunos dias sin datos (mantenimiento, corte de senal)
                }
                lote.add(construir(sensor, dia, azar, base, dispersion, primero, ultimo));
            }
            resumenRepository.saveAll(lote);
            creados += lote.size();
        }
        return creados;
    }

    @Transactional
    public int borrar() {
        return resumenRepository.borrarEjemplos();
    }

    public long contar() {
        return resumenRepository.countByEjemploTrue();
    }

    private ResumenDiarioSensor construir(SensorMina sensor, LocalDate dia, Random azar,
                                          double base, double dispersion, LocalDate primero, LocalDate ultimo) {
        long total = 70000 + azar.nextInt(16000);
        // Tendencia lenta al alza + ciclo semanal suave + ruido: da curvas con forma en los reportes.
        double avance = (dia.toEpochDay() - primero.toEpochDay()) / (double) Math.max(1, ultimo.toEpochDay() - primero.toEpochDay());
        double ciclo = Math.sin(dia.getDayOfWeek().getValue() / 7.0 * 2 * Math.PI) * 0.03;
        double media = base * (1 + 0.12 * avance + ciclo + azar.nextGaussian() * 0.02);
        double sd = dispersion * (0.8 + azar.nextDouble() * 0.5);

        // Dias "malos": mas riesgo y alertas (aprox. 1 de cada 9).
        boolean diaMalo = azar.nextInt(9) == 0;
        if (diaMalo) {
            media *= 1.12;
            sd *= 1.5;
        }

        ResumenDiarioSensor r = new ResumenDiarioSensor();
        r.setSensorMina(sensor);
        r.setFecha(dia);
        r.setEjemplo(true);
        r.setTotalLecturas(total);
        r.setSumaValores(media * total);
        r.setSumaCuadrados(total * (media * media + sd * sd));
        r.setValorMinimo(round(media - (3.0 + azar.nextDouble()) * sd));
        r.setValorMaximo(round(media + (3.0 + azar.nextDouble()) * sd));
        r.setFechaHoraMinimo(horaAlAzar(dia, azar));
        r.setFechaHoraMaximo(horaAlAzar(dia, azar));
        r.setUltimoValor(round(media + azar.nextGaussian() * sd));
        r.setPrimeraLectura(dia.atTime(0, 0, azar.nextInt(30)));
        r.setUltimaLectura(dia.atTime(23, 59, 30 + azar.nextInt(29)));

        double fracRiesgo = diaMalo ? 0.02 + azar.nextDouble() * 0.05 : azar.nextDouble() * 0.006;
        r.setLecturasEnRiesgo((long) (total * fracRiesgo));
        Double umbral = sensor.getUmbralCritico();
        r.setUmbralCritico(umbral);
        if (umbral != null) {
            r.setLecturasSobreUmbral((long) (r.getLecturasEnRiesgo() * (0.3 + azar.nextDouble() * 0.4)));
        }

        int alertas = diaMalo ? 2 + azar.nextInt(5) : (azar.nextInt(100) < 18 ? 1 : 0);
        int bajo = 0, medio = 0, alto = 0, critico = 0;
        NivelRiesgo maximo = null;
        for (int i = 0; i < alertas; i++) {
            int x = azar.nextInt(100);
            NivelRiesgo n = diaMalo
                    ? (x < 25 ? NivelRiesgo.MEDIO : x < 65 ? NivelRiesgo.ALTO : NivelRiesgo.CRITICO)
                    : (x < 55 ? NivelRiesgo.BAJO : x < 90 ? NivelRiesgo.MEDIO : NivelRiesgo.ALTO);
            switch (n) {
                case BAJO -> bajo++;
                case MEDIO -> medio++;
                case ALTO -> alto++;
                case CRITICO -> critico++;
            }
            if (maximo == null || n.ordinal() > maximo.ordinal()) {
                maximo = n;
            }
        }
        r.setAlertasGeneradas(alertas);
        r.setAlertasBajo(bajo);
        r.setAlertasMedio(medio);
        r.setAlertasAlto(alto);
        r.setAlertasCritico(critico);
        r.setAlertasAtendidas((int) Math.round(alertas * (0.8 + azar.nextDouble() * 0.2)));
        r.setNivelMaximoRiesgo(maximo);
        return r;
    }

    /** {media tipica, dispersion tipica} segun el tipo de sensor. Si tiene umbral critico, la media queda ~65% de el. */
    private double[] perfil(SensorMina sensor) {
        double base;
        double disp;
        switch (sensor.getTipoSensor()) {
            case VIBRACION -> { base = 4.5; disp = 0.7; }
            case GAS -> { base = 12.0; disp = 2.0; }
            case PRESION -> { base = 95.0; disp = 6.0; }
            default -> { base = 62.0; disp = 3.5; }
        }
        if (sensor.getUmbralCritico() != null && sensor.getUmbralCritico() > 0) {
            double factor = sensor.getUmbralCritico() * 0.65 / base;
            base *= factor;
            disp *= factor;
        }
        return new double[] {base, disp};
    }

    private LocalDateTime horaAlAzar(LocalDate dia, Random azar) {
        return dia.atTime(LocalTime.ofSecondOfDay(azar.nextInt(86400)));
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
