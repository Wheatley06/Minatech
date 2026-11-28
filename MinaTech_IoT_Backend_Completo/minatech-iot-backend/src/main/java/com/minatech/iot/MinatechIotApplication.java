package com.minatech.iot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import java.util.TimeZone;

/**
 * Punto de entrada de la aplicacion backend de MinaTech IoT.
 *
 * Plataforma industrial IoT & Edge Computing para el monitoreo de riesgos
 * mecanicos y de seguridad en la pequena mineria y mineria artesanal.
 *
 * Incluye: modelo de dominio, autenticacion (login/registro con JWT) y
 * recepcion de telemetria simulada por Node-RED a traves de MQTT.
 */
@SpringBootApplication
@EnableScheduling
public class MinatechIotApplication {

    public static void main(String[] args) {
        // Todo el sistema trabaja en hora de Lima (UTC-5, sin horario de verano): asi el "dia" del
        // resumen diario y las fechas guardadas en la base coinciden con lo que ve el usuario.
        TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"));
        SpringApplication.run(MinatechIotApplication.class, args);
    }

}
