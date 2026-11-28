package com.minatech.iot.historial;

import com.minatech.iot.domain.NivelRiesgo;
import com.minatech.iot.domain.ResumenDiarioSensor;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Resumen diario listo para mostrar (incluye promedio y desviacion calculados). */
public class ResumenDiarioResponse {

    private LocalDate fecha;
    private long totalLecturas;
    private Double promedio;
    private Double desviacion;
    private Double valorMinimo;
    private LocalDateTime fechaHoraMinimo;
    private Double valorMaximo;
    private LocalDateTime fechaHoraMaximo;
    private Double ultimoValor;
    private LocalDateTime primeraLectura;
    private LocalDateTime ultimaLectura;
    private long lecturasEnRiesgo;
    private long lecturasSobreUmbral;
    private Double umbralCritico;
    private int alertasGeneradas;
    private int alertasAtendidas;
    private NivelRiesgo nivelMaximoRiesgo;
    private boolean ejemplo;

    public static ResumenDiarioResponse desde(ResumenDiarioSensor r) {
        ResumenDiarioResponse d = new ResumenDiarioResponse();
        d.fecha = r.getFecha();
        d.totalLecturas = r.getTotalLecturas();
        if (r.getTotalLecturas() > 0) {
            double n = r.getTotalLecturas();
            double media = r.getSumaValores() / n;
            d.promedio = media;
            d.desviacion = Math.sqrt(Math.max(0.0, r.getSumaCuadrados() / n - media * media));
        }
        d.valorMinimo = r.getValorMinimo();
        d.fechaHoraMinimo = r.getFechaHoraMinimo();
        d.valorMaximo = r.getValorMaximo();
        d.fechaHoraMaximo = r.getFechaHoraMaximo();
        d.ultimoValor = r.getUltimoValor();
        d.primeraLectura = r.getPrimeraLectura();
        d.ultimaLectura = r.getUltimaLectura();
        d.lecturasEnRiesgo = r.getLecturasEnRiesgo();
        d.lecturasSobreUmbral = r.getLecturasSobreUmbral();
        d.umbralCritico = r.getUmbralCritico();
        d.alertasGeneradas = r.getAlertasGeneradas();
        d.alertasAtendidas = r.getAlertasAtendidas();
        d.nivelMaximoRiesgo = r.getNivelMaximoRiesgo();
        d.ejemplo = r.isEjemplo();
        return d;
    }

    public LocalDate getFecha() { return fecha; }
    public long getTotalLecturas() { return totalLecturas; }
    public Double getPromedio() { return promedio; }
    public Double getDesviacion() { return desviacion; }
    public Double getValorMinimo() { return valorMinimo; }
    public LocalDateTime getFechaHoraMinimo() { return fechaHoraMinimo; }
    public Double getValorMaximo() { return valorMaximo; }
    public LocalDateTime getFechaHoraMaximo() { return fechaHoraMaximo; }
    public Double getUltimoValor() { return ultimoValor; }
    public LocalDateTime getPrimeraLectura() { return primeraLectura; }
    public LocalDateTime getUltimaLectura() { return ultimaLectura; }
    public long getLecturasEnRiesgo() { return lecturasEnRiesgo; }
    public long getLecturasSobreUmbral() { return lecturasSobreUmbral; }
    public Double getUmbralCritico() { return umbralCritico; }
    public int getAlertasGeneradas() { return alertasGeneradas; }
    public int getAlertasAtendidas() { return alertasAtendidas; }
    public NivelRiesgo getNivelMaximoRiesgo() { return nivelMaximoRiesgo; }
    public boolean isEjemplo() { return ejemplo; }
}
