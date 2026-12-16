package com.example.ms_admin.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.ms_admin.model.RecuperacionClave;

@Repository
public interface RecuperacionClaveRepository extends JpaRepository<RecuperacionClave, Long> {

    Optional<RecuperacionClave> findByUsuarioId(Long usuarioId);
}
