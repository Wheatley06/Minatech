package com.minatech.iot.equipo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Cambia SOLO la ubicacion de un equipo. tipo = "GEO" (latitud/longitud del mapa satelital) o
 * "PLANO" (posX/posY en % del plano). Con los valores en null la ubicacion se quita.
 */
public class UbicacionRequest {

    @NotBlank
    private String tipo;
    private Double latitud;
    private Double longitud;
    private Double posX;
    private Double posY;

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }
    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }
    public Double getPosX() { return posX; }
    public void setPosX(Double posX) { this.posX = posX; }
    public Double getPosY() { return posY; }
    public void setPosY(Double posY) { this.posY = posY; }
}
