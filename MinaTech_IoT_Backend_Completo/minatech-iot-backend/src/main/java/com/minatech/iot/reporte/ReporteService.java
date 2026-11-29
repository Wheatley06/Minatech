package com.minatech.iot.reporte;

import com.minatech.iot.common.ApiException;
import com.minatech.iot.domain.PlanMantenimiento;
import com.minatech.iot.domain.ResumenDiarioSensor;
import com.minatech.iot.domain.SensorMina;
import com.minatech.iot.domain.TipoMantenimiento;
import com.minatech.iot.domain.NivelRiesgo;
import com.minatech.iot.repository.EquipoMecanicoRepository;
import com.minatech.iot.repository.LecturaTelemetriaRepository;
import org.springframework.data.domain.PageRequest;
import com.minatech.iot.repository.PlanMantenimientoRepository;
import com.minatech.iot.repository.ResumenDiarioSensorRepository;
import com.minatech.iot.repository.SensorMinaRepository;
import com.minatech.iot.reporte.ReporteResponse.FilaSensor;
import com.minatech.iot.reporte.ReporteResponse.Punto;
import com.minatech.iot.reporte.ReporteResponse.Totales;
import com.minatech.iot.retencion.ResumenDiarioService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reportes mensual / semestral / anual. Se arman combinando los resumenes diarios (que se
 * guardan para siempre); los dias recientes que aun no tienen resumen guardado (hoy y los
 * ultimos dias antes de la corrida nocturna) se calculan al vuelo desde las lecturas crudas.
 * Los promedios y desviaciones se calculan con sumas y cantidades, no promediando promedios.
 */
@Service
public class ReporteService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final Locale ES = Locale.forLanguageTag("es-PE");

    private final SensorMinaRepository sensorRepository;
    private final EquipoMecanicoRepository equipoRepository;
    private final ResumenDiarioSensorRepository resumenRepository;
    private final ResumenDiarioService resumenService;
    private final PlanMantenimientoRepository planRepository;
    private final LecturaTelemetriaRepository lecturaRepository;
    private final int diasRetencion;

    public ReporteService(SensorMinaRepository sensorRepository,
                          EquipoMecanicoRepository equipoRepository,
                          ResumenDiarioSensorRepository resumenRepository,
                          ResumenDiarioService resumenService,
                          PlanMantenimientoRepository planRepository,
                          LecturaTelemetriaRepository lecturaRepository,
                          @Value("${minatech.retencion.dias-lecturas-crudas:7}") int diasRetencion) {
        this.sensorRepository = sensorRepository;
        this.equipoRepository = equipoRepository;
        this.resumenRepository = resumenRepository;
        this.resumenService = resumenService;
        this.planRepository = planRepository;
        this.lecturaRepository = lecturaRepository;
        this.diasRetencion = Math.max(1, diasRetencion);
    }

    /** Acumulador: suma resumenes diarios y de ahi salen promedio, desviacion, min y max reales del periodo. */
    private static class Acum {
        long lecturas;
        double suma;
        double sumaCuad;
        Double min;
        LocalDateTime fMin;
        Double max;
        LocalDateTime fMax;
        long riesgo;
        long sobre;
        int alertas, atendidas, bajo, medio, alto, critico;
        int dias;
        boolean ejemplo;
        final Set<LocalDate> diasCriticos = new HashSet<>();

        void sumar(ResumenDiarioSensor r) {
            lecturas += r.getTotalLecturas();
            suma += r.getSumaValores();
            sumaCuad += r.getSumaCuadrados();
            if (r.getValorMinimo() != null && (min == null || r.getValorMinimo() < min)) {
                min = r.getValorMinimo();
                fMin = r.getFechaHoraMinimo();
            }
            if (r.getValorMaximo() != null && (max == null || r.getValorMaximo() > max)) {
                max = r.getValorMaximo();
                fMax = r.getFechaHoraMaximo();
            }
            riesgo += r.getLecturasEnRiesgo();
            sobre += r.getLecturasSobreUmbral();
            alertas += r.getAlertasGeneradas();
            atendidas += r.getAlertasAtendidas();
            bajo += r.getAlertasBajo();
            medio += r.getAlertasMedio();
            alto += r.getAlertasAlto();
            critico += r.getAlertasCritico();
            dias++;
            if (r.isEjemplo()) {
                ejemplo = true;
            }
            if (r.getNivelMaximoRiesgo() == NivelRiesgo.CRITICO) {
                diasCriticos.add(r.getFecha());
            }
        }

        Double promedio() {
            return lecturas > 0 ? suma / lecturas : null;
        }

        Double desviacion() {
            if (lecturas == 0) {
                return null;
            }
            double media = suma / lecturas;
            return Math.sqrt(Math.max(0.0, sumaCuad / lecturas - media * media));
        }
    }

    private record Rango(LocalDate desde, LocalDate hasta, String etiqueta) {
    }

    @Transactional(readOnly = true)
    public ReporteResponse generar(String tipo, int anio, int periodo, Long equipoId, Long sensorId) {
        String t = tipo == null ? "" : tipo.toUpperCase(Locale.ROOT);
        Rango actual = rango(t, anio, periodo);
        Rango previo = rangoAnterior(t, anio, periodo);

        List<SensorMina> sensores = sensoresDelAmbito(equipoId, sensorId);

        ReporteResponse rep = new ReporteResponse();
        rep.tipo = t;
        rep.anio = anio;
        rep.periodo = periodo;
        rep.desde = actual.desde();
        rep.hasta = actual.hasta();
        rep.etiquetaPeriodo = actual.etiqueta();
        rep.etiquetaAnterior = previo.etiqueta();
        rep.granularidad = switch (t) {
            case "MENSUAL" -> "DIA";
            case "SEMESTRAL" -> "SEMANA";
            default -> "MES";
        };
        rep.sensorUnico = sensores.size() == 1 && sensorId != null;
        rep.ambito = sensorId != null
                ? "Sensor: " + sensores.get(0).getNombre() + " (" + sensores.get(0).getEquipoMecanico().getNombre() + ")"
                : equipoId != null
                        ? "Equipo: " + equipoRepository.findById(equipoId).map(e -> e.getNombre()).orElse("#" + equipoId)
                        : "Todos los equipos";

        // ---- periodo actual ----
        Acum total = new Acum();
        TreeMap<LocalDate, Acum> serie = new TreeMap<>();
        List<FilaSensor> filas = new ArrayList<>();
        String topSensor = null;
        int topAlertas = 0;

        // Para la tabla "Valores por sensor": por cada sensor, sus acumulados por dia / semana / mes.
        List<SensorMina> ordenados = new ArrayList<>(sensores);
        ordenados.sort(java.util.Comparator
                .comparing((SensorMina s) -> s.getEquipoMecanico().getId())
                .thenComparing(SensorMina::getNombre));
        java.util.Map<Long, TreeMap<LocalDate, Acum>> porSensorYCubeta = new java.util.HashMap<>();

        for (SensorMina sensor : sensores) {
            Acum delSensor = new Acum();
            TreeMap<LocalDate, Acum> cubetasDelSensor = new TreeMap<>();
            porSensorYCubeta.put(sensor.getId(), cubetasDelSensor);
            for (ResumenDiarioSensor r : resumenes(sensor.getId(), actual.desde(), actual.hasta())) {
                delSensor.sumar(r);
                total.sumar(r);
                LocalDate clave = cubeta(rep.granularidad, r.getFecha());
                serie.computeIfAbsent(clave, k -> new Acum()).sumar(r);
                cubetasDelSensor.computeIfAbsent(clave, k -> new Acum()).sumar(r);
            }
            if (delSensor.alertas > topAlertas) {
                topAlertas = delSensor.alertas;
                topSensor = sensor.getNombre() + " (" + sensor.getEquipoMecanico().getNombre() + ")";
            }
            filas.add(fila(sensor, delSensor));
        }
        rep.incluyeDatosEjemplo = total.ejemplo;
        rep.totales = totales(total, topSensor, topAlertas);
        rep.porSensor = filas;
        rep.alertasPorNivel.put("BAJO", total.bajo);
        rep.alertasPorNivel.put("MEDIO", total.medio);
        rep.alertasPorNivel.put("ALTO", total.alto);
        rep.alertasPorNivel.put("CRITICO", total.critico);
        serie.forEach((fecha, a) -> rep.serie.add(punto(fecha, a)));

        // Tabla "Valores por sensor": una columna por sensor (con su unidad) y una fila por periodo.
        for (SensorMina s : ordenados) {
            ReporteResponse.ColumnaSensor col = new ReporteResponse.ColumnaSensor();
            col.sensorId = s.getId();
            col.nombre = s.getNombre();
            col.equipoNombre = s.getEquipoMecanico().getNombre();
            col.unidad = lecturaRepository.findBySensorMinaIdOrderByFechaHoraDesc(s.getId(), PageRequest.of(0, 1))
                    .stream().findFirst().map(l -> l.getUnidadMedida()).orElse("");
            rep.columnasSensores.add(col);
        }
        for (LocalDate fecha : serie.keySet()) {
            ReporteResponse.FilaValores fv = new ReporteResponse.FilaValores();
            fv.fecha = fecha;
            for (SensorMina s : ordenados) {
                Acum a = porSensorYCubeta.get(s.getId()).get(fecha);
                fv.promedio.add(a == null ? null : a.promedio());
                fv.minimo.add(a == null ? null : a.min);
                fv.maximo.add(a == null ? null : a.max);
            }
            rep.filasValores.add(fv);
        }

        // ---- periodo anterior (solo totales, para comparar) ----
        Acum totalPrevio = new Acum();
        String topPrev = null;
        int topPrevAl = 0;
        for (SensorMina sensor : sensores) {
            Acum delSensor = new Acum();
            for (ResumenDiarioSensor r : resumenes(sensor.getId(), previo.desde(), previo.hasta())) {
                delSensor.sumar(r);
                totalPrevio.sumar(r);
            }
            if (delSensor.alertas > topPrevAl) {
                topPrevAl = delSensor.alertas;
                topPrev = sensor.getNombre();
            }
        }
        rep.anterior = totales(totalPrevio, topPrev, topPrevAl);
        if (totalPrevio.ejemplo) {
            rep.incluyeDatosEjemplo = true;
        }

        rep.mantenimiento = mantenimiento(actual, equipoId, sensorId, sensores);
        return rep;
    }

    // ------------------------------------------------------------------ helpers

    private Rango rango(String tipo, int anio, int periodo) {
        try {
            switch (tipo) {
                case "MENSUAL": {
                    LocalDate d = LocalDate.of(anio, periodo, 1);
                    String mes = Month.of(periodo).getDisplayName(TextStyle.FULL, ES);
                    return new Rango(d, d.plusMonths(1).minusDays(1), capitalizar(mes) + " " + anio);
                }
                case "SEMESTRAL": {
                    if (periodo != 1 && periodo != 2) {
                        throw new IllegalArgumentException();
                    }
                    LocalDate d = LocalDate.of(anio, periodo == 1 ? 1 : 7, 1);
                    return new Rango(d, d.plusMonths(6).minusDays(1), (periodo == 1 ? "Primer" : "Segundo") + " semestre " + anio);
                }
                case "ANUAL": {
                    LocalDate d = LocalDate.of(anio, 1, 1);
                    return new Rango(d, LocalDate.of(anio, 12, 31), "Año " + anio);
                }
                default:
                    throw new ApiException("Tipo de reporte no válido. Usa MENSUAL, SEMESTRAL o ANUAL.");
            }
        } catch (java.time.DateTimeException | IllegalArgumentException ex) {
            throw new ApiException("El periodo indicado no es válido para un reporte " + tipo.toLowerCase(ES) + ".");
        }
    }

    private Rango rangoAnterior(String tipo, int anio, int periodo) {
        return switch (tipo) {
            case "MENSUAL" -> periodo == 1 ? rango(tipo, anio - 1, 12) : rango(tipo, anio, periodo - 1);
            case "SEMESTRAL" -> periodo == 1 ? rango(tipo, anio - 1, 2) : rango(tipo, anio, 1);
            default -> rango(tipo, anio - 1, 1);
        };
    }

    private List<SensorMina> sensoresDelAmbito(Long equipoId, Long sensorId) {
        if (sensorId != null) {
            SensorMina s = sensorRepository.findById(sensorId)
                    .orElseThrow(() -> new ApiException("No existe un sensor con id " + sensorId, HttpStatus.NOT_FOUND));
            return List.of(s);
        }
        if (equipoId != null) {
            if (!equipoRepository.existsById(equipoId)) {
                throw new ApiException("No existe un equipo con id " + equipoId, HttpStatus.NOT_FOUND);
            }
            return sensorRepository.findByEquipoMecanicoId(equipoId);
        }
        return sensorRepository.findAll();
    }

    /** Resumenes guardados del rango + los dias recientes sin resumen (hoy, etc.) calculados desde las lecturas. */
    private List<ResumenDiarioSensor> resumenes(Long sensorId, LocalDate desde, LocalDate hasta) {
        List<ResumenDiarioSensor> lista = new ArrayList<>(
                resumenRepository.findBySensorMinaIdAndFechaBetweenOrderByFechaAsc(sensorId, desde, hasta));
        Set<LocalDate> yaTiene = new HashSet<>();
        lista.forEach(r -> yaTiene.add(r.getFecha()));

        LocalDate hoy = LocalDate.now(LIMA);
        LocalDate primerDiaCrudo = hoy.minusDays(diasRetencion + 1L);
        LocalDate ini = desde.isAfter(primerDiaCrudo) ? desde : primerDiaCrudo;
        LocalDate fin = hasta.isAfter(hoy) ? hoy : hasta;
        for (LocalDate d = ini; !d.isAfter(fin); d = d.plusDays(1)) {
            if (!yaTiene.contains(d)) {
                ResumenDiarioSensor r = resumenService.construir(sensorId, d);
                if (r != null) {
                    lista.add(r);
                }
            }
        }
        return lista;
    }

    private LocalDate cubeta(String granularidad, LocalDate fecha) {
        return switch (granularidad) {
            case "DIA" -> fecha;
            case "SEMANA" -> fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            default -> fecha.withDayOfMonth(1);
        };
    }

    private Totales totales(Acum a, String topSensor, int topAlertas) {
        Totales t = new Totales();
        t.totalLecturas = a.lecturas;
        t.alertasGeneradas = a.alertas;
        t.alertasAtendidas = a.atendidas;
        t.lecturasEnRiesgo = a.riesgo;
        t.lecturasSobreUmbral = a.sobre;
        t.diasConAlertaCritica = a.diasCriticos.size();
        t.diasConDatos = a.dias;
        t.sensorConMasAlertas = topSensor;
        t.alertasDelSensorConMasAlertas = topAlertas;
        return t;
    }

    private Punto punto(LocalDate fecha, Acum a) {
        Punto p = new Punto();
        p.fecha = fecha;
        p.lecturas = a.lecturas;
        p.promedio = a.promedio();
        p.minimo = a.min;
        p.maximo = a.max;
        p.alertas = a.alertas;
        p.alertasBajo = a.bajo;
        p.alertasMedio = a.medio;
        p.alertasAlto = a.alto;
        p.alertasCritico = a.critico;
        p.lecturasEnRiesgo = a.riesgo;
        return p;
    }

    private FilaSensor fila(SensorMina s, Acum a) {
        FilaSensor f = new FilaSensor();
        f.sensorId = s.getId();
        f.sensorNombre = s.getNombre();
        f.equipoNombre = s.getEquipoMecanico().getNombre();
        f.tipoSensor = s.getTipoSensor().name();
        f.lecturas = a.lecturas;
        f.promedio = a.promedio();
        f.desviacion = a.desviacion();
        f.minimo = a.min;
        f.fechaMinimo = a.fMin;
        f.maximo = a.max;
        f.fechaMaximo = a.fMax;
        f.lecturasEnRiesgo = a.riesgo;
        f.lecturasSobreUmbral = a.sobre;
        f.alertas = a.alertas;
        f.alertasAtendidas = a.atendidas;
        f.diasConDatos = a.dias;
        return f;
    }

    private ReporteResponse.Mantenimiento mantenimiento(Rango r, Long equipoId, Long sensorId, List<SensorMina> sensores) {
        Long equipoFiltro = equipoId;
        if (sensorId != null && !sensores.isEmpty()) {
            equipoFiltro = sensores.get(0).getEquipoMecanico().getId();
        }
        ReporteResponse.Mantenimiento m = new ReporteResponse.Mantenimiento();
        for (PlanMantenimiento p : planRepository.findAll()) {
            LocalDate f = p.getFechaProgramada();
            if (f == null || f.isBefore(r.desde()) || f.isAfter(r.hasta())) {
                continue;
            }
            if (equipoFiltro != null && (p.getEquipoMecanico() == null || !equipoFiltro.equals(p.getEquipoMecanico().getId()))) {
                continue;
            }
            m.total++;
            if (p.getTipoMantenimiento() == TipoMantenimiento.PREVENTIVO) {
                m.preventivos++;
            } else {
                m.correctivos++;
            }
            switch (p.getEstado()) {
                case PROGRAMADO -> m.programados++;
                case EN_PROCESO -> m.enProceso++;
                case COMPLETADO -> m.completados++;
                default -> m.cancelados++;
            }
        }
        return m;
    }

    private String capitalizar(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(ES) + s.substring(1);
    }
}
