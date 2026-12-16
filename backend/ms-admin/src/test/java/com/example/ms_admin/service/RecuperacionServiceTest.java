package com.example.ms_admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.example.ms_admin.dto.RecuperarDTO;
import com.example.ms_admin.dto.RestablecerDTO;
import com.example.ms_admin.exception.BadRequestException;
import com.example.ms_admin.model.RecuperacionClave;
import com.example.ms_admin.model.Usuario;
import com.example.ms_admin.repository.RecuperacionClaveRepository;
import com.example.ms_admin.repository.UsuarioRepository;

// Pruebas de la recuperacion de clave. No necesitan MySQL: los repositorios se simulan.
class RecuperacionServiceTest {

    private static final String EMAIL = "ana@junta.cl";

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final RecuperacionClaveRepository recuperaciones = mock(RecuperacionClaveRepository.class);
    private final CorreoService correo = mock(CorreoService.class);
    private final HashService hash = new HashService();

    private Usuario ana;
    private RecuperacionService service;

    @BeforeEach
    void preparar() {
        ana = new Usuario(7L, "Ana", EMAIL, hash.sha1("vieja123"), "VECINO", true);
        when(usuarios.findByEmail(EMAIL)).thenReturn(Optional.of(ana));
        service = new RecuperacionService(usuarios, recuperaciones, hash, correo);
    }

    // Pide un codigo y devuelve el que se envio al correo; tambien lo deja guardado
    private String pedirCodigo() {
        service.solicitarCodigo(new RecuperarDTO(" Ana@Junta.cl "));
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<RecuperacionClave> guardada = ArgumentCaptor.forClass(RecuperacionClave.class);
        verify(correo).enviarCodigo(eq(EMAIL), codigo.capture(), anyInt());
        verify(recuperaciones).save(guardada.capture());
        when(recuperaciones.findByUsuarioId(7L)).thenReturn(Optional.of(guardada.getValue()));
        return codigo.getValue();
    }

    @Test
    void conElCodigoCorrectoCambiaLaClaveYBorraElCodigo() {
        String codigo = pedirCodigo();
        assertEquals(6, codigo.length());

        service.restablecer(new RestablecerDTO(EMAIL, codigo, "nueva123"));

        assertEquals(hash.sha1("nueva123"), ana.getPasswordHash());
        verify(usuarios).save(ana);
        verify(recuperaciones).delete(any(RecuperacionClave.class));
    }

    @Test
    void conUnCodigoIncorrectoNoCambiaLaClaveYCuentaElIntento() {
        pedirCodigo();

        assertThrows(BadRequestException.class,
                () -> service.restablecer(new RestablecerDTO(EMAIL, "malo", "nueva123")));

        assertEquals(hash.sha1("vieja123"), ana.getPasswordHash());
        assertEquals(1, recuperaciones.findByUsuarioId(7L).orElseThrow().getIntentos());
    }

    @Test
    void elCodigoNoSirveSiVencioOTuvoCincoIntentos() {
        String codigo = pedirCodigo();
        RecuperacionClave guardada = recuperaciones.findByUsuarioId(7L).orElseThrow();
        RestablecerDTO datos = new RestablecerDTO(EMAIL, codigo, "nueva123");

        guardada.setIntentos(5);
        assertThrows(BadRequestException.class, () -> service.restablecer(datos));

        guardada.setIntentos(0);
        guardada.setExpira(LocalDateTime.now().minusMinutes(1));
        assertThrows(BadRequestException.class, () -> service.restablecer(datos));

        assertEquals(hash.sha1("vieja123"), ana.getPasswordHash());
    }

    @Test
    void siElCorreoNoExisteNoEnviaNadaNiMuestraError() {
        service.solicitarCodigo(new RecuperarDTO("nadie@junta.cl"));
        verify(correo, never()).enviarCodigo(anyString(), anyString(), anyInt());
    }
}
