package com.example.juntavecinosapp.viewmodel

import com.example.juntavecinosapp.data.repository.UsuarioRepository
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
class AuthViewModelTest : StringSpec({

    lateinit var repo: UsuarioRepository
    lateinit var vm: AuthViewModel

    // viewModelScope usa Dispatchers.Main: en los tests lo cambiamos por uno de prueba
    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repo = mockk()
        vm = AuthViewModel(repo)
    }

    afterTest { Dispatchers.resetMain() }

    // ---------- LOGIN ----------

    "login con campos vacíos muestra los errores y no llama al repositorio" {
        runTest {
            vm.iniciarSesion()

            vm.login.value.errorCorreo shouldBe "Ingresa tu correo"
            vm.login.value.errorClave shouldBe "Ingresa tu clave"
            vm.eventos.first() shouldBe EventoFormulario.Invalido
            coVerify(exactly = 0) { repo.iniciarSesion(any(), any()) }
        }
    }

    "login con correo sin formato muestra el error" {
        vm.onLoginCorreoChange("vecino.junta.cl")
        vm.login.value.errorCorreo shouldBe "Escribe un correo válido (ej: nombre@correo.cl)"
    }

    "login correcto guarda el usuario que inició sesión" {
        val usuario = Usuario(id = 1, nombre = "Vecino", correo = "vecino@junta.cl", clave = "vecino123")
        coEvery { repo.iniciarSesion("vecino@junta.cl", "vecino123") } returns usuario

        runTest {
            // el correo se limpia: sin espacios y en minúsculas
            vm.onLoginCorreoChange("  Vecino@Junta.cl ")
            vm.onLoginClaveChange("vecino123")
            vm.iniciarSesion()

            vm.usuarioActual.value shouldBe usuario
            vm.eventos.first() shouldBe EventoFormulario.Guardado
            vm.login.value shouldBe LoginFormState()
        }
    }

    "login con correo o clave que no existen muestra el mensaje" {
        coEvery { repo.iniciarSesion(any(), any()) } returns null

        runTest {
            vm.onLoginCorreoChange("nadie@junta.cl")
            vm.onLoginClaveChange("clave123")
            vm.iniciarSesion()

            vm.login.value.errorGeneral shouldBe "Correo o clave incorrectos"
            vm.usuarioActual.value shouldBe null
            vm.eventos.first() shouldBe EventoFormulario.Invalido
        }
    }

    "login con error de ms-admin muestra el mensaje del servidor" {
        coEvery { repo.iniciarSesion(any(), any()) } throws Exception("Credenciales incorrectas")

        runTest {
            vm.onLoginCorreoChange("vecino@junta.cl")
            vm.onLoginClaveChange("mala123")
            vm.iniciarSesion()

            vm.login.value.errorGeneral shouldBe "Credenciales incorrectas"
            vm.login.value.cargando shouldBe false
        }
    }

    // ---------- REGISTRO ----------

    "registro valida nombre, correo, clave y confirmación" {
        vm.onRegistroNombreChange("")
        vm.registro.value.errorNombre shouldBe "Ingresa tu nombre"
        vm.onRegistroNombreChange("Al")
        vm.registro.value.errorNombre shouldBe "El nombre debe tener al menos 3 letras"
        vm.onRegistroNombreChange("Ana123")
        vm.registro.value.errorNombre shouldBe "Usa solo letras y espacios"
        vm.onRegistroNombreChange("Ana Pérez")
        vm.registro.value.errorNombre shouldBe null

        vm.onRegistroCorreoChange("")
        vm.registro.value.errorCorreo shouldBe "Ingresa tu correo"

        vm.onRegistroClaveChange("abc")
        vm.registro.value.errorClave shouldBe "La clave debe tener al menos 6 caracteres"
        vm.onRegistroClaveChange("abcdefg")
        vm.registro.value.errorClave shouldBe "La clave debe combinar letras y números"
        vm.onRegistroClaveChange("clave123")
        vm.registro.value.errorClave shouldBe null

        vm.onRegistroConfirmarChange("")
        vm.registro.value.errorConfirmar shouldBe "Repite la clave"
        vm.onRegistroConfirmarChange("clave124")
        vm.registro.value.errorConfirmar shouldBe "Las claves no coinciden"
        // si cambia la clave, se vuelve a comparar con la confirmación
        vm.onRegistroClaveChange("clave124")
        vm.registro.value.errorConfirmar shouldBe null
    }

    "registro con errores no llama al repositorio" {
        runTest {
            vm.registrar()

            vm.registro.value.tieneErrores shouldBe true
            vm.eventos.first() shouldBe EventoFormulario.Invalido
            coVerify(exactly = 0) { repo.registrar(any()) }
        }
    }

    "registro correcto crea la cuenta siempre como VECINO" {
        coEvery { repo.buscarPorCorreo("ana@junta.cl") } returns null
        coEvery { repo.registrar(any()) } returns 10L

        runTest {
            vm.onRegistroNombreChange("Ana Pérez")
            vm.onRegistroCorreoChange("Ana@Junta.cl")
            vm.onRegistroClaveChange("clave123")
            vm.onRegistroConfirmarChange("clave123")
            vm.registrar()

            vm.usuarioActual.value?.id shouldBe 10
            vm.usuarioActual.value?.rol shouldBe RolUsuario.VECINO
            vm.eventos.first() shouldBe EventoFormulario.Guardado
            coVerify { repo.registrar(match { it.correo == "ana@junta.cl" && it.rol == RolUsuario.VECINO }) }
        }
    }

    "registro con un correo que ya existe muestra el error" {
        coEvery { repo.buscarPorCorreo("ana@junta.cl") } returns
            Usuario(id = 3, nombre = "Ana", correo = "ana@junta.cl", clave = "clave123")

        runTest {
            vm.onRegistroNombreChange("Ana Pérez")
            vm.onRegistroCorreoChange("ana@junta.cl")
            vm.onRegistroClaveChange("clave123")
            vm.onRegistroConfirmarChange("clave123")
            vm.registrar()

            vm.registro.value.errorCorreo shouldBe "Este correo ya está registrado"
            coVerify(exactly = 0) { repo.registrar(any()) }
        }
    }

    "registro con error de ms-admin envía el mensaje del servidor" {
        coEvery { repo.buscarPorCorreo(any()) } returns null
        coEvery { repo.registrar(any()) } throws Exception("El correo ya está registrado")

        runTest {
            vm.onRegistroNombreChange("Ana Pérez")
            vm.onRegistroCorreoChange("ana@junta.cl")
            vm.onRegistroClaveChange("clave123")
            vm.onRegistroConfirmarChange("clave123")
            vm.registrar()

            vm.eventos.first() shouldBe EventoFormulario.Error("El correo ya está registrado")
            vm.registro.value.cargando shouldBe false
        }
    }

    // ---------- SESIÓN ----------

    "cerrarSesion y limpiarFormularios dejan todo como al inicio" {
        val usuario = Usuario(id = 1, nombre = "Vecino", correo = "vecino@junta.cl", clave = "vecino123")
        coEvery { repo.iniciarSesion(any(), any()) } returns usuario

        runTest {
            vm.onLoginCorreoChange("vecino@junta.cl")
            vm.onLoginClaveChange("vecino123")
            vm.iniciarSesion()
            vm.cerrarSesion()
            vm.onRegistroNombreChange("Al")
            vm.limpiarFormularios()

            vm.usuarioActual.value shouldBe null
            vm.login.value shouldBe LoginFormState()
            vm.registro.value shouldBe RegistroFormState()
        }
    }

    // ---------- PERFIL ----------

    "editar perfil guarda los datos limpios y actualiza la sesión" {
        val usuario = Usuario(id = 1, nombre = "Vecino", correo = "vecino@junta.cl", clave = "vecino123")
        val editado = usuario.copy(nombre = "Ana Pérez", correo = "ana@junta.cl")
        coEvery { repo.iniciarSesion(any(), any()) } returns usuario
        coEvery { repo.actualizarPerfil(usuario, "Ana Pérez", "ana@junta.cl") } returns editado

        runTest {
            vm.onLoginCorreoChange("vecino@junta.cl")
            vm.onLoginClaveChange("vecino123")
            vm.iniciarSesion()
            vm.iniciarPerfil()
            vm.perfil.value shouldBe PerfilFormState(nombre = "Vecino", correo = "vecino@junta.cl")

            vm.onPerfilNombreChange(" Ana Pérez ")
            vm.onPerfilCorreoChange("Ana@Junta.cl")
            vm.guardarPerfil()

            vm.usuarioActual.value shouldBe editado
            vm.perfil.value shouldBe PerfilFormState(nombre = "Ana Pérez", correo = "ana@junta.cl")
        }
    }

    "editar perfil con datos inválidos o correo repetido no cambia la sesión" {
        val usuario = Usuario(id = 1, nombre = "Vecino", correo = "vecino@junta.cl", clave = "vecino123")
        coEvery { repo.iniciarSesion(any(), any()) } returns usuario
        coEvery { repo.actualizarPerfil(any(), any(), any()) } throws Exception("Este correo ya está registrado")

        runTest {
            vm.onLoginCorreoChange("vecino@junta.cl")
            vm.onLoginClaveChange("vecino123")
            vm.iniciarSesion()
            vm.eventos.first() shouldBe EventoFormulario.Guardado

            vm.onPerfilNombreChange("Al")
            vm.onPerfilCorreoChange("malo")
            vm.guardarPerfil()
            vm.perfil.value.tieneErrores shouldBe true
            vm.eventos.first() shouldBe EventoFormulario.Invalido
            coVerify(exactly = 0) { repo.actualizarPerfil(any(), any(), any()) }

            vm.onPerfilNombreChange("Ana Pérez")
            vm.onPerfilCorreoChange("directiva@junta.cl")
            vm.guardarPerfil()
            vm.eventos.first() shouldBe EventoFormulario.Error("Este correo ya está registrado")
            vm.perfil.value.cargando shouldBe false
            vm.usuarioActual.value shouldBe usuario
        }
    }
})
