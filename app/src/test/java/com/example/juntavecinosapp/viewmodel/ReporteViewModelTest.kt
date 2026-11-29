package com.example.juntavecinosapp.viewmodel

import com.example.juntavecinosapp.data.repository.MovimientoRepository
import com.example.juntavecinosapp.model.Movimiento
import com.example.juntavecinosapp.model.TipoMovimiento
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private fun movimiento(id: Int, tipo: String, monto: Long) = Movimiento(
    id = id, tipo = tipo, concepto = "Movimiento $id", monto = monto,
    fecha = System.currentTimeMillis()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReporteViewModelTest : StringSpec({

    lateinit var repo: MovimientoRepository
    lateinit var vm: ReporteViewModel

    // Un pago de $30.000, un ingreso de $20.000 y dos gastos ($10.000 y $5.000)
    val movimientos = listOf(
        movimiento(1, TipoMovimiento.PAGO, 30_000),
        movimiento(2, TipoMovimiento.INGRESO, 20_000),
        movimiento(3, TipoMovimiento.GASTO, 10_000),
        movimiento(4, TipoMovimiento.GASTO, 5_000)
    )

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repo = mockk()
        every { repo.movimientos } returns flowOf(movimientos)
        every { repo.movimientosPorRango(any(), any()) } returns flowOf(movimientos)
        vm = ReporteViewModel(repo)
    }

    afterTest { Dispatchers.resetMain() }

    "el reporte del mes calcula entradas, gastos y saldo" {
        runTest {
            // first { } espera hasta que el reporte tenga los movimientos
            val r = vm.reporte.first { it.cantidad == 4 }

            r.totalPagos shouldBe 30_000L
            r.totalIngresos shouldBe 20_000L
            r.entradas shouldBe 50_000L
            r.salidas shouldBe 15_000L
            r.balance shouldBe 35_000L
            r.gastoMayor?.monto shouldBe 10_000L
            // barras del gráfico: la mayor queda al 100%
            r.fraccionEntradas shouldBe 1f
            r.fraccionSalidas shouldBe 0.3f
            r.etiquetaPeriodo shouldNotBe "Todo el historial"
            verify { repo.movimientosPorRango(any(), any()) }
        }
    }

    "el mes anterior también filtra por rango de fechas" {
        runTest {
            vm.elegirPeriodo(PeriodoReporte.MES_ANTERIOR)
            val r = vm.reporte.first { it.periodo == PeriodoReporte.MES_ANTERIOR && it.cantidad == 4 }
            r.etiquetaPeriodo shouldNotBe ""
        }
    }

    "el periodo Todo usa todo el historial" {
        runTest {
            vm.elegirPeriodo(PeriodoReporte.HISTORICO)
            val r = vm.reporte.first { it.periodo == PeriodoReporte.HISTORICO && it.cantidad == 4 }

            r.etiquetaPeriodo shouldBe "Todo el historial"
            verify { repo.movimientos }
        }
    }

    "sin movimientos el reporte queda en cero" {
        every { repo.movimientosPorRango(any(), any()) } returns flowOf(emptyList())
        vm = ReporteViewModel(repo)

        runTest {
            val r = vm.reporte.first { it.etiquetaPeriodo.isNotEmpty() }
            r.cantidad shouldBe 0
            r.balance shouldBe 0L
            r.fraccionEntradas shouldBe 0f
            r.gastoMayor shouldBe null
        }
    }

    "el resumen para compartir incluye el periodo y los movimientos" {
        runTest {
            vm.elegirPeriodo(PeriodoReporte.HISTORICO)
            vm.reporte.first { it.periodo == PeriodoReporte.HISTORICO && it.cantidad == 4 }

            val resumen = vm.generarResumen()
            resumen shouldContain "Reporte financiero - Junta de Vecinos"
            resumen shouldContain "Periodo: Todo el historial"
            resumen shouldContain "Movimientos registrados: 4"
        }
    }

    "si los gastos superan las entradas el saldo sale negativo" {
        every { repo.movimientos } returns flowOf(
            listOf(movimiento(1, TipoMovimiento.PAGO, 5_000), movimiento(2, TipoMovimiento.GASTO, 8_000))
        )
        vm = ReporteViewModel(repo)

        runTest {
            vm.elegirPeriodo(PeriodoReporte.HISTORICO)
            val r = vm.reporte.first { it.periodo == PeriodoReporte.HISTORICO && it.cantidad == 2 }

            r.balance shouldBe -3_000L
            vm.generarResumen() shouldContain "Saldo del periodo: -$"
        }
    }

    "listar sincroniza con ms-finanzas y no falla si hay error" {
        coEvery { repo.listar() } just Runs

        runTest {
            vm.listar()
            coVerify { repo.listar() }
        }

        coEvery { repo.listar() } throws Exception("Error del servidor (500)")
        runTest { vm.listar() }
    }
})
