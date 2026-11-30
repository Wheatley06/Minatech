package com.minatech.iot.mantenimiento.dto;

import com.minatech.iot.domain.EstadoPlanMantenimiento;
import jakarta.validation.constraints.NotNull;

public class CambioEstadoPlanRequest {

    @NotNull
    private EstadoPlanMantenimiento estado;

    private String comentario;

    public EstadoPlanMantenimiento getEstado() { return estado; }
    public void setEstado(EstadoPlanMantenimiento estado) { this.estado = estado; }
    public String getComentario() { return comentario; }
    public void setComentario(String comentario) { this.comentario = comentario; }
}
