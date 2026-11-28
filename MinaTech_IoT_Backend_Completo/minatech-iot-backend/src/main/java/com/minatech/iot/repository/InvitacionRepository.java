package com.minatech.iot.repository;

import com.minatech.iot.domain.Invitacion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InvitacionRepository extends JpaRepository<Invitacion, Long> {

    Optional<Invitacion> findByCodigo(String codigo);

    List<Invitacion> findByUsadaFalse();
}
