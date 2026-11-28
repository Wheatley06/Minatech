package com.minatech.iot.usuario;

import com.minatech.iot.auth.dto.UsuarioResponse;
import com.minatech.iot.common.ApiException;
import com.minatech.iot.domain.Invitacion;
import com.minatech.iot.domain.RolUsuario;
import com.minatech.iot.domain.Usuario;
import com.minatech.iot.repository.InvitacionRepository;
import com.minatech.iot.repository.UsuarioRepository;
import com.minatech.iot.usuario.dto.InvitacionResponse;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Logica de la pantalla "Usuarios" (solo Administrador): usuarios e invitaciones. */
@Service
public class UsuarioAdminService {

    private static final int HORAS_VIGENCIA = 48;
    // Sin caracteres ambiguos (0/O, 1/I) para que el codigo se pueda dictar o copiar sin errores.
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final UsuarioRepository usuarioRepository;
    private final InvitacionRepository invitacionRepository;
    private final SecureRandom azar = new SecureRandom();

    public UsuarioAdminService(UsuarioRepository usuarioRepository, InvitacionRepository invitacionRepository) {
        this.usuarioRepository = usuarioRepository;
        this.invitacionRepository = invitacionRepository;
    }

    public List<UsuarioResponse> listarUsuarios() {
        return usuarioRepository.findAll().stream()
                .sorted(Comparator.comparing(Usuario::getFechaRegistro))
                .map(UsuarioResponse::desde)
                .toList();
    }

    public UsuarioResponse cambiarRol(Long id, RolUsuario nuevoRol, String emailActual) {
        Usuario usuario = buscar(id);
        if (usuario.getEmail().equalsIgnoreCase(emailActual)) {
            throw new ApiException("No puedes cambiar tu propio rol.", HttpStatus.BAD_REQUEST);
        }
        usuario.setRol(nuevoRol);
        return UsuarioResponse.desde(usuarioRepository.save(usuario));
    }

    public UsuarioResponse cambiarActivo(Long id, boolean activo, String emailActual) {
        Usuario usuario = buscar(id);
        if (!activo && usuario.getEmail().equalsIgnoreCase(emailActual)) {
            throw new ApiException("No puedes desactivar tu propia cuenta.", HttpStatus.BAD_REQUEST);
        }
        usuario.setActivo(activo);
        return UsuarioResponse.desde(usuarioRepository.save(usuario));
    }

    public List<InvitacionResponse> listarInvitaciones() {
        return invitacionRepository.findAll().stream()
                .sorted(Comparator.comparing(Invitacion::getFechaCreacion).reversed())
                .map(InvitacionResponse::desde)
                .toList();
    }

    public InvitacionResponse crearInvitacion(String email, RolUsuario rol, String emailActual) {
        if (rol == RolUsuario.ADMINISTRADOR) {
            throw new ApiException(
                    "El rol Administrador no se otorga por invitación; promueve a un usuario existente desde la tabla.");
        }
        String emailLimpio = email.trim();
        if (usuarioRepository.existsByEmail(emailLimpio)) {
            throw new ApiException("Ya existe una cuenta registrada con ese correo.");
        }
        Invitacion invitacion = new Invitacion(
                generarCodigo(),
                emailLimpio,
                rol,
                LocalDateTime.now().plusHours(HORAS_VIGENCIA),
                emailActual);
        return InvitacionResponse.desde(invitacionRepository.save(invitacion));
    }

    public void anularInvitacion(Long id) {
        Invitacion invitacion = invitacionRepository.findById(id)
                .orElseThrow(() -> new ApiException("No existe una invitación con id " + id, HttpStatus.NOT_FOUND));
        if (invitacion.isUsada()) {
            throw new ApiException("Esa invitación ya fue utilizada y no se puede anular.");
        }
        invitacionRepository.delete(invitacion);
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ApiException("No existe un usuario con id " + id, HttpStatus.NOT_FOUND));
    }

    /** Codigo aleatorio de 12 caracteres con formato XXXX-XXXX-XXXX. */
    private String generarCodigo() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append('-');
            }
            sb.append(ALFABETO.charAt(azar.nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }
}
