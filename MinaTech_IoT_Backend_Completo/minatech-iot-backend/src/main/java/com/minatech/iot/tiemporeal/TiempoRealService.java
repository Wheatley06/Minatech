package com.minatech.iot.tiemporeal;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Canal de "algo cambio" hacia los navegadores (Server-Sent Events). No envia datos: solo avisa
 * el TIPO de cambio ("telemetria", "alerta", "plan", "catalogo") y cada pantalla vuelve a pedir
 * lo que necesita por la API de siempre. Asi se reutilizan los mismos endpoints y permisos.
 *
 * Los avisos se agrupan: si llegan muchos en pocos milisegundos (8 variables por mensaje MQTT),
 * se envia uno solo por tipo cada ~400 ms, para no saturar al navegador.
 */
@Service
public class TiempoRealService {

    private static final Logger log = LoggerFactory.getLogger(TiempoRealService.class);
    /** El navegador se reconecta solo cuando una conexion vence. */
    private static final long VIGENCIA_CONEXION_MS = 30L * 60 * 1000;

    private final List<SseEmitter> clientes = new CopyOnWriteArrayList<>();
    private final Set<String> pendientes = ConcurrentHashMap.newKeySet();

    /** Abre una conexion nueva (la pide un navegador con sesion iniciada). */
    public SseEmitter suscribir() {
        SseEmitter emisor = new SseEmitter(VIGENCIA_CONEXION_MS);
        clientes.add(emisor);
        emisor.onCompletion(() -> clientes.remove(emisor));
        emisor.onTimeout(() -> {
            clientes.remove(emisor);
            emisor.complete();
        });
        emisor.onError(error -> clientes.remove(emisor));
        try {
            emisor.send(SseEmitter.event().name("conectado").data("ok"));
        } catch (IOException | IllegalStateException ex) {
            clientes.remove(emisor);
        }
        return emisor;
    }

    /**
     * Avisa que cambio algo. Si se llama dentro de una transaccion, el aviso sale DESPUES del commit:
     * asi el navegador, al volver a consultar, ya ve los datos nuevos.
     */
    public void notificar(String tipo) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    pendientes.add(tipo);
                }
            });
        } else {
            pendientes.add(tipo);
        }
    }

    @Scheduled(fixedDelay = 400)
    public void enviarPendientes() {
        if (pendientes.isEmpty()) {
            return;
        }
        for (String tipo : pendientes) {
            pendientes.remove(tipo);
            enviar(SseEmitter.event().name("cambio").data(tipo));
        }
    }

    /** Mantiene viva la conexion a traves de proxies y detecta navegadores que ya se fueron. */
    @Scheduled(fixedRate = 15000)
    public void latido() {
        enviar(SseEmitter.event().comment("latido"));
    }

    private void enviar(SseEmitter.SseEventBuilder evento) {
        for (SseEmitter cliente : clientes) {
            try {
                cliente.send(evento);
            } catch (IOException | IllegalStateException ex) {
                clientes.remove(cliente);
                log.debug("Cliente de tiempo real desconectado: {}", ex.getMessage());
            }
        }
    }
}
