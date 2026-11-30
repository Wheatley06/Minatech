package com.minatech.iot.correo;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envio de correos por SMTP. Es OPCIONAL: solo funciona si en application.properties
 * se define spring.mail.host (ver la seccion "Correo" del archivo). Sin eso, el sistema
 * sigue funcionando y los codigos se muestran en pantalla / en la consola del backend.
 */
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    private final ObjectProvider<JavaMailSender> remitenteProvider;
    private final String remitente;
    private final String urlApp;
    private final ExecutorService ejecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "minatech-correo");
        t.setDaemon(true);
        return t;
    });

    public CorreoService(ObjectProvider<JavaMailSender> remitenteProvider,
                         @Value("${minatech.correo.remitente:}") String remitente,
                         @Value("${minatech.correo.url-app:http://localhost:5500}") String urlApp) {
        this.remitenteProvider = remitenteProvider;
        this.remitente = remitente == null ? "" : remitente.trim();
        this.urlApp = urlApp;
    }

    /** true si hay un servidor SMTP configurado. */
    public boolean estaActivo() {
        return remitenteProvider.getIfAvailable() != null;
    }

    public String getUrlApp() {
        return urlApp;
    }

    /** Envia ahora y devuelve si salio bien (nunca lanza excepcion). */
    public boolean enviar(String para, String asunto, String texto) {
        JavaMailSender sender = remitenteProvider.getIfAvailable();
        if (sender == null) {
            return false;
        }
        try {
            SimpleMailMessage mensaje = new SimpleMailMessage();
            if (!remitente.isEmpty()) {
                mensaje.setFrom(remitente);
            }
            mensaje.setTo(para);
            mensaje.setSubject(asunto);
            mensaje.setText(texto);
            sender.send(mensaje);
            return true;
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo a {}: {}", para, e.getMessage());
            return false;
        }
    }

    /** Envia en segundo plano (para no frenar la recepcion de telemetria). */
    public void enviarAsync(String para, String asunto, String texto) {
        if (!estaActivo()) {
            return;
        }
        ejecutor.submit(() -> enviar(para, asunto, texto));
    }

    @PreDestroy
    void cerrar() {
        ejecutor.shutdown();
    }
}
