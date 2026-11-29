package com.minatech.iot.tabla;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Tabla ancha: una fila por instante de lectura y una columna por sensor (con su unidad). */
public record TablaLecturasResponse(Long equipoId, List<Columna> columnas, List<Fila> filas, boolean truncado) {

    public record Columna(Long sensorId, String claveVariable, String etiqueta, String unidad) {}

    /** valores: sensorId -> valor (puede faltar si ese sensor no reporto en ese instante). */
    public record Fila(Long id, LocalDateTime fechaHora, Map<Long, Double> valores) {}
}
