package com.example.juntavecinosapp.viewmodel

import com.example.juntavecinosapp.data.model.UsuarioDto
import com.example.juntavecinosapp.data.repository.UsuarioRepository
import com.example.juntavecinosapp.model.Rol
import com.example.juntavecinosapp.model.RolUsuario
import com.example.juntavecinosapp.model.Usuario
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class UsuariosViewModelTest : StringSpec({

    lateinit var repo: UsuarioRepository
    lateinit var vm: UsuariosViewModel

    val admin = Usuario(id = 9, nombre = "Admin", correo = "admin@junta.cl", clave = "admin123", rol = RolUsuario.ADMIN)
    val vecino = UsuarioDto(1, "Vecino", "vecino@junta.cl", RolUsuario.VECINO, true)
    val ana = UsuarioDto(2, "ana", "ana@junta.cl", RolUsuario.DIRECTIVA, true)

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repo = mockk()
        coEvery { repo.listarUsuarios() } returns listOf(vecino, ana)
        vm = UsuariosViewModel(repo)
    }

    afterTest { Dispatchers.resetMain() }

    "cargar muestra los usuarios ordenados por nombre" {
        vm.cargar()
        vm.estado.value shouldBe UsuariosUiState(usuarios = listOf(ana, vecino))
    }

    "si falla la carga se muestra el mensaje" {
        coEvery { repo.listarUsuarios() } throws Exception("No hay conexión con el servidor. Intenta de nuevo.")
        vm.cargar()
        vm.estado.value.cargando shouldBe false
        vm.estado.value.error shouldBe "No hay conexión con el servidor. Intenta de nuevo."
    }

    "el administrador cambia el rol y la lista se actualiza" {
        val cambiado = vecino.copy(rol = RolUsuario.TESORERIA)
        coEvery { repo.cambiarRol(1, RolUsuario.TESORERIA) } returns cambiado

        runTest {
            vm.cargar()
            vm.cambiarRol(admin, 1, Rol.Tesoreria)
            vm.estado.value.usuarios shouldBe listOf(ana, cambiado)
            vm.eventos.first() shouldBe EventoFormulario.Guardado
        }
    }

    "el administrador desactiva una cuenta" {
        coEvery { repo.cambiarActivo(1, false) } returns vecino.copy(activo = false)

        runTest {
            vm.cargar()
            vm.cambiarActivo(admin, 1, false)
            vm.estado.value.usuarios.first { it.id == 1 }.activo shouldBe false
        }
    }

    "quien no es administrador no puede modificar usuarios" {
        runTest {
            vm.cambiarRol(admin.copy(rol = RolUsuario.DIRECTIVA), 1, Rol.Administrador)
            vm.eventos.first() shouldBe EventoFormulario.Error("Solo el administrador puede modificar usuarios")
            coVerify(exactly = 0) { repo.cambiarRol(any(), any()) }
        }
    }

    "el administrador no puede modificar su propia cuenta" {
        runTest {
            vm.cambiarActivo(admin, admin.id, false)
            vm.eventos.first() shouldBe EventoFormulario.Error("No puedes modificar tu propia cuenta")
            coVerify(exactly = 0) { repo.cambiarActivo(any(), any()) }
        }
    }

    "si ms-admin rechaza el cambio se muestra su mensaje y la lista no cambia" {
        coEvery { repo.cambiarRol(any(), any()) } throws Exception("Debe quedar al menos un administrador activo")

        runTest {
            vm.cargar()
            vm.cambiarRol(admin, 1, Rol.Directiva)
            vm.estado.value.usuarios shouldBe listOf(ana, vecino)
            vm.eventos.first() shouldBe EventoFormulario.Error("Debe quedar al menos un administrador activo")
        }
    }
})
