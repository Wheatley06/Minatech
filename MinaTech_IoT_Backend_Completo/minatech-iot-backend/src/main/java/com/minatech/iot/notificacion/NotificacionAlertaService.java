package com.minatech.iot.notificacion;

import com.minatech.iot.correo.CorreoService;
import com.minatech.iot.domain.RolUsuario;
import com.minatech.iot.domain.Usuario;
import com.minatech.iot.repository.UsuarioRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Avisa por correo a los Jefes de Operaciones y Administradores activos cuando salta una alerta CRITICA.
 * Para no saturar, no repite el aviso del mismo sensor antes de 10 minutos. Si no hay SMTP, no hace nada
 * (el aviso dentro de la aplicacion lo hace el frontend con el tiempo real).
 */
@Service
public class NotificacionAlertaService {

    private static final Duration ENFRIAMIENTO = Duration.ofMinutes(10);

    private final UsuarioRepository usuarioRepository;
    private final CorreoService correo;
    private final boolean correoActivado;
    private final Map<Long, LocalDateTime> ultimoAviso = new ConcurrentHashMap<>();

    public NotificacionAlertaService(UsuarioRepository usuarioRepository, CorreoService correo,
                                     @Value("${minatech.notificaciones.correo-alertas-criticas:true}") boolean correoActivado) {
        this.usuarioRepository = usuarioRepository;
        this.correo = correo;
        this.correoActivado = correoActivado;
    }

    public void alertaCritica(Long sensorId, String equipo, String sensor, Double valor, String unidad,
                              LocalDateTime fecha, String motivo) {
        if (!correoActivado || !correo.estaActivo()) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime previo = ultimoAviso.get(sensorId);
        if (previo != null && Duration.between(previo, ahora).compareTo(ENFRIAMIENTO) < 0) {
            return;
        }
        ultimoAviso.put(sensorId, ahora);

        Runnable envio = () -> {
            List<Usuario> destinos = usuarioRepository.findAll().stream()
                    .filter(Usuario::isActivo)
                    .filter(u -> u.getRol() == RolUsuario.JEFE_OPERACIONES || u.getRol() == RolUsuario.ADMINISTRADOR)
                    .toList();
            String texto = "ALERTA CRÍTICA en MinaTech IoT\n\nEquipo: " + equipo + "\nSensor: " + sensor
                    + "\nValor: " + valor + (unidad == null ? "" : " " + unidad)
                    + "\nHora: " + fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))
                    + "\nMotivo: " + motivo + "\n\nRevisa y atiende la alerta en " + correo.getUrlApp();
            for (Usuario u : destinos) {
                correo.enviarAsync(u.getEmail(), "ALERTA CRÍTICA: " + equipo + " - " + sensor, texto);
            }
        };
        // Solo despues de confirmar la transaccion que guarda la alerta.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    envio.run();
                }
            });
        } else {
            envio.run();
        }
    }
}
