package com.minatech.iot.auth;

import com.minatech.iot.common.ApiException;
import com.minatech.iot.correo.CorreoService;
import com.minatech.iot.domain.TokenRecuperacion;
import com.minatech.iot.domain.Usuario;
import com.minatech.iot.repository.TokenRecuperacionRepository;
import com.minatech.iot.repository.UsuarioRepository;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Recuperacion de contrasena con codigo de un solo uso (por correo, o entregado por el administrador). */
@Service
public class RecuperacionService {

    private static final Logger log = LoggerFactory.getLogger(RecuperacionService.class);
    private static final int MINUTOS_VIGENCIA = 30;
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public static final String MENSAJE_GENERICO =
            "Si el correo está registrado, te enviamos un código para restablecer tu contraseña.";

    private final UsuarioRepository usuarioRepository;
    private final TokenRecuperacionRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final CorreoService correo;
    private final SecureRandom azar = new SecureRandom();

    public RecuperacionService(UsuarioRepository usuarioRepository, TokenRecuperacionRepository tokenRepository,
                               PasswordEncoder passwordEncoder, CorreoService correo) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.correo = correo;
    }

    /** Pedido publico: la respuesta es siempre la misma, exista o no el correo (no revela quien tiene cuenta). */
    @Transactional
    public void solicitar(String email) {
        usuarioRepository.findByEmail(email.trim())
                .filter(Usuario::isActivo)
                .ifPresent(u -> {
                    String codigo = crearCodigo(u.getEmail());
                    boolean enviado = correo.enviar(u.getEmail(), "MinaTech IoT: restablecer contraseña",
                            "Hola " + u.getNombres() + ",\n\nTu código para restablecer la contraseña es: " + codigo
                                    + "\nVence en " + MINUTOS_VIGENCIA + " minutos y solo sirve una vez."
                                    + "\n\nIngresa a " + correo.getUrlApp() + " y elige \"¿Olvidaste tu contraseña?\"."
                                    + "\nSi no lo pediste tú, ignora este mensaje.");
                    if (!enviado) {
                        // Modo demostracion sin SMTP: el codigo queda en la consola del backend.
                        log.warn("Correo no configurado. Código de recuperación de {}: {}", u.getEmail(), codigo);
                    }
                });
    }

    /** Genera (y devuelve) un codigo nuevo; invalida los anteriores del mismo correo. */
    @Transactional
    public String crearCodigo(String email) {
        List<TokenRecuperacion> previos = tokenRepository.findByEmailIgnoreCaseAndUsadoFalse(email);
        previos.forEach(TokenRecuperacion::marcarUsado);
        tokenRepository.saveAll(previos);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i == 4) {
                sb.append('-');
            }
            sb.append(ALFABETO.charAt(azar.nextInt(ALFABETO.length())));
        }
        String codigo = sb.toString();
        tokenRepository.save(new TokenRecuperacion(email, codigo, LocalDateTime.now().plusMinutes(MINUTOS_VIGENCIA)));
        return codigo;
    }

    /** Codigo generado por el administrador para un usuario (se entrega en persona o por otro medio). */
    @Transactional
    public CodigoGenerado generarParaAdmin(Long usuarioId) {
        Usuario u = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ApiException("No existe un usuario con id " + usuarioId, HttpStatus.NOT_FOUND));
        String codigo = crearCodigo(u.getEmail());
        boolean enviado = correo.enviar(u.getEmail(), "MinaTech IoT: restablecer contraseña",
                "Hola " + u.getNombres() + ",\n\nEl administrador generó un código para restablecer tu contraseña: "
                        + codigo + "\nVence en " + MINUTOS_VIGENCIA + " minutos.\nIngresa a " + correo.getUrlApp()
                        + " y elige \"¿Olvidaste tu contraseña?\".");
        return new CodigoGenerado(u.getEmail(), codigo, MINUTOS_VIGENCIA, enviado);
    }

    @Transactional(noRollbackFor = AuthException.class)
    public void restablecer(String email, String codigo, String nuevaPassword) {
        String mensajeInvalido = "El código no es válido o ya venció. Pide uno nuevo.";
        List<TokenRecuperacion> vigentes = tokenRepository.findByEmailIgnoreCaseAndUsadoFalse(email.trim());
        TokenRecuperacion token = vigentes.stream().filter(TokenRecuperacion::estaVigente).findFirst()
                .orElseThrow(() -> new AuthException(mensajeInvalido, HttpStatus.BAD_REQUEST));
        if (!token.getCodigo().equalsIgnoreCase(codigo.trim())) {
            token.sumarIntento();
            tokenRepository.save(token);
            throw new AuthException(mensajeInvalido, HttpStatus.BAD_REQUEST);
        }
        Usuario usuario = usuarioRepository.findByEmail(token.getEmail())
                .orElseThrow(() -> new AuthException(mensajeInvalido, HttpStatus.BAD_REQUEST));
        usuario.setPasswordHash(passwordEncoder.encode(nuevaPassword));
        usuarioRepository.save(usuario);
        token.marcarUsado();
        tokenRepository.save(token);
    }

    public record CodigoGenerado(String email, String codigo, int minutosVigencia, boolean correoEnviado) {}
}
