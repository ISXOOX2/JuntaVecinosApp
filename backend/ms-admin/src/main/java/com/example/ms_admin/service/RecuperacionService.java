package com.example.ms_admin.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.example.ms_admin.dto.RecuperarDTO;
import com.example.ms_admin.dto.RestablecerDTO;
import com.example.ms_admin.exception.BadRequestException;
import com.example.ms_admin.model.RecuperacionClave;
import com.example.ms_admin.model.Usuario;
import com.example.ms_admin.repository.RecuperacionClaveRepository;
import com.example.ms_admin.repository.UsuarioRepository;

// Recuperacion de clave en dos pasos: pedir un codigo y usarlo para cambiar la clave
@Service
public class RecuperacionService {

    private static final int MINUTOS_VIGENCIA = 10;
    private static final int MAX_INTENTOS = 5;
    private static final String CODIGO_INVALIDO = "El código no es válido o ya venció";

    private final UsuarioRepository usuarioRepository;
    private final RecuperacionClaveRepository recuperacionRepository;
    private final HashService hashService;
    private final CorreoService correoService;
    private final SecureRandom random = new SecureRandom();

    public RecuperacionService(UsuarioRepository usuarioRepository,
            RecuperacionClaveRepository recuperacionRepository, HashService hashService,
            CorreoService correoService) {
        this.usuarioRepository = usuarioRepository;
        this.recuperacionRepository = recuperacionRepository;
        this.hashService = hashService;
        this.correoService = correoService;
    }

    // Si el correo no existe no se avisa: asi nadie puede averiguar quien tiene cuenta
    public void solicitarCodigo(RecuperarDTO datos) {
        if (datos == null || vacio(datos.getEmail())) {
            throw new BadRequestException("El email es obligatorio");
        }
        Optional<Usuario> encontrado = usuarioRepository.findByEmail(normalizar(datos.getEmail()));
        if (encontrado.isEmpty() || Boolean.FALSE.equals(encontrado.get().getActivo())) {
            return;
        }
        Usuario usuario = encontrado.get();
        String codigo = String.format("%06d", random.nextInt(1_000_000));

        // Un codigo nuevo reemplaza al anterior
        RecuperacionClave recuperacion = recuperacionRepository.findByUsuarioId(usuario.getId())
                .orElseGet(RecuperacionClave::new);
        recuperacion.setUsuarioId(usuario.getId());
        recuperacion.setCodigoHash(hashService.sha1(codigo));
        recuperacion.setExpira(LocalDateTime.now().plusMinutes(MINUTOS_VIGENCIA));
        recuperacion.setIntentos(0);
        recuperacionRepository.save(recuperacion);

        correoService.enviarCodigo(usuario.getEmail(), codigo, MINUTOS_VIGENCIA);
    }

    // Sin @Transactional a proposito: el intento fallido debe quedar guardado aunque
    // despues se lance la excepcion
    public void restablecer(RestablecerDTO datos) {
        if (datos == null || vacio(datos.getEmail()) || vacio(datos.getCodigo()) || vacio(datos.getPassword())) {
            throw new BadRequestException("Email, código y password son obligatorios");
        }
        if (datos.getPassword().length() < 6) {
            throw new BadRequestException("La password debe tener al menos 6 caracteres");
        }
        Usuario usuario = usuarioRepository.findByEmail(normalizar(datos.getEmail()))
                .orElseThrow(() -> new BadRequestException(CODIGO_INVALIDO));
        RecuperacionClave recuperacion = recuperacionRepository.findByUsuarioId(usuario.getId())
                .orElseThrow(() -> new BadRequestException(CODIGO_INVALIDO));

        if (recuperacion.getExpira().isBefore(LocalDateTime.now())
                || recuperacion.getIntentos() >= MAX_INTENTOS) {
            throw new BadRequestException(CODIGO_INVALIDO);
        }
        if (!recuperacion.getCodigoHash().equals(hashService.sha1(datos.getCodigo().trim()))) {
            recuperacion.setIntentos(recuperacion.getIntentos() + 1);
            recuperacionRepository.save(recuperacion);
            throw new BadRequestException(CODIGO_INVALIDO);
        }

        usuario.setPasswordHash(hashService.sha1(datos.getPassword()));
        usuarioRepository.save(usuario);
        recuperacionRepository.delete(recuperacion);   // el codigo se usa una sola vez
    }

    private boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private String normalizar(String email) {
        return email.trim().toLowerCase();
    }
}
