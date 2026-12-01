package com.minatech.iot.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limita los intentos a los endpoints publicos sensibles (login, registro, recuperar y restablecer contrasena):
 * maximo 10 por minuto desde la misma direccion IP y el mismo endpoint. Frena la fuerza bruta de contrasenas y
 * codigos de invitacion/recuperacion. Es en memoria (se reinicia con el servidor); para varios servidores o un
 * proxy inverso habria que moverlo al proxy o a un almacen compartido.
 */
@Component
public class LimiteIntentosFilter extends OncePerRequestFilter {

    private static final int MAXIMO = 10;
    private static final long VENTANA_MS = 60_000L;
    private static final Set<String> RUTAS = Set.of(
            "/api/auth/login", "/api/auth/registro", "/api/auth/recuperar", "/api/auth/restablecer");

    private final Map<String, Deque<Long>> intentos = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod()) || !RUTAS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        long ahora = System.currentTimeMillis();
        String clave = request.getRemoteAddr() + "|" + request.getRequestURI();
        boolean bloqueado;
        Deque<Long> cola = intentos.computeIfAbsent(clave, k -> new ArrayDeque<>());
        synchronized (cola) {
            while (!cola.isEmpty() && ahora - cola.peekFirst() > VENTANA_MS) {
                cola.pollFirst();
            }
            bloqueado = cola.size() >= MAXIMO;
            if (!bloqueado) {
                cola.addLast(ahora);
            }
        }
        if (intentos.size() > 10_000) {
            intentos.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    return e.getValue().isEmpty() || ahora - e.getValue().peekLast() > VENTANA_MS;
                }
            });
        }
        if (bloqueado) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType("application/json;charset=UTF-8");
            response.getOutputStream().write(
                    "{\"mensaje\":\"Demasiados intentos. Espera un minuto e inténtalo de nuevo.\"}"
                            .getBytes(StandardCharsets.UTF_8));
            return;
        }
        chain.doFilter(request, response);
    }
}
