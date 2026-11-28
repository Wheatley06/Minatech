package com.minatech.iot.usuario.dto;

import com.minatech.iot.domain.Invitacion;
import com.minatech.iot.domain.RolUsuario;
import java.time.LocalDateTime;

public class InvitacionResponse {

    private Long id;
    private String codigo;
    private String email;
    private RolUsuario rol;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaExpiracion;
    private boolean usada;
    private boolean vigente;
    private String creadaPor;

    public static InvitacionResponse desde(Invitacion i) {
        InvitacionResponse r = new InvitacionResponse();
        r.id = i.getId();
        r.codigo = i.getCodigo();
        r.email = i.getEmail();
        r.rol = i.getRol();
        r.fechaCreacion = i.getFechaCreacion();
        r.fechaExpiracion = i.getFechaExpiracion();
        r.usada = i.isUsada();
        r.vigente = i.estaVigente();
        r.creadaPor = i.getCreadaPor();
        return r;
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getEmail() { return email; }
    public RolUsuario getRol() { return rol; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaExpiracion() { return fechaExpiracion; }
    public boolean isUsada() { return usada; }
    public boolean isVigente() { return vigente; }
    public String getCreadaPor() { return creadaPor; }
}
