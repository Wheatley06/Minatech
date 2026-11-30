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

/** Una fila por cada cambio de estado de un plan de mantenimiento (quien, cuando y con que comentario). */
@Entity
@Table(name = "historial_plan_mantenimiento")
public class HistorialPlanMantenimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    /** null en el registro inicial (cuando se programa el plan). */
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_anterior", length = 20)
    private EstadoPlanMantenimiento estadoAnterior;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_nuevo", nullable = false, length = 20)
    private EstadoPlanMantenimiento estadoNuevo;

    @Column(length = 255)
    private String comentario;

    @Column(name = "realizado_por", length = 200)
    private String realizadoPor;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    public HistorialPlanMantenimiento() {
    }

    public HistorialPlanMantenimiento(Long planId, EstadoPlanMantenimiento estadoAnterior,
                                      EstadoPlanMantenimiento estadoNuevo, String comentario, String realizadoPor) {
        this.planId = planId;
        this.estadoAnterior = estadoAnterior;
        this.estadoNuevo = estadoNuevo;
        this.comentario = comentario;
        this.realizadoPor = realizadoPor;
    }

    public Long getId() { return id; }
    public Long getPlanId() { return planId; }
    public EstadoPlanMantenimiento getEstadoAnterior() { return estadoAnterior; }
    public EstadoPlanMantenimiento getEstadoNuevo() { return estadoNuevo; }
    public String getComentario() { return comentario; }
    public String getRealizadoPor() { return realizadoPor; }
    public LocalDateTime getFecha() { return fecha; }
}
