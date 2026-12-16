package com.example.ms_admin.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

// Correo SIMULADO: los usuarios son ficticios, asi que el mensaje se muestra en la
// consola de ms-admin. En produccion, aqui se enviaria un correo real (JavaMailSender).
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    public void enviarCodigo(String email, String codigo, int minutos) {
        log.info("\n========== CORREO SIMULADO ==========\n"
                + "Para: {}\n"
                + "Codigo para cambiar tu clave: {}\n"
                + "Vence en {} minutos\n"
                + "=====================================", email, codigo, minutos);
    }
}
