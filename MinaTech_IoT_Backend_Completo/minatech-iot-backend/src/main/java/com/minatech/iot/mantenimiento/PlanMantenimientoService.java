package com.minatech.iot.mantenimiento;

import com.minatech.iot.common.ApiException;
import com.minatech.iot.domain.EquipoMecanico;
import com.minatech.iot.domain.PlanMantenimiento;
import com.minatech.iot.mantenimiento.dto.PlanMantenimientoRequest;
import com.minatech.iot.mantenimiento.dto.PlanMantenimientoResponse;
import com.minatech.iot.repository.EquipoMecanicoRepository;
import com.minatech.iot.repository.PlanMantenimientoRepository;
import com.minatech.iot.repository.UsuarioRepository;
import com.minatech.iot.tiemporeal.TiempoRealService;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PlanMantenimientoService {

    private final PlanMantenimientoRepository planMantenimientoRepository;
    private final EquipoMecanicoRepository equipoMecanicoRepository;

    private final UsuarioRepository usuarioRepository;
    private final TiempoRealService tiempoReal;

    public PlanMantenimientoService(PlanMantenimientoRepository planMantenimientoRepository,
                                     EquipoMecanicoRepository equipoMecanicoRepository,
                                     UsuarioRepository usuarioRepository,
                                     TiempoRealService tiempoReal) {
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
        tiempoReal.notificar("plan");
        return PlanMantenimientoResponse.desde(guardado);
    }
}
