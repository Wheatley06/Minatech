package com.minatech.iot.usuario.dto;

/** Cuerpo de PATCH /api/usuarios/{id}/activo. */
public class CambioActivoRequest {

    private boolean activo;

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
