package com.minatech.iot.repository;

import com.minatech.iot.domain.LecturaTelemetria;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public interface LecturaTelemetriaRepository extends JpaRepository<LecturaTelemetria, Long> {

    List<LecturaTelemetria> findBySensorMinaId(Long sensorMinaId);

    List<LecturaTelemetria> findBySensorMinaIdAndFechaHoraBetween(
            Long sensorMinaId, LocalDateTime desde, LocalDateTime hasta);

    /** Última lectura de cada sensor, para pintar el dashboard general. */
    List<LecturaTelemetria> findTop1BySensorMinaIdOrderByFechaHoraDesc(Long sensorMinaId);

    /**
     * Las ultimas N lecturas de un sensor (mas reciente primero), para
     * graficar su historial reciente (lineas/area) en el dashboard.
     * Se usa con un Pageable del tipo PageRequest.of(0, limite).
     */
    List<LecturaTelemetria> findBySensorMinaIdOrderByFechaHoraDesc(Long sensorMinaId, Pageable pageable);

    /** Lecturas de un sensor en un rango [desde, hasta), mas antigua primero (historial por fechas). */
    List<LecturaTelemetria> findBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByFechaHoraAsc(
            Long sensorMinaId, LocalDateTime desde, LocalDateTime hasta, Pageable pageable);

    /** Lectura mas antigua que aun existe de un sensor (para saber desde que dia hay que resumir). */
    Optional<LecturaTelemetria> findFirstBySensorMinaIdOrderByFechaHoraAsc(Long sensorMinaId);

    Optional<LecturaTelemetria> findFirstBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByValorAsc(
            Long sensorMinaId, LocalDateTime desde, LocalDateTime hasta);

    Optional<LecturaTelemetria> findFirstBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByValorDesc(
            Long sensorMinaId, LocalDateTime desde, LocalDateTime hasta);

    Optional<LecturaTelemetria> findFirstBySensorMinaIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanOrderByFechaHoraDesc(
            Long sensorMinaId, LocalDateTime desde, LocalDateTime hasta);

    /**
     * Estadisticas de un sensor en un rango [desde, hasta). Columnas: 0 cantidad, 1 suma de valores,
     * 2 suma de cuadrados, 3 minimo, 4 maximo, 5 lecturas fuera de NORMAL, 6 primera fecha, 7 ultima fecha.
     */
    @Query("select count(l), sum(l.valor), sum(l.valor * l.valor), min(l.valor), max(l.valor), "
            + "sum(case when l.estadoSimulacion is null or upper(l.estadoSimulacion) = 'NORMAL' then 0 else 1 end), "
            + "min(l.fechaHora), max(l.fechaHora) "
            + "from LecturaTelemetria l "
            + "where l.sensorMina.id = :sensorId and l.fechaHora >= :desde and l.fechaHora < :hasta")
    List<Object[]> estadisticasDelRango(@Param("sensorId") Long sensorId,
                                        @Param("desde") LocalDateTime desde,
                                        @Param("hasta") LocalDateTime hasta);

    @Query("select count(l) from LecturaTelemetria l "
            + "where l.sensorMina.id = :sensorId and l.fechaHora >= :desde and l.fechaHora < :hasta "
            + "and l.valor > :umbral")
    long contarSobreUmbral(@Param("sensorId") Long sensorId,
                           @Param("desde") LocalDateTime desde,
                           @Param("hasta") LocalDateTime hasta,
                           @Param("umbral") Double umbral);

    /** Borra las lecturas crudas de un sensor en [desde, hasta) EXCEPTO las que originaron una alerta. */
    @Modifying
    @Query("delete from LecturaTelemetria l "
            + "where l.sensorMina.id = :sensorId and l.fechaHora >= :desde and l.fechaHora < :hasta "
            + "and not exists (select a.id from AlertaRiesgo a where a.lecturaTelemetria.id = l.id)")
    int borrarCrudasSinAlerta(@Param("sensorId") Long sensorId,
                              @Param("desde") LocalDateTime desde,
                              @Param("hasta") LocalDateTime hasta);

    /** Lecturas de varios sensores en [desde, hasta), mas reciente primero (tabla ancha por instante). */
    @Query("select l from LecturaTelemetria l where l.sensorMina.id in :ids "
            + "and l.fechaHora >= :desde and l.fechaHora < :hasta order by l.fechaHora desc")
    List<LecturaTelemetria> lecturasDeSensores(@Param("ids") List<Long> ids,
                                               @Param("desde") LocalDateTime desde,
                                               @Param("hasta") LocalDateTime hasta,
                                               Pageable pageable);
}
