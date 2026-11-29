package com.minatech.iot.tiemporeal;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** GET /api/tiempo-real - flujo de eventos (text/event-stream). Requiere sesion iniciada, como el resto de la API. */
@RestController
@RequestMapping("/api/tiempo-real")
public class TiempoRealController {

    private final TiempoRealService servicio;

    public TiempoRealController(TiempoRealService servicio) {
        this.servicio = servicio;
    }

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter suscribir() {
        return servicio.suscribir();
    }
}
