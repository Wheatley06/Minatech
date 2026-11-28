package com.minatech.iot.usuario.dto;

import com.minatech.iot.domain.RolUsuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Cuerpo de POST /api/usuarios/invitaciones. */
public class InvitacionRequest {

    @NotBlank
    @Email
    private String email;

    @NotNull
    private RolUsuario rol;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public RolUsuario getRol() {
        return rol;
    }

    public void setRol(RolUsuario rol) {
        this.rol = rol;
    }
}
