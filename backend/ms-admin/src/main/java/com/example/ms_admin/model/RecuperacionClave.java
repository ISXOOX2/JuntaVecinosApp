package com.example.ms_admin.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Codigo temporal para cambiar una clave olvidada (uno por usuario)
@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecuperacionClave {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private Long usuarioId;

    // Igual que la clave: se guarda el hash, nunca el codigo
    @Column(nullable = false)
    private String codigoHash;

    @Column(nullable = false)
    private LocalDateTime expira;

    // Intentos fallidos; al llegar al maximo el codigo deja de servir
    @Column(nullable = false)
    private Integer intentos;
}
