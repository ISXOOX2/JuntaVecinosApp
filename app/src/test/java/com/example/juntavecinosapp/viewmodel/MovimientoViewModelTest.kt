package com.example.juntavecinosapp.viewmodel

import com.example.juntavecinosapp.data.model.IndicadorValor
import com.example.juntavecinosapp.data.model.Indicadores
import com.example.juntavecinosapp.data.remote.IndicadoresApiService
import com.example.juntavecinosapp.data.remote.RetrofitInstance
import com.example.juntavecinosapp.data.repository.MovimientoRepository
import com.example.juntavecinosapp.model.Movimiento
import com.example.juntavecinosapp.model.TipoMovimiento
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException

private fun gasto(id: Int, monto: Long) = Movimiento(
    id = id, tipo = TipoMovimiento.GASTO, concepto = "Gasto $id", monto = monto,
    fecha = 1_764_000_000_000, persona = "Ferretería", uriComprobante = "content://boleta/$id"
)

@OptIn(ExperimentalCoroutinesApi::class)
class MovimientoViewModelTest : StringSpec({

    lateinit var repo: MovimientoRepository
    lateinit var indicadoresApi: IndicadoresApiService
    lateinit var vm: MovimientoViewModel

    // 7 gastos: en Transparencia solo se muestran los 5 más recientes
    val gastos = (1..7).map { gasto(it, it * 1000L) }

    fun crearViewModel() {
        vm = MovimientoViewModel(repo)
    }

    // Llena el formulario de un pago correcto
    fun llenarPagoValido() {
        vm.iniciarFormulario(TipoMovimiento.PAGO)
        vm.onConceptoChange("  Cuota de noviembre ")
        vm.onMontoChange("15000")
        vm.onPersonaChange("Vecino Prueba")
        vm.onComprobanteChange("content://comprobante/1")
    }

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())

        // Repositorio simulado: entradas $100.000 y salidas $40.000
        repo = mockk()
        every { repo.movimientos } returns flowOf(gastos)
        every { repo.movimientosPorTipo(any()) } returns flowOf(gastos)
        every { repo.totalEntradas } returns flowOf(100_000L)
        every { repo.totalSalidas } returns flowOf(40_000L)
        every { repo.totalPorTipo(TipoMovimiento.PAGO) } returns flowOf(70_000L)
        every { repo.totalPorTipo(TipoMovimiento.INGRESO) } returns flowOf(30_000L)

        // API externa simulada (el ViewModel carga la UF y el dólar al crearse)
        indicadoresApi = mockk()
        coEvery { indicadoresApi.obtenerIndicadores() } returns
            Indicadores(uf = IndicadorValor(39_500.0), dolar = IndicadorValor(950.0))
        mockkObject(RetrofitInstance)
        every { RetrofitInstance.indicadoresApi } returns indicadoresApi
    }

    afterTest {
        Dispatchers.resetMain()
        unmockkAll()
    }

    // ---------- API EXTERNA (mindicador.cl) ----------

    "al abrir Transparencia se cargan la UF y el dólar" {
        crearViewModel()

        vm.uf.value shouldBe 39_500.0
        vm.dolar.value shouldBe 950.0
        vm.errorIndicadores.value shouldBe null
    }

    "si mindicador.cl falla se muestra el mensaje de error" {
        coEvery { indicadoresApi.obtenerIndicadores() } throws IOException("sin red")
        crearViewModel()

        vm.uf.value shouldBe null
        vm.errorIndicadores.value shouldBe "No se pudieron cargar los indicadores"
    }

    // ---------- TOTALES DE TRANSPARENCIA ----------

    "el saldo y el porcentaje gastado se calculan con las entradas y salidas" {
        crearViewModel()

        runTest {
            vm.totalEntradas.first { it > 0 } shouldBe 100_000L
            vm.totalSalidas.first { it > 0 } shouldBe 40_000L
            // first { } espera hasta que el StateFlow tenga el valor calculado
            vm.balance.first { it == 60_000L } shouldBe 60_000L
            vm.porcentajeGastado.first { it == 0.4f } shouldBe 0.4f
            vm.totalPagos.first { it > 0 } shouldBe 70_000L
            vm.totalIngresos.first { it > 0 } shouldBe 30_000L
        }
    }

    "sin entradas pero con gastos el porcentaje gastado queda al 100%" {
        every { repo.totalEntradas } returns flowOf(0L)
        crearViewModel()

        runTest {
            vm.porcentajeGastado.first { it == 1f } shouldBe 1f
        }
    }

    "en Transparencia solo se muestran los 5 últimos gastos" {
        crearViewModel()

        runTest {
            vm.ultimosGastos.first { it.isNotEmpty() }.size shouldBe 5
        }
    }

    "el filtro del historial pide al repositorio solo ese tipo" {
        crearViewModel()

        runTest {
            vm.filtrarPor(TipoMovimiento.GASTO)
            vm.filtro.value shouldBe TipoMovimiento.GASTO
            vm.movimientos.first { it.isNotEmpty() } shouldBe gastos
            vm.filtrarPor(null)
            vm.filtro.value shouldBe null
        }
    }

    // ---------- VALIDACIONES DEL FORMULARIO ----------

    "formulario vacío muestra los errores y no guarda" {
        crearViewModel()

        runTest {
            vm.iniciarFormulario(TipoMovimiento.PAGO)
            vm.guardar()

            val f = vm.form.value
            f.errorConcepto shouldBe "Ingresa el concepto"
            f.errorMonto shouldBe "Ingresa el monto"
            f.errorPersona shouldBe "Ingresa el nombre del vecino"
            f.errorComprobante shouldBe "Adjunta una foto del comprobante"
            vm.eventos.first() shouldBe EventoFormulario.Invalido
            coVerify(exactly = 0) { repo.insertar(any()) }
        }
    }

    "el monto acepta solo números entre 1 y 100 millones" {
        crearViewModel()

        vm.onMontoChange("12.500abc")
        vm.form.value.monto shouldBe "12500"
        vm.form.value.errorMonto shouldBe null
        vm.onMontoChange("0")
        vm.form.value.errorMonto shouldBe "El monto debe ser mayor a 0"
        vm.onMontoChange("200000000")
        vm.form.value.errorMonto shouldBe "El monto no puede superar los 100 millones"
    }

    "concepto, persona, fecha y descripción se validan" {
        crearViewModel()

        vm.onConceptoChange("ab")
        vm.form.value.errorConcepto shouldBe "El concepto debe tener al menos 3 caracteres"
        vm.onConceptoChange("a".repeat(61))
        vm.form.value.errorConcepto shouldBe "El concepto no puede superar los 60 caracteres"

        vm.onPersonaChange("Al")
        vm.form.value.errorPersona shouldBe "Debe tener al menos 3 caracteres"

        vm.onFechaChange(System.currentTimeMillis() + 86_400_000L)
        vm.form.value.errorFecha shouldBe "La fecha no puede ser futura"

        vm.onDescripcionChange("a".repeat(201))
        vm.form.value.errorDescripcion shouldBe "La descripción no puede superar los 200 caracteres"
    }

    "en un gasto se pide el proveedor y en un ingreso la persona es opcional" {
        crearViewModel()

        vm.iniciarFormulario(TipoMovimiento.GASTO)
        vm.onPersonaChange("")
        vm.form.value.errorPersona shouldBe "Ingresa el proveedor"

        vm.onTipoChange(TipoMovimiento.INGRESO)
        vm.onPersonaChange("")
        vm.form.value.errorPersona shouldBe null
    }

    "el comprobante es obligatorio y se puede marcar un error de la cámara" {
        crearViewModel()

        vm.onComprobanteChange(null)
        vm.form.value.errorComprobante shouldBe "Adjunta una foto del comprobante"
        vm.onComprobanteError("No se pudo abrir la cámara")
        vm.form.value.errorComprobante shouldBe "No se pudo abrir la cámara"
        // al cambiar el tipo se vuelve a revisar el comprobante
        vm.onTipoChange(TipoMovimiento.GASTO)
        vm.form.value.errorComprobante shouldBe "Adjunta una foto del comprobante"
    }

    // ---------- GUARDAR ----------

    "un pago válido se guarda y el formulario queda limpio" {
        coEvery { repo.insertar(any()) } returns 20L
        crearViewModel()

        runTest {
            llenarPagoValido()
            vm.guardar()

            vm.eventos.first() shouldBe EventoFormulario.Guardado
            coVerify {
                repo.insertar(match {
                    it.tipo == TipoMovimiento.PAGO && it.monto == 15000L &&
                        it.concepto == "Cuota de noviembre"   // sin espacios extra
                })
            }
            vm.form.value.concepto shouldBe ""
            vm.form.value.tipo shouldBe TipoMovimiento.PAGO
        }
    }

    "si ms-finanzas rechaza el movimiento se muestra su mensaje" {
        coEvery { repo.insertar(any()) } throws Exception("El monto debe ser mayor a 0")
        crearViewModel()

        runTest {
            llenarPagoValido()
            vm.guardar()

            vm.eventos.first() shouldBe EventoFormulario.Error("El monto debe ser mayor a 0")
            vm.form.value.guardando shouldBe false
        }
    }

    // ---------- ELIMINAR Y SINCRONIZAR ----------

    "eliminar borra el movimiento y avisa si el servidor falla" {
        val g1 = gastos[0]
        val g2 = gastos[1]
        coEvery { repo.eliminar(g1) } just Runs
        coEvery { repo.eliminar(g2) } throws Exception("No se pudo eliminar")
        crearViewModel()

        runTest {
            vm.eliminar(g1)
            coVerify { repo.eliminar(g1) }

            vm.eliminar(g2)
            vm.eventos.first() shouldBe EventoFormulario.Error("No se pudo eliminar")
        }
    }

    "listar sincroniza con ms-finanzas y no falla si hay error" {
        coEvery { repo.listar() } just Runs
        crearViewModel()

        runTest {
            vm.listar()
            coVerify { repo.listar() }
        }

        coEvery { repo.listar() } throws Exception("Error del servidor (500)")
        runTest { vm.listar() }
    }

    "reintentar vuelve a cargar los indicadores después de un error" {
        coEvery { indicadoresApi.obtenerIndicadores() } throws IOException("sin red")
        crearViewModel()
        vm.errorIndicadores.value shouldBe "No se pudieron cargar los indicadores"

        coEvery { indicadoresApi.obtenerIndicadores() } returns
            Indicadores(uf = IndicadorValor(41_558.04), dolar = IndicadorValor(1_023.86))
        vm.cargarIndicadores()
        vm.errorIndicadores.value shouldBe null
        vm.uf.value shouldBe 41_558.04
    }
})
