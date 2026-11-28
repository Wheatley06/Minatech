package com.minatech.iot.retencion.dto;

import java.util.ArrayList;
import java.util.List;

/** Resultado de una corrida de resumen + limpieza (se devuelve al disparo manual y se registra en el log). */
public class ResultadoRetencion {

    private int resumenesCreados;
    private int lecturasBorradas;
    private final List<String> fallos = new ArrayList<>();

    public int getResumenesCreados() { return resumenesCreados; }
    public int getLecturasBorradas() { return lecturasBorradas; }
    public List<String> getFallos() { return fallos; }

    public void sumarResumen() { resumenesCreados++; }
    public void sumarBorradas(int n) { lecturasBorradas += n; }
    public void registrarFallo(String detalle) { fallos.add(detalle); }
}
