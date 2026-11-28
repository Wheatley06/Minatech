package com.minatech.iot.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Resumen de un dia (hora de Lima) de un sensor. Se conserva para siempre,
 * aunque las lecturas crudas de ese dia se borren a los 7 dias. Guarda sumas
 * y cantidades (no solo promedios) para poder calcular promedios y
 * desviaciones de periodos largos (mes, semestre, ano) combinando dias.
 */
@Entity
@Table(name = "resumen_diario_sensor",
        uniqueConstraints = @UniqueConstraint(name = "uk_resumen_sensor_fecha", columnNames = {"sensor_mina_id", "fecha"}))
public class ResumenDiarioSensor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sensor_mina_id", nullable = false)
    private SensorMina sensorMina;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "total_lecturas", nullable = false)
    private long totalLecturas;

    @Column(name = "suma_valores", nullable = false)
    private double sumaValores;

    @Column(name = "suma_cuadrados", nullable = false)
    private double sumaCuadrados;

    @Column(name = "valor_minimo")
    private Double valorMinimo;

    @Column(name = "fecha_hora_minimo")
    private LocalDateTime fechaHoraMinimo;

    @Column(name = "valor_maximo")
    private Double valorMaximo;

    @Column(name = "fecha_hora_maximo")
    private LocalDateTime fechaHoraMaximo;

    @Column(name = "ultimo_valor")
    private Double ultimoValor;

    @Column(name = "primera_lectura")
    private LocalDateTime primeraLectura;

    @Column(name = "ultima_lectura")
    private LocalDateTime ultimaLectura;

    /** Lecturas cuyo estado no fue NORMAL. */
    @Column(name = "lecturas_en_riesgo", nullable = false)
    private long lecturasEnRiesgo;

    /** Lecturas por encima del umbral critico del sensor (0 si el sensor no tiene umbral). */
    @Column(name = "lecturas_sobre_umbral", nullable = false)
    private long lecturasSobreUmbral;

    @Column(name = "umbral_critico")
    private Double umbralCritico;

    @Column(name = "alertas_generadas", nullable = false)
    private int alertasGeneradas;

    @Column(name = "alertas_atendidas", nullable = false)
    private int alertasAtendidas;

    /** Nivel mas alto de las alertas del dia (BAJO..CRITICO), o null si no hubo alertas. */
    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_maximo_riesgo", length = 20)
    private NivelRiesgo nivelMaximoRiesgo;

    /** Alertas del dia por nivel (suman alertasGeneradas); permiten los reportes por nivel. */
    @Column(name = "alertas_bajo", nullable = false, columnDefinition = "int default 0")
    private int alertasBajo;

    @Column(name = "alertas_medio", nullable = false, columnDefinition = "int default 0")
    private int alertasMedio;

    @Column(name = "alertas_alto", nullable = false, columnDefinition = "int default 0")
    private int alertasAlto;

    @Column(name = "alertas_critico", nullable = false, columnDefinition = "int default 0")
    private int alertasCritico;

    /** true = dato de PRUEBA generado por el Administrador para demostraciones; nunca es un dato real. */
    @Column(name = "ejemplo", nullable = false, columnDefinition = "boolean default false")
    private boolean ejemplo;

    @Column(name = "fecha_calculo", nullable = false)
    private LocalDateTime fechaCalculo = LocalDateTime.now();

    public ResumenDiarioSensor() {
    }

    public Long getId() { return id; }
    public SensorMina getSensorMina() { return sensorMina; }
    public void setSensorMina(SensorMina sensorMina) { this.sensorMina = sensorMina; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public long getTotalLecturas() { return totalLecturas; }
    public void setTotalLecturas(long totalLecturas) { this.totalLecturas = totalLecturas; }
    public double getSumaValores() { return sumaValores; }
    public void setSumaValores(double sumaValores) { this.sumaValores = sumaValores; }
    public double getSumaCuadrados() { return sumaCuadrados; }
    public void setSumaCuadrados(double sumaCuadrados) { this.sumaCuadrados = sumaCuadrados; }
    public Double getValorMinimo() { return valorMinimo; }
    public void setValorMinimo(Double valorMinimo) { this.valorMinimo = valorMinimo; }
    public LocalDateTime getFechaHoraMinimo() { return fechaHoraMinimo; }
    public void setFechaHoraMinimo(LocalDateTime fechaHoraMinimo) { this.fechaHoraMinimo = fechaHoraMinimo; }
    public Double getValorMaximo() { return valorMaximo; }
    public void setValorMaximo(Double valorMaximo) { this.valorMaximo = valorMaximo; }
    public LocalDateTime getFechaHoraMaximo() { return fechaHoraMaximo; }
    public void setFechaHoraMaximo(LocalDateTime fechaHoraMaximo) { this.fechaHoraMaximo = fechaHoraMaximo; }
    public Double getUltimoValor() { return ultimoValor; }
    public void setUltimoValor(Double ultimoValor) { this.ultimoValor = ultimoValor; }
    public LocalDateTime getPrimeraLectura() { return primeraLectura; }
    public void setPrimeraLectura(LocalDateTime primeraLectura) { this.primeraLectura = primeraLectura; }
    public LocalDateTime getUltimaLectura() { return ultimaLectura; }
    public void setUltimaLectura(LocalDateTime ultimaLectura) { this.ultimaLectura = ultimaLectura; }
    public long getLecturasEnRiesgo() { return lecturasEnRiesgo; }
    public void setLecturasEnRiesgo(long lecturasEnRiesgo) { this.lecturasEnRiesgo = lecturasEnRiesgo; }
    public long getLecturasSobreUmbral() { return lecturasSobreUmbral; }
    public void setLecturasSobreUmbral(long lecturasSobreUmbral) { this.lecturasSobreUmbral = lecturasSobreUmbral; }
    public Double getUmbralCritico() { return umbralCritico; }
    public void setUmbralCritico(Double umbralCritico) { this.umbralCritico = umbralCritico; }
    public int getAlertasGeneradas() { return alertasGeneradas; }
    public void setAlertasGeneradas(int alertasGeneradas) { this.alertasGeneradas = alertasGeneradas; }
    public int getAlertasAtendidas() { return alertasAtendidas; }
    public void setAlertasAtendidas(int alertasAtendidas) { this.alertasAtendidas = alertasAtendidas; }
    public NivelRiesgo getNivelMaximoRiesgo() { return nivelMaximoRiesgo; }
    public void setNivelMaximoRiesgo(NivelRiesgo nivelMaximoRiesgo) { this.nivelMaximoRiesgo = nivelMaximoRiesgo; }
    public int getAlertasBajo() { return alertasBajo; }
    public void setAlertasBajo(int v) { this.alertasBajo = v; }
    public int getAlertasMedio() { return alertasMedio; }
    public void setAlertasMedio(int v) { this.alertasMedio = v; }
    public int getAlertasAlto() { return alertasAlto; }
    public void setAlertasAlto(int v) { this.alertasAlto = v; }
    public int getAlertasCritico() { return alertasCritico; }
    public void setAlertasCritico(int v) { this.alertasCritico = v; }
    public boolean isEjemplo() { return ejemplo; }
    public void setEjemplo(boolean ejemplo) { this.ejemplo = ejemplo; }
    public LocalDateTime getFechaCalculo() { return fechaCalculo; }
    public void setFechaCalculo(LocalDateTime fechaCalculo) { this.fechaCalculo = fechaCalculo; }
}
