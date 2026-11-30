package com.minatech.iot.repository;

import com.minatech.iot.domain.TokenRecuperacion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TokenRecuperacionRepository extends JpaRepository<TokenRecuperacion, Long> {

    List<TokenRecuperacion> findByEmailIgnoreCaseAndUsadoFalse(String email);
}
