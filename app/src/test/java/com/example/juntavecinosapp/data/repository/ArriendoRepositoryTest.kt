package com.example.juntavecinosapp.data.repository

import com.example.juntavecinosapp.data.local.ArriendoDao
import com.example.juntavecinosapp.data.model.ReservaDto
import com.example.juntavecinosapp.data.remote.ReservasApiService
import com.example.juntavecinosapp.data.remote.RetrofitInstance
import com.example.juntavecinosapp.model.Arriendo
import com.example.juntavecinosapp.model.EstadoArriendo
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime

// Error HTTP como el que responde ms-reservas: {"status":400,"message":"..."}
private fun errorHttp(codigo: Int, mensaje: String = "") = HttpException(
    Response.error<Any>(
        codigo,
        (if (mensaje.isEmpty()) "" else """{"status":$codigo,"message":"$mensaje"}""")
            .toResponseBody("application/json".toMediaType())
    )
)

// Arriendo de ejemplo (todos los datos son ficticios)
private val arriendo = Arriendo(
    usuarioId = 4,
    dependencia = "Salón multiuso",
    fecha = LocalDate.of(2026, 12, 15),
    horaInicio = LocalTime.of(10, 0),
    horaFin = LocalTime.of(12, 0),
    motivo = "Reunión de vecinos del pasaje",
    monto = 24000
)

// Así responde ms-reservas (las horas vienen con segundos)
private fun reservaDto(id: Int, estado: String = EstadoArriendo.PENDIENTE) = ReservaDto(
    id = id,
    usuarioId = 4,
    dependencia = "Salón multiuso",
    fecha = "2026-12-15",
    horaInicio = "10:00:00",
    horaFin = "12:00:00",
    motivo = "Reunión de vecinos del pasaje",
    monto = 24000,
    estado = estado
)

class ArriendoRepositoryTest : StringSpec({

    lateinit var api: ReservasApiService
    lateinit var dao: ArriendoDao
    lateinit var repo: ArriendoRepository

    beforeTest {
        api = mockk()
        dao = mockk()
        mockkObject(RetrofitInstance)
        every { RetrofitInstance.reservasApi } returns api
        repo = ArriendoRepository(dao)
    }

    afterTest { unmockkAll() }

    // ---------- LISTAR (GET /reservas) ----------

    "listar guarda en Room las reservas que llegan de ms-reservas" {
        coEvery { api.listar(null) } returns listOf(reservaDto(1), reservaDto(2))
        coEvery { dao.insertar(any()) } returns 1L

        runTest {
            repo.listar()

            coVerify(exactly = 2) { dao.insertar(any()) }
            // "10:00:00" del servidor se convierte a LocalTime
            coVerify { dao.insertar(match { it.id == 1 && it.horaInicio == LocalTime.of(10, 0) }) }
        }
    }

    "listar con error del servidor avisa con el código" {
        coEvery { api.listar(any()) } throws errorHttp(500)

        runTest {
            val error = shouldThrow<Exception> { repo.listar() }
            error.message shouldBe "Error del servidor (500)"
        }
    }

    "listar sin red no falla y deja lo que hay en Room" {
        coEvery { api.listar(any()) } throws IOException("sin red")

        runTest {
            repo.listar(4)
            coVerify(exactly = 0) { dao.insertar(any()) }
        }
    }

    // ---------- GUARDAR (POST /reservas) ----------

    "guardar crea la reserva en el servidor y la guarda en Room con su id" {
        coEvery { api.crear(any()) } returns reservaDto(11)
        coEvery { dao.insertar(any()) } returns 11L

        runTest {
            repo.guardar(arriendo) shouldBe 11L
            coVerify { api.crear(match { it.horaInicio == "10:00" && it.fecha == "2026-12-15" }) }
            coVerify { dao.insertar(match { it.id == 11 && it.monto == 24000 }) }
        }
    }

    "guardar con horario ocupado muestra el mensaje de ms-reservas" {
        coEvery { api.crear(any()) } throws errorHttp(400, "Ese horario ya está ocupado en Salón multiuso")

        runTest {
            val error = shouldThrow<Exception> { repo.guardar(arriendo) }
            error.message shouldBe "Ese horario ya está ocupado en Salón multiuso"
            coVerify(exactly = 0) { dao.insertar(any()) }
        }
    }

    "guardar sin red guarda la solicitud solo en Room" {
        coEvery { api.crear(any()) } throws IOException("sin red")
        coEvery { dao.insertar(arriendo) } returns 1L

        runTest {
            repo.guardar(arriendo) shouldBe 1L
        }
    }

    // ---------- CAMBIAR ESTADO (PATCH /reservas/{id}/estado) ----------

    "cambiarEstado aprueba en el servidor y actualiza Room" {
        coEvery { api.cambiarEstado(11, any()) } returns reservaDto(11, EstadoArriendo.APROBADO)
        coEvery { dao.insertar(any()) } returns 11L

        runTest {
            repo.cambiarEstado(11, EstadoArriendo.APROBADO)
            coVerify { dao.insertar(match { it.estado == EstadoArriendo.APROBADO }) }
        }
    }

    "cambiarEstado con error del servidor muestra su mensaje" {
        coEvery { api.cambiarEstado(any(), any()) } throws errorHttp(404, "Reserva no encontrada")

        runTest {
            val error = shouldThrow<Exception> { repo.cambiarEstado(99, EstadoArriendo.RECHAZADO) }
            error.message shouldBe "Reserva no encontrada"
        }
    }

    "cambiarEstado sin red cambia el estado solo en Room" {
        coEvery { api.cambiarEstado(any(), any()) } throws IOException("sin red")
        coEvery { dao.cambiarEstado(11, EstadoArriendo.RECHAZADO) } just Runs

        runTest {
            repo.cambiarEstado(11, EstadoArriendo.RECHAZADO)
            coVerify { dao.cambiarEstado(11, EstadoArriendo.RECHAZADO) }
        }
    }

    // ---------- ELIMINAR (DELETE /reservas/{id}) ----------

    "eliminar borra en el servidor y en Room" {
        coEvery { api.eliminar(11) } just Runs
        coEvery { dao.eliminarPorId(11) } just Runs

        runTest {
            repo.eliminar(11)
            coVerify { api.eliminar(11) }
            coVerify { dao.eliminarPorId(11) }
        }
    }

    "eliminar una reserva que no estaba en el servidor (404) la borra igual de Room" {
        coEvery { api.eliminar(5) } throws errorHttp(404)
        coEvery { dao.eliminarPorId(5) } just Runs

        runTest {
            repo.eliminar(5)
            coVerify { dao.eliminarPorId(5) }
        }
    }

    "eliminar con otro error del servidor no borra de Room" {
        coEvery { api.eliminar(5) } throws errorHttp(500)

        runTest {
            shouldThrow<Exception> { repo.eliminar(5) }
            coVerify(exactly = 0) { dao.eliminarPorId(any()) }
        }
    }

    "eliminar sin red borra solo de Room" {
        coEvery { api.eliminar(5) } throws IOException("sin red")
        coEvery { dao.eliminarPorId(5) } just Runs

        runTest {
            repo.eliminar(5)
            coVerify { dao.eliminarPorId(5) }
        }
    }

    // ---------- CONSULTAS EN ROOM ----------

    "hayChoque es true solo si Room encuentra un arriendo en ese horario" {
        val fecha = LocalDate.of(2026, 12, 15)
        coEvery { dao.contarChoques("Salón multiuso", fecha, any(), any()) } returns 1
        coEvery { dao.contarChoques("Cancha techada", fecha, any(), any()) } returns 0

        runTest {
            repo.hayChoque("Salón multiuso", fecha, LocalTime.of(11, 0), LocalTime.of(13, 0)) shouldBe true
            repo.hayChoque("Cancha techada", fecha, LocalTime.of(11, 0), LocalTime.of(13, 0)) shouldBe false
        }
    }

    "las listas, la búsqueda y la actualización usan Room" {
        every { dao.observarTodos() } returns flowOf(listOf(arriendo))
        every { dao.observarPorUsuario(4) } returns flowOf(listOf(arriendo))
        coEvery { dao.buscarPorId(1) } returns arriendo
        coEvery { dao.actualizar(arriendo) } just Runs

        runTest {
            repo.observarTodos().first() shouldBe listOf(arriendo)
            repo.observarPorUsuario(4).first() shouldBe listOf(arriendo)
            repo.buscarPorId(1) shouldBe arriendo
            repo.actualizar(arriendo)
            coVerify { dao.actualizar(arriendo) }
        }
    }
})
