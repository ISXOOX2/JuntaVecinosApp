package com.example.ms_reservas.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.ms_reservas.exception.BadRequestException;
import com.example.ms_reservas.model.Dependencia;
import com.example.ms_reservas.model.Reserva;
import com.example.ms_reservas.repository.HistorialReservaRepository;
import com.example.ms_reservas.repository.ReservaRepository;

// Pruebas de las reglas de fecha y horario (sin base de datos)
class ReservaServiceTest {

    private static final ZoneId CHILE = ZoneId.of("America/Santiago");
    // "Ahora" fijo: 15 de diciembre de 2026 a las 10:30
    private static final LocalDate HOY = LocalDate.of(2026, 12, 15);

    private ReservaRepository reservaRepository;
    private ReservaService service;

    @BeforeEach
    void setUp() {
        reservaRepository = mock(ReservaRepository.class);
        HistorialReservaRepository historialRepository = mock(HistorialReservaRepository.class);
        DependenciaService dependenciaService = mock(DependenciaService.class);
        when(dependenciaService.buscarActivaPorNombre("Salón multiuso"))
                .thenReturn(new Dependencia(1L, "Salón multiuso", "Eventos", 12000, true));
        when(reservaRepository.findByDependenciaAndFecha(any(), any())).thenReturn(List.of());
        when(reservaRepository.save(any(Reserva.class))).thenAnswer(inv -> {
            Reserva r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });
        Clock reloj = Clock.fixed(ZonedDateTime.of(HOY, LocalTime.of(10, 30), CHILE).toInstant(), CHILE);
        service = new ReservaService(reservaRepository, historialRepository, dependenciaService, reloj);
    }

    private Reserva reserva(LocalDate fecha, String inicio, String fin) {
        return new Reserva(null, 1L, "Salón multiuso", fecha, LocalTime.parse(inicio), LocalTime.parse(fin),
                "Cumpleaños de prueba", null, null);
    }

    private void assertRechaza(Reserva r, String mensaje) {
        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.crear(r));
        assertEquals(mensaje, ex.getMessage());
    }

    @Test
    void aceptaReservaValidaYCalculaMonto() {
        Reserva guardada = service.crear(reserva(HOY.plusDays(5), "10:00", "12:00"));
        assertEquals(24000, guardada.getMonto());
        assertEquals(ReservaService.PENDIENTE, guardada.getEstado());
    }

    @Test
    void aceptaElHorarioCompletoDeLaSede() {
        Reserva guardada = service.crear(reserva(HOY.plusDays(1), "08:00", "22:00"));
        assertEquals(168000, guardada.getMonto());
    }

    @Test
    void rechazaFechaPasada() {
        assertRechaza(reserva(HOY.minusDays(1), "10:00", "12:00"), "La fecha no puede ser pasada");
    }

    @Test
    void rechazaFechaMasDeSeisMesesAdelante() {
        assertRechaza(reserva(HOY.plusMonths(6).plusDays(1), "10:00", "12:00"),
                "Solo se puede reservar hasta 6 meses adelante");
    }

    @Test
    void rechazaInicioAntesDeLaApertura() {
        assertRechaza(reserva(HOY.plusDays(1), "07:30", "09:00"), "La sede abre a las 08:00");
    }

    @Test
    void rechazaTerminoDespuesDelCierre() {
        assertRechaza(reserva(HOY.plusDays(1), "21:00", "22:30"), "La sede cierra a las 22:00");
    }

    @Test
    void rechazaHoraQueYaPasoHoy() {
        assertRechaza(reserva(HOY, "09:00", "11:00"), "La hora de inicio ya pasó");
    }

    @Test
    void aceptaHoyMasTarde() {
        Reserva guardada = service.crear(reserva(HOY, "11:00", "12:00"));
        assertEquals(12000, guardada.getMonto());
    }
}
