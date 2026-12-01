package com.minatech.iot.security;

import org.springframework.context.annotation.Bean;
import jakarta.servlet.DispatcherType;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuracion central de seguridad: endpoints publicos (login y
 * registro), resto de la API protegida con JWT, sin sesiones de
 * servidor (stateless, pensado para el frontend React que consumira
 * esta API segun el Project Charter).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final UsuarioDetailsService usuarioDetailsService;
    private final LimiteIntentosFilter limiteIntentosFilter;
    private final String[] origenesPermitidos;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter, UsuarioDetailsService usuarioDetailsService,
                          LimiteIntentosFilter limiteIntentosFilter,
                          @org.springframework.beans.factory.annotation.Value("${minatech.cors.origenes:*}") String origenes) {
        this.limiteIntentosFilter = limiteIntentosFilter;
        this.origenesPermitidos = origenes.split("\\s*,\\s*");
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.usuarioDetailsService = usuarioDetailsService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(usuarioDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Las conexiones de tiempo real (SSE) ya se autorizaron al abrirse; sus despachos
                        // internos posteriores (asincronos / de error) no deben volver a pedir login.
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/h2-console/**").permitAll()
                        // Permisos por rol: MINERO_OPERADOR solo lee; JEFE_OPERACIONES ademas
                        // atiende alertas y programa mantenimiento; ADMINISTRADOR administra
                        // equipos y sensores (y puede hacer todo lo anterior).
                        // Gestion de usuarios e invitaciones: solo Administrador.
                        .requestMatchers("/api/usuarios/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/admin/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/reportes/**").hasAnyRole("JEFE_OPERACIONES", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/alertas/*/atender")
                                .hasAnyRole("JEFE_OPERACIONES", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST, "/api/planes/**")
                                .hasAnyRole("JEFE_OPERACIONES", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/planes/**")
                                .hasAnyRole("JEFE_OPERACIONES", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/sensores/*/umbrales")
                                .hasAnyRole("JEFE_OPERACIONES", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/equipos/**")
                                .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST, "/api/equipos/**", "/api/sensores/**")
                                .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT, "/api/equipos/**", "/api/sensores/**")
                                .hasRole("ADMINISTRADOR")
                        .anyRequest().authenticated()
                )
                // El H2 console usa frames; sin esto Spring Security los bloquea.
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(limiteIntentosFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS abierto a cualquier origen mientras no este definida la URL
     * del frontend React (ver nota TODO en application.properties).
     * Cuando se despliegue el frontend, restringir "allowedOrigins" a su
     * dominio real.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of(origenesPermitidos)); // minatech.cors.origenes (por defecto "*": solo desarrollo)
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
