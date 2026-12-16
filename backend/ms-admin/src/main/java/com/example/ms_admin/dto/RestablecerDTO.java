package com.example.ms_admin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Paso 2: cambiar la clave usando el codigo recibido
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RestablecerDTO {
    private String email;
    private String codigo;
    private String password;
}
