package com.minatech.iot.usuario;

import com.minatech.iot.domain.RolUsuario;
import com.minatech.iot.domain.Usuario;
import com.minatech.iot.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crea al arrancar el Administrador inicial (si no existe). Es la unica
 * forma de obtener el primer Administrador, ya que el registro publico
 * nunca otorga ese rol. Con la base H2 en memoria se vuelve a crear en
 * cada arranque.
 */
@Component
public class AdminInicialInitializer implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminInicialInitializer(UsuarioRepository usuarioRepository,
                                   PasswordEncoder passwordEncoder,
                                   @Value("${minatech.admin.email}") String email,
                                   @Value("${minatech.admin.password}") String password) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (usuarioRepository.existsByEmail(email)) {
            return;
        }
        usuarioRepository.save(new Usuario(
                "Administrador", "MinaTech", email, passwordEncoder.encode(password), RolUsuario.ADMINISTRADOR));
        System.out.println("[MinaTech] Administrador inicial creado: " + email);
    }
}
