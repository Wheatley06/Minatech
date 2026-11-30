package com.minatech.iot.repository;

import com.minatech.iot.domain.HistorialPlanMantenimiento;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HistorialPlanMantenimientoRepository extends JpaRepository<HistorialPlanMantenimiento, Long> {

    List<HistorialPlanMantenimiento> findByPlanIdOrderByFechaAscIdAsc(Long planId);
}
