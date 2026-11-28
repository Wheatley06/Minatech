package com.minatech.iot.repository;

import com.minatech.iot.domain.ResumenDiarioSensor;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ResumenDiarioSensorRepository extends JpaRepository<ResumenDiarioSensor, Long> {

    boolean existsBySensorMinaIdAndFecha(Long sensorMinaId, LocalDate fecha);

    Optional<ResumenDiarioSensor> findBySensorMinaIdAndFecha(Long sensorMinaId, LocalDate fecha);

    long countByEjemploTrue();

    /** Borra todos los resumenes de PRUEBA (nunca toca los reales). */
    @Modifying
    @Query("delete from ResumenDiarioSensor r where r.ejemplo = true")
    int borrarEjemplos();

    List<ResumenDiarioSensor> findBySensorMinaIdAndFechaBetweenOrderByFechaAsc(
            Long sensorMinaId, LocalDate desde, LocalDate hasta);
}
