package com.minatech.iot.sensor.dto;

/** Umbrales de alerta de un sensor. Cada uno es opcional (null = no usar ese umbral). */
public class UmbralesRequest {

    private Double umbralAdvertencia;
    private Double umbralCritico;
    private Double umbralMinimo;

    public Double getUmbralAdvertencia() { return umbralAdvertencia; }
    public void setUmbralAdvertencia(Double umbralAdvertencia) { this.umbralAdvertencia = umbralAdvertencia; }
    public Double getUmbralCritico() { return umbralCritico; }
    public void setUmbralCritico(Double umbralCritico) { this.umbralCritico = umbralCritico; }
    public Double getUmbralMinimo() { return umbralMinimo; }
    public void setUmbralMinimo(Double umbralMinimo) { this.umbralMinimo = umbralMinimo; }
}
