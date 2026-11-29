package com.example.juntavecinosapp.data.repository

import com.example.juntavecinosapp.data.local.MovimientoDao
import com.example.juntavecinosapp.data.model.MovimientoDto
import com.example.juntavecinosapp.data.model.ResumenDto
import com.example.juntavecinosapp.data.remote.FinanzasApiService
import com.example.juntavecinosapp.data.remote.RetrofitInstance
import com.example.juntavecinosapp.model.Movimiento
import com.example.juntavecinosapp.model.TipoMovimiento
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

// Error HTTP como el que responde ms-finanzas: {"status":400,"message":"..."}
private fun errorHttp(codigo: Int, mensaje: String = "") = HttpException(
    Response.error<Any>(
        codigo,
        (if (mensaje.isEmpty()) "" else """{"status":$codigo,"message":"$mensaje"}""")
            .toResponseBody("application/json".toMediaType())
    )
)

// Pago de ejemplo (datos ficticios)
private val pago = Movimiento(
    tipo = TipoMovimiento.PAGO,
    concepto = "Cuota de noviembre",
    monto = 15000,
    fecha = 1_764_000_000_000,
    persona = "Vecino Prueba",
    uriComprobante = "content://comprobante/1"
)

// Así responde ms-finanzas
private fun movimientoDto(id: Int) = MovimientoDto(
    id = id,
    tipo = TipoMovimiento.PAGO,
    concepto = "Cuota de noviembre",
    monto = 15000,
    fecha = 1_764_000_000_000,
    persona = null,
    descripcion = null
)

class MovimientoRepositoryTest : StringSpec({

    lateinit var api: FinanzasApiService
    lateinit var dao: MovimientoDao
    lateinit var repo: MovimientoRepository

    beforeTest {
        api = mockk()
        dao = mockk()
        // El repositorio lee estas listas y totales de Room al crearse
        every { dao.obtenerTodos() } returns flowOf(listOf(pago))
        every { dao.totalEntradas() } returns flowOf(null)   // tabla vacía: SUM da null
        every { dao.totalSalidas() } returns flowOf(8000L)
        mockkObject(RetrofitInstance)
        every { RetrofitInstance.finanzasApi } returns api
        repo = MovimientoRepository(dao)
    }

    afterTest { unmockkAll() }

    // ---------- LISTAR (GET /movimientos) ----------

    "listar guarda en Room los movimientos de ms-finanzas" {
        coEvery { api.listar() } returns listOf(movimientoDto(1), movimientoDto(2))
        coEvery { dao.insertar(any()) } returns 1L

        runTest {
            repo.listar()

            coVerify(exactly = 2) { dao.insertar(any()) }
            // persona y descripción null del servidor quedan como texto vacío
            coVerify { dao.insertar(match { it.id == 1 && it.persona == "" && it.descripcion == "" }) }
        }
    }

    "listar con error del servidor avisa con el código" {
        coEvery { api.listar() } throws errorHttp(500)

        runTest {
            val error = shouldThrow<Exception> { repo.listar() }
            error.message shouldBe "Error del servidor (500)"
        }
    }

    "listar sin red no falla y deja lo que hay en Room" {
        coEvery { api.listar() } throws IOException("sin red")

        runTest {
            repo.listar()
            coVerify(exactly = 0) { dao.insertar(any()) }
        }
    }

    // ---------- INSERTAR (POST /movimientos) ----------

    "insertar guarda en el servidor y en Room con el id del servidor" {
        coEvery { api.crear(any()) } returns movimientoDto(20)
        coEvery { dao.insertar(any()) } returns 20L

        runTest {
            repo.insertar(pago) shouldBe 20L
            coVerify { api.crear(match { it.id == null && it.monto == 15000L }) }
            coVerify { dao.insertar(match { it.id == 20 }) }
        }
    }

    "insertar con datos inválidos muestra el mensaje de ms-finanzas" {
        coEvery { api.crear(any()) } throws errorHttp(400, "El monto debe ser mayor a 0")

        runTest {
            val error = shouldThrow<Exception> { repo.insertar(pago) }
            error.message shouldBe "El monto debe ser mayor a 0"
        }
    }

    "insertar sin red guarda solo en Room" {
        coEvery { api.crear(any()) } throws IOException("sin red")
        coEvery { dao.insertar(pago) } returns 3L

        runTest {
            repo.insertar(pago) shouldBe 3L
        }
    }

    // ---------- ELIMINAR (DELETE /movimientos/{id}) ----------

    "eliminar borra en el servidor y en Room" {
        val guardado = pago.copy(id = 20)
        coEvery { api.eliminar(20) } just Runs
        coEvery { dao.eliminar(guardado) } just Runs

        runTest {
            repo.eliminar(guardado)
            coVerify { api.eliminar(20) }
            coVerify { dao.eliminar(guardado) }
        }
    }

    "eliminar un movimiento que no estaba en el servidor (404) lo borra igual de Room" {
        val local = pago.copy(id = 5)
        coEvery { api.eliminar(5) } throws errorHttp(404)
        coEvery { dao.eliminar(local) } just Runs

        runTest {
            repo.eliminar(local)
            coVerify { dao.eliminar(local) }
        }
    }

    "eliminar con otro error del servidor no borra de Room" {
        val local = pago.copy(id = 5)
        coEvery { api.eliminar(5) } throws errorHttp(500)

        runTest {
            shouldThrow<Exception> { repo.eliminar(local) }
            coVerify(exactly = 0) { dao.eliminar(any()) }
        }
    }

    "eliminar sin red borra solo de Room" {
        val local = pago.copy(id = 5)
        coEvery { api.eliminar(5) } throws IOException("sin red")
        coEvery { dao.eliminar(local) } just Runs

        runTest {
            repo.eliminar(local)
            coVerify { dao.eliminar(local) }
        }
    }

    // ---------- RESUMEN (GET /movimientos/resumen) ----------

    "resumen devuelve los totales calculados por ms-finanzas" {
        val resumen = ResumenDto(totalIngresos = 50000, totalGastos = 20000, saldo = 30000)
        coEvery { api.resumen() } returns resumen

        runTest {
            repo.resumen() shouldBe resumen
        }
    }

    // ---------- LISTAS Y TOTALES DE ROOM ----------

    "los totales vacíos de Room se muestran como 0" {
        runTest {
            repo.totalEntradas.first() shouldBe 0L
            repo.totalSalidas.first() shouldBe 8000L
        }
    }

    "las listas, filtros y búsquedas usan Room" {
        every { dao.obtenerPorTipo(TipoMovimiento.PAGO) } returns flowOf(listOf(pago))
        every { dao.obtenerPorRango(0L, 10L) } returns flowOf(emptyList())
        every { dao.totalPorTipo(TipoMovimiento.GASTO) } returns flowOf(null)
        coEvery { dao.obtenerPorId(1) } returns pago
        coEvery { dao.actualizar(pago) } just Runs

        runTest {
            repo.movimientos.first() shouldBe listOf(pago)
            repo.movimientosPorTipo(TipoMovimiento.PAGO).first() shouldBe listOf(pago)
            repo.movimientosPorRango(0L, 10L).first() shouldBe emptyList()
            repo.totalPorTipo(TipoMovimiento.GASTO).first() shouldBe 0L
            repo.obtenerPorId(1) shouldBe pago
            repo.actualizar(pago)
            coVerify { dao.actualizar(pago) }
        }
    }
})
