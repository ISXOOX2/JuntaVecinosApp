package com.example.juntavecinosapp.data.repository

import com.example.juntavecinosapp.data.model.IndicadorValor
import com.example.juntavecinosapp.data.model.Indicadores
import com.example.juntavecinosapp.data.remote.IndicadoresApiService
import com.example.juntavecinosapp.data.remote.RetrofitInstance
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import java.io.IOException

class IndicadoresRepositoryTest : StringSpec({

    afterTest { unmockkAll() }

    "obtenerIndicadores devuelve la UF y el dólar de mindicador.cl" {
        // 1. Simulamos la respuesta de la API externa
        val fakeIndicadores = Indicadores(
            uf = IndicadorValor(39_500.0),
            dolar = IndicadorValor(950.0)
        )
        // 2. Creamos un mock del ApiService y lo usamos en RetrofitInstance
        val mockApi = mockk<IndicadoresApiService>()
        coEvery { mockApi.obtenerIndicadores() } returns fakeIndicadores
        mockkObject(RetrofitInstance)
        every { RetrofitInstance.indicadoresApi } returns mockApi
        // 3. Ejecutamos el test
        runTest {
            val result = IndicadoresRepository().obtenerIndicadores()
            result.uf.valor shouldBe 39_500.0
            result.dolar.valor shouldBe 950.0
        }
    }

    "si mindicador.cl no responde el error llega al ViewModel" {
        val mockApi = mockk<IndicadoresApiService>()
        coEvery { mockApi.obtenerIndicadores() } throws IOException("sin red")
        mockkObject(RetrofitInstance)
        every { RetrofitInstance.indicadoresApi } returns mockApi

        runTest {
            shouldThrow<IOException> { IndicadoresRepository().obtenerIndicadores() }
        }
    }
})
