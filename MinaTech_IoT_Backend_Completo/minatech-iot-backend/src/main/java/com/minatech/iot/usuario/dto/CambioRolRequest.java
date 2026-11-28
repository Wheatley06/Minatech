package com.minatech.iot.usuario.dto;

import com.minatech.iot.domain.RolUsuario;
import jakarta.validation.constraints.NotNull;

/** Cuerpo de PATCH /api/usuarios/{id}/rol. */
public class CambioRolRequest {

    @NotNull
    private RolUsuario rol;

    public RolUsuario getRol() {
        return rol;
    }

    public void setRol(RolUsuario rol) {
        this.rol = rol;
    }
}
