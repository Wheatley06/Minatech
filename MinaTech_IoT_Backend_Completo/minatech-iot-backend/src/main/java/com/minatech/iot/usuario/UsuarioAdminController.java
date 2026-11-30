package com.minatech.iot.usuario;

import com.minatech.iot.auth.dto.UsuarioResponse;
import com.minatech.iot.usuario.dto.CambioActivoRequest;
import com.minatech.iot.usuario.dto.CambioRolRequest;
import com.minatech.iot.usuario.dto.InvitacionRequest;
import com.minatech.iot.usuario.dto.InvitacionResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Respalda la pantalla "Usuarios". Todo /api/usuarios/** exige rol ADMINISTRADOR (ver SecurityConfig). */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioAdminController {

    private final UsuarioAdminService servicio;

    public UsuarioAdminController(UsuarioAdminService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public ResponseEntity<List<UsuarioResponse>> listar() {
        return ResponseEntity.ok(servicio.listarUsuarios());
    }

    @PatchMapping("/{id}/rol")
    public ResponseEntity<UsuarioResponse> cambiarRol(@PathVariable Long id,
                                                      @Valid @RequestBody CambioRolRequest request,
                                                      Principal principal) {
        return ResponseEntity.ok(servicio.cambiarRol(id, request.getRol(), principal.getName()));
    }

    @PatchMapping("/{id}/activo")
    public ResponseEntity<UsuarioResponse> cambiarActivo(@PathVariable Long id,
                                                         @RequestBody CambioActivoRequest request,
                                                         Principal principal) {
        return ResponseEntity.ok(servicio.cambiarActivo(id, request.isActivo(), principal.getName()));
    }

    @GetMapping("/invitaciones")
    public ResponseEntity<List<InvitacionResponse>> listarInvitaciones() {
        return ResponseEntity.ok(servicio.listarInvitaciones());
    }

    @PostMapping("/invitaciones")
    public ResponseEntity<InvitacionResponse> crearInvitacion(@Valid @RequestBody InvitacionRequest request,
                                                              Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(servicio.crearInvitacion(request.getEmail(), request.getRol(), principal.getName()));
    }

    @PostMapping("/invitaciones/{id}/reenviar")
    public ResponseEntity<InvitacionResponse> reenviarInvitacion(@PathVariable Long id) {
        return ResponseEntity.ok(servicio.reenviarInvitacion(id));
    }

    /** Genera un codigo de recuperacion de contrasena para un usuario (se le entrega o se envia por correo). */
    @PostMapping("/{id}/codigo-recuperacion")
    public ResponseEntity<com.minatech.iot.auth.RecuperacionService.CodigoGenerado> codigoRecuperacion(@PathVariable Long id) {
        return ResponseEntity.ok(servicio.generarCodigoRecuperacion(id));
    }

    @DeleteMapping("/invitaciones/{id}")
    public ResponseEntity<Void> anularInvitacion(@PathVariable Long id) {
        servicio.anularInvitacion(id);
        return ResponseEntity.noContent().build();
    }
}
