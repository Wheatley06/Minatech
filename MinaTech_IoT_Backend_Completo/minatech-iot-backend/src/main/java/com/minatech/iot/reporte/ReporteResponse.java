package com.minatech.iot.reporte;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Respuesta de GET /api/reportes. Todo viene calculado; el frontend solo lo dibuja y lo exporta. */
public class ReporteResponse {

    public String tipo;
    public int anio;
    public int periodo;
    public String etiquetaPeriodo;
    public LocalDate desde;
    public LocalDate hasta;
    /** DIA, SEMANA o MES: lo que representa cada punto de la serie. */
    public String granularidad;
    public String ambito;
    /** true si el reporte incluye aunque sea un dia de datos de PRUEBA. */
    public boolean incluyeDatosEjemplo;
    /** true si el ambito es un solo sensor (solo ahi tiene sentido graficar promedio/min/max). */
    public boolean sensorUnico;

    public Totales totales;
    /** Mismos totales del periodo anterior equivalente (mes anterior, semestre anterior, ano anterior). */
    public Totales anterior;
    public String etiquetaAnterior;
    public List<Punto> serie = new ArrayList<>();
    public Map<String, Integer> alertasPorNivel = new LinkedHashMap<>();
    public List<FilaSensor> porSensor = new ArrayList<>();
    public Mantenimiento mantenimiento = new Mantenimiento();
    /** Columnas de la tabla "Valores por sensor" (una por sensor, con su unidad). */
    public List<ColumnaSensor> columnasSensores = new ArrayList<>();
    /** Filas de esa tabla: una por dia / semana / mes; cada lista va en el mismo orden que columnasSensores. */
    public List<FilaValores> filasValores = new ArrayList<>();

    public static class ColumnaSensor {
        public Long sensorId;
        public String nombre;
        public String equipoNombre;
        public String unidad;
    }

    /** Valores de todos los sensores en un mismo periodo; null donde un sensor no tuvo datos. */
    public static class FilaValores {
        public LocalDate fecha;
        public List<Double> promedio = new ArrayList<>();
        public List<Double> minimo = new ArrayList<>();
        public List<Double> maximo = new ArrayList<>();
    }

    public static class Totales {
        public long totalLecturas;
        public int alertasGeneradas;
        public int alertasAtendidas;
        public long lecturasEnRiesgo;
        public long lecturasSobreUmbral;
        public int diasConAlertaCritica;
        public int diasConDatos;
        public String sensorConMasAlertas;
        public int alertasDelSensorConMasAlertas;
    }

    public static class Punto {
        public LocalDate fecha;
        public long lecturas;
        public Double promedio;
        public Double minimo;
        public Double maximo;
        public int alertas;
        public int alertasBajo;
        public int alertasMedio;
        public int alertasAlto;
        public int alertasCritico;
        public long lecturasEnRiesgo;
    }

    public static class FilaSensor {
        public Long sensorId;
        public String sensorNombre;
        public String equipoNombre;
        public String tipoSensor;
        public long lecturas;
        public Double promedio;
        public Double desviacion;
        public Double minimo;
        public LocalDateTime fechaMinimo;
        public Double maximo;
        public LocalDateTime fechaMaximo;
        public long lecturasEnRiesgo;
        public long lecturasSobreUmbral;
        public int alertas;
        public int alertasAtendidas;
        public int diasConDatos;
    }

    public static class Mantenimiento {
        public int total;
        public int preventivos;
        public int correctivos;
        public int programados;
        public int enProceso;
        public int completados;
        public int cancelados;
    }
}
