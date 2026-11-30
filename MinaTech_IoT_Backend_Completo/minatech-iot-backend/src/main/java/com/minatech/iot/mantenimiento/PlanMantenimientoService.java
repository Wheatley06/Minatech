package com.minatech.iot.mantenimiento;

import com.minatech.iot.common.ApiException;
import com.minatech.iot.domain.EquipoMecanico;
import com.minatech.iot.domain.EstadoPlanMantenimiento;
import com.minatech.iot.domain.HistorialPlanMantenimiento;
import com.minatech.iot.mantenimiento.dto.HistorialPlanResponse;
import com.minatech.iot.repository.HistorialPlanMantenimientoRepository;
import com.minatech.iot.domain.PlanMantenimiento;
import com.minatech.iot.mantenimiento.dto.PlanMantenimientoRequest;
import com.minatech.iot.mantenimiento.dto.PlanMantenimientoResponse;
import com.minatech.iot.repository.EquipoMecanicoRepository;
import com.minatech.iot.repository.PlanMantenimientoRepository;
import com.minatech.iot.repository.UsuarioRepository;
import com.minatech.iot.tiemporeal.TiempoRealService;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PlanMantenimientoService {

    private final PlanMantenimientoRepository planMantenimientoRepository;
    private final EquipoMecanicoRepository equipoMecanicoRepository;

    private final UsuarioRepository usuarioRepository;
    private final TiempoRealService tiempoReal;
    private final HistorialPlanMantenimientoRepository historialRepository;

    /** Transiciones permitidas: un plan completado o cancelado ya no cambia. */
    private static final Map<EstadoPlanMantenimiento, EnumSet<EstadoPlanMantenimiento>> TRANSICIONES = Map.of(
            EstadoPlanMantenimiento.PROGRAMADO,
            EnumSet.of(EstadoPlanMantenimiento.EN_PROCESO, EstadoPlanMantenimiento.CANCELADO),
            EstadoPlanMantenimiento.EN_PROCESO,
            EnumSet.of(EstadoPlanMantenimiento.COMPLETADO, EstadoPlanMantenimiento.CANCELADO),
            EstadoPlanMantenimiento.COMPLETADO, EnumSet.noneOf(EstadoPlanMantenimiento.class),
            EstadoPlanMantenimiento.CANCELADO, EnumSet.noneOf(EstadoPlanMantenimiento.class));

    public PlanMantenimientoService(PlanMantenimientoRepository planMantenimientoRepository,
                                     EquipoMecanicoRepository equipoMecanicoRepository,
                                     UsuarioRepository usuarioRepository,
                                     TiempoRealService tiempoReal,
                                     HistorialPlanMantenimientoRepository historialRepository) {
        this.historialRepository = historialRepository;
        this.tiempoReal = tiempoReal;
        this.usuarioRepository = usuarioRepository;
        this.planMantenimientoRepository = planMantenimientoRepository;
        this.equipoMecanicoRepository = equipoMecanicoRepository;
    }

    public List<PlanMantenimientoResponse> listar() {
        return planMantenimientoRepository.findAll().stream()
                .sorted(Comparator.comparing(PlanMantenimiento::getFechaProgramada))
                .map(PlanMantenimientoResponse::desde)
                .toList();
    }

    public PlanMantenimientoResponse crear(PlanMantenimientoRequest request, String emailUsuario) {
        EquipoMecanico equipo = equipoMecanicoRepository.findById(request.getEquipoMecanicoId())
                .orElseThrow(() -> new ApiException(
                        "No existe un equipo mecanico con id " + request.getEquipoMecanicoId(),
                        HttpStatus.NOT_FOUND));

        PlanMantenimiento plan = new PlanMantenimiento(
                equipo,
                request.getTipoMantenimiento(),
                request.getFechaProgramada(),
                request.getResponsable(),
                request.getDescripcion());

        plan.setRegistradoPor(usuarioRepository.findByEmail(emailUsuario)
                .map(u -> u.getNombres() + " " + u.getApellidos())
                .orElse(emailUsuario));

        PlanMantenimiento guardado = planMantenimientoRepository.save(plan);
        historialRepository.save(new HistorialPlanMantenimiento(
                guardado.getId(), null, guardado.getEstado(), "Plan programado", guardado.getRegistradoPor()));
        tiempoReal.notificar("plan");
        return PlanMantenimientoResponse.desde(guardado);
    }

    @org.springframework.transaction.annotation.Transactional
    public PlanMantenimientoResponse cambiarEstado(Long id, EstadoPlanMantenimiento nuevo, String comentario,
                                                   String emailUsuario) {
        PlanMantenimiento plan = planMantenimientoRepository.findById(id)
                .orElseThrow(() -> new ApiException("No existe un plan con id " + id, HttpStatus.NOT_FOUND));
        EstadoPlanMantenimiento actual = plan.getEstado();
        if (!TRANSICIONES.getOrDefault(actual, EnumSet.noneOf(EstadoPlanMantenimiento.class)).contains(nuevo)) {
            throw new ApiException("No se puede pasar de " + actual + " a " + nuevo + ".");
        }
        String texto = comentario == null ? "" : comentario.trim();
        if (nuevo == EstadoPlanMantenimiento.CANCELADO && texto.isEmpty()) {
            throw new ApiException("Indica el motivo de la cancelación.");
        }
        plan.setEstado(nuevo);
        PlanMantenimiento guardado = planMantenimientoRepository.save(plan);
        String quien = usuarioRepository.findByEmail(emailUsuario)
                .map(u -> u.getNombres() + " " + u.getApellidos())
                .orElse(emailUsuario);
        historialRepository.save(new HistorialPlanMantenimiento(
                id, actual, nuevo, texto.isEmpty() ? null : texto, quien));
        tiempoReal.notificar("plan");
        return PlanMantenimientoResponse.desde(guardado);
    }

    public List<HistorialPlanResponse> historial(Long planId) {
        if (!planMantenimientoRepository.existsById(planId)) {
            throw new ApiException("No existe un plan con id " + planId, HttpStatus.NOT_FOUND);
        }
        return historialRepository.findByPlanIdOrderByFechaAscIdAsc(planId).stream()
                .map(HistorialPlanResponse::desde)
                .toList();
    }
}
