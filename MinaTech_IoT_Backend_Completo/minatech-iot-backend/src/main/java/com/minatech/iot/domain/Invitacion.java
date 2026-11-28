package com.minatech.iot.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Invitacion de un solo uso que el Administrador genera para que una
 * persona concreta (por correo) pueda registrarse con un rol determinado
 * (Minero/Operador o Jefe de Operaciones). El rol Administrador nunca se
 * otorga por invitacion.
 */
@Entity
@Table(name = "invitacion")
public class Invitacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String codigo;

    @Column(nullable = false, length = 150)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RolUsuario rol;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @Column(name = "fecha_expiracion", nullable = false)
    private LocalDateTime fechaExpiracion;

    @Column(nullable = false)
    private boolean usada = false;

    @Column(name = "fecha_uso")
    private LocalDateTime fechaUso;

    @Column(name = "creada_por", length = 150)
    private String creadaPor;

    public Invitacion() {
    }

    public Invitacion(String codigo, String email, RolUsuario rol, LocalDateTime fechaExpiracion, String creadaPor) {
        this.codigo = codigo;
        this.email = email;
        this.rol = rol;
        this.fechaExpiracion = fechaExpiracion;
        this.creadaPor = creadaPor;
    }

    public boolean estaVigente() {
        return !usada && LocalDateTime.now().isBefore(fechaExpiracion);
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getEmail() { return email; }
    public RolUsuario getRol() { return rol; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaExpiracion() { return fechaExpiracion; }
    public boolean isUsada() { return usada; }
    public LocalDateTime getFechaUso() { return fechaUso; }
    public String getCreadaPor() { return creadaPor; }

    public void marcarUsada() {
        this.usada = true;
        this.fechaUso = LocalDateTime.now();
    }
}
