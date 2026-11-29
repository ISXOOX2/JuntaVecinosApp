package com.example.juntavecinosapp.data.repository

import com.example.juntavecinosapp.data.local.UsuarioDao
import com.example.juntavecinosapp.data.model.UsuarioDto
import com.example.juntavecinosapp.data.remote.AdminApiService
import com.example.juntavecinosapp.data.remote.RetrofitInstance
import com.example.juntavecinosapp.model.RolUsuario
import com.example.juntavecinosapp.model.Usuario
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

// Error HTTP como el que responde ms-admin: {"status":400,"message":"..."}
private fun errorHttp(codigo: Int, mensaje: String) = HttpException(
    Response.error<Any>(
        codigo,
        """{"status":$codigo,"message":"$mensaje"}""".toResponseBody("application/json".toMediaType())
    )
)

class UsuarioRepositoryTest : StringSpec({

    // 1. Simulamos el ApiService de ms-admin y el DAO de Room con MockK
    lateinit var api: AdminApiService
    lateinit var dao: UsuarioDao
    lateinit var repo: UsuarioRepository

    beforeTest {
        api = mockk()
        dao = mockk()
        mockkObject(RetrofitInstance)
        every { RetrofitInstance.adminApi } returns api
        repo = UsuarioRepository(dao)
    }

    afterTest { unmockkAll() }

    // ---------- LOGIN ----------

    "iniciarSesion con servidor devuelve el usuario y lo guarda en Room" {
        coEvery { api.login(any()) } returns
            UsuarioDto(id = 5, nombre = "Vecino Prueba", email = "vecino@junta.cl", rol = "VECINO", activo = true)
        coEvery { dao.insertar(any()) } returns 5L

        runTest {
            val usuario = repo.iniciarSesion("vecino@junta.cl", "vecino123")

            usuario?.id shouldBe 5
            usuario?.correo shouldBe "vecino@junta.cl"
            usuario?.rol shouldBe RolUsuario.VECINO
            coVerify { dao.insertar(match { it.id == 5 && it.clave == "vecino123" }) }
        }
    }

    "iniciarSesion con clave incorrecta muestra el mensaje del servidor" {
        coEvery { api.login(any()) } throws errorHttp(400, "Credenciales incorrectas")

        runTest {
            val error = shouldThrow<Exception> { repo.iniciarSesion("vecino@junta.cl", "mala123") }
            error.message shouldBe "Credenciales incorrectas"
        }
    }

    "iniciarSesion sin red busca el usuario en Room" {
        val local = Usuario(id = 1, nombre = "Vecino", correo = "vecino@junta.cl", clave = "vecino123")
        coEvery { api.login(any()) } throws IOException("sin red")
        coEvery { dao.iniciarSesion("vecino@junta.cl", "vecino123") } returns local

        runTest {
            repo.iniciarSesion("vecino@junta.cl", "vecino123") shouldBe local
        }
    }

    // ---------- REGISTRO ----------

    "registrar con servidor guarda el usuario con el id que asignó ms-admin" {
        val nuevo = Usuario(nombre = "Ana Pérez", correo = "ana@junta.cl", clave = "clave123")
        coEvery { api.registrar(any()) } returns
            UsuarioDto(id = 7, nombre = "Ana Pérez", email = "ana@junta.cl", rol = null, activo = true)
        coEvery { dao.insertar(any()) } returns 7L

        runTest {
            repo.registrar(nuevo) shouldBe 7L
            // rol null en la respuesta queda como VECINO
            coVerify { dao.insertar(match { it.id == 7 && it.rol == RolUsuario.VECINO }) }
        }
    }

    "registrar con correo repetido muestra el mensaje del servidor" {
        val nuevo = Usuario(nombre = "Ana Pérez", correo = "ana@junta.cl", clave = "clave123")
        coEvery { api.registrar(any()) } throws errorHttp(400, "El correo ya está registrado")

        runTest {
            val error = shouldThrow<Exception> { repo.registrar(nuevo) }
            error.message shouldBe "El correo ya está registrado"
        }
    }

    "registrar sin red guarda el usuario solo en Room" {
        val nuevo = Usuario(nombre = "Ana Pérez", correo = "ana@junta.cl", clave = "clave123")
        coEvery { api.registrar(any()) } throws IOException("sin red")
        coEvery { dao.insertar(nuevo) } returns 3L

        runTest {
            repo.registrar(nuevo) shouldBe 3L
        }
    }

    // ---------- BÚSQUEDAS EN ROOM ----------

    "buscarPorCorreo y buscarPorId consultan Room" {
        val local = Usuario(id = 2, nombre = "Directiva", correo = "directiva@junta.cl", clave = "directiva123")
        coEvery { dao.buscarPorCorreo("directiva@junta.cl") } returns local
        coEvery { dao.buscarPorId(2) } returns local

        runTest {
            repo.buscarPorCorreo("directiva@junta.cl") shouldBe local
            repo.buscarPorId(2) shouldBe local
        }
    }
})
