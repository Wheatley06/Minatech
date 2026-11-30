package com.minatech.iot.tabla;

import com.minatech.iot.common.ApiException;
import com.minatech.iot.domain.LecturaTelemetria;
import com.minatech.iot.domain.SensorMina;
import com.minatech.iot.repository.LecturaTelemetriaRepository;
import com.minatech.iot.repository.SensorMinaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Valores de los sensores de un equipo en formato ancho: id, fecha/hora y una columna por sensor
 * con su unidad (Vibracion 1 (mm/s), Gas 1 (%LEL), ...). Lo ven todos los roles autenticados.
 */
@RestController
@RequestMapping("/api")
public class LecturasTablaController {

    private static final int LIMITE_MAXIMO = 1000;

    private final SensorMinaRepository sensorRepository;
    private final LecturaTelemetriaRepository lecturaRepository;

    public LecturasTablaController(SensorMinaRepository sensorRepository,
                                   LecturaTelemetriaRepository lecturaRepository) {
        this.sensorRepository = sensorRepository;
        this.lecturaRepository = lecturaRepository;
    }

    @GetMapping("/lecturas-tabla")
    public TablaLecturasResponse tabla(
            @RequestParam Long equipoId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "200") int limite) {
        if (hasta.isBefore(desde)) {
            throw new ApiException("La fecha final no puede ser anterior a la inicial.", HttpStatus.BAD_REQUEST);
        }
        int tope = Math.max(1, Math.min(limite, LIMITE_MAXIMO));

        List<SensorMina> sensores = new ArrayList<>(sensorRepository.findByEquipoMecanicoId(equipoId));
        sensores.sort(Comparator.comparing(SensorMina::getId));
        if (sensores.isEmpty()) {
            return new TablaLecturasResponse(equipoId, List.of(), List.of(), false);
        }
        List<Long> ids = sensores.stream().map(SensorMina::getId).toList();

        // Se pide un poco mas de lo necesario (cada instante trae una lectura por sensor).
        List<LecturaTelemetria> lecturas = lecturaRepository.lecturasDeSensores(
                ids, desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay(),
                PageRequest.of(0, tope * ids.size() + ids.size()));

        Map<LocalDateTime, Map<Long, Double>> porInstante = new LinkedHashMap<>();
        Map<LocalDateTime, Long> idPorInstante = new LinkedHashMap<>();
        Map<Long, String> unidades = new LinkedHashMap<>();
        for (LecturaTelemetria l : lecturas) {
            LocalDateTime t = l.getFechaHora();
            porInstante.computeIfAbsent(t, k -> new LinkedHashMap<>()).put(l.getSensorMina().getId(), l.getValor());
            idPorInstante.merge(t, l.getId(), Long::min);
            if (l.getUnidadMedida() != null && !l.getUnidadMedida().isBlank()) {
                unidades.putIfAbsent(l.getSensorMina().getId(), l.getUnidadMedida());
            }
        }

        List<TablaLecturasResponse.Fila> filas = new ArrayList<>();
        for (Map.Entry<LocalDateTime, Map<Long, Double>> e : porInstante.entrySet()) {
            if (filas.size() >= tope) break;
            filas.add(new TablaLecturasResponse.Fila(idPorInstante.get(e.getKey()), e.getKey(), e.getValue()));
        }
        boolean truncado = porInstante.size() > filas.size() || lecturas.size() >= tope * ids.size() + ids.size();

        List<TablaLecturasResponse.Columna> columnas = new ArrayList<>();
        for (SensorMina s : sensores) {
            String unidad = unidades.getOrDefault(s.getId(), "");
            String etiqueta = unidad.isEmpty() ? s.getNombre() : s.getNombre() + " (" + unidad + ")";
            columnas.add(new TablaLecturasResponse.Columna(s.getId(), s.getClaveVariable(), etiqueta, unidad));
        }
        return new TablaLecturasResponse(equipoId, columnas, filas, truncado);
    }
}
