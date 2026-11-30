package com.minatech.iot.mantenimiento.dto;

import com.minatech.iot.domain.EstadoPlanMantenimiento;
import com.minatech.iot.domain.HistorialPlanMantenimiento;
import java.time.LocalDateTime;

public record HistorialPlanResponse(Long id, EstadoPlanMantenimiento estadoAnterior,
                                    EstadoPlanMantenimiento estadoNuevo, String comentario,
                                    String realizadoPor, LocalDateTime fecha) {

    public static HistorialPlanResponse desde(HistorialPlanMantenimiento h) {
        return new HistorialPlanResponse(h.getId(), h.getEstadoAnterior(), h.getEstadoNuevo(), h.getComentario(),
                h.getRealizadoPor(), h.getFecha());
    }
}
