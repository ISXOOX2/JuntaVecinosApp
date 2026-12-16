package com.example.ms_admin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Paso 1: pedir el codigo de recuperacion
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecuperarDTO {
    private String email;
}
