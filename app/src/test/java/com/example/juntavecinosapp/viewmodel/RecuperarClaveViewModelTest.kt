package com.example.juntavecinosapp.viewmodel

import com.example.juntavecinosapp.data.repository.UsuarioRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class RecuperarClaveViewModelTest : StringSpec({

    lateinit var repo: UsuarioRepository
    lateinit var vm: RecuperarClaveViewModel

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repo = mockk()
        vm = RecuperarClaveViewModel(repo)
    }

    afterTest { Dispatchers.resetMain() }

    fun llenarPaso2() {
        vm.onCodigoChange("123456")
        vm.onClaveChange("nueva123")
        vm.onConfirmarChange("nueva123")
    }

    "un correo inválido no pide el código" {
        runTest {
            vm.onCorreoChange("sin-arroba")
            vm.enviarCodigo()

            vm.form.value.errorCorreo shouldBe "Escribe un correo válido (ej: nombre@correo.cl)"
            vm.form.value.codigoEnviado shouldBe false
            vm.eventos.first() shouldBe EventoFormulario.Invalido
            coVerify(exactly = 0) { repo.solicitarCodigo(any()) }
        }
    }

    "con un correo válido se pide el código y se pasa al paso 2" {
        coEvery { repo.solicitarCodigo("ana@junta.cl") } just Runs

        runTest {
            vm.onCorreoChange(" Ana@Junta.cl ")
            vm.enviarCodigo()

            vm.form.value.codigoEnviado shouldBe true
            vm.form.value.cargando shouldBe false
        }
    }

    "sin conexión se queda en el paso 1 y avisa" {
        coEvery { repo.solicitarCodigo(any()) } throws Exception("No hay conexión con el servidor. Intenta de nuevo.")

        runTest {
            vm.onCorreoChange("ana@junta.cl")
            vm.enviarCodigo()

            vm.form.value.codigoEnviado shouldBe false
            vm.form.value.cargando shouldBe false
            vm.eventos.first() shouldBe
                EventoFormulario.Error("No hay conexión con el servidor. Intenta de nuevo.")
        }
    }

    "el paso 2 valida código, clave y confirmación" {
        runTest {
            vm.cambiarClave()
            vm.form.value.errorCodigo shouldBe "Ingresa el código"
            vm.form.value.errorClave shouldBe "Crea una clave"
            vm.form.value.errorConfirmar shouldBe "Repite la clave"

            // el código solo acepta 6 números
            vm.onCodigoChange("12a3")
            vm.form.value.codigo shouldBe "123"
            vm.form.value.errorCodigo shouldBe "El código tiene 6 números"
            vm.onCodigoChange("12345678")
            vm.form.value.codigo shouldBe "123456"

            vm.onClaveChange("nueva123")
            vm.onConfirmarChange("nueva124")
            vm.form.value.errorConfirmar shouldBe "Las claves no coinciden"
            vm.onClaveChange("nueva124")
            vm.form.value.errorConfirmar shouldBe null
            coVerify(exactly = 0) { repo.restablecerClave(any(), any(), any()) }
        }
    }

    "con los datos correctos cambia la clave" {
        coEvery { repo.restablecerClave("ana@junta.cl", "123456", "nueva123") } just Runs

        runTest {
            vm.onCorreoChange("ana@junta.cl")
            llenarPaso2()
            vm.cambiarClave()

            vm.form.value.claveCambiada shouldBe true
            vm.eventos.first() shouldBe EventoFormulario.Guardado
        }
    }

    "un código incorrecto muestra el mensaje del servidor" {
        coEvery { repo.restablecerClave(any(), any(), any()) } throws Exception("El código no es válido o ya venció")

        runTest {
            vm.onCorreoChange("ana@junta.cl")
            llenarPaso2()
            vm.cambiarClave()

            vm.form.value.claveCambiada shouldBe false
            vm.eventos.first() shouldBe EventoFormulario.Error("El código no es válido o ya venció")
        }
    }

    "cambiarCorreo vuelve al paso 1 y conserva el correo" {
        coEvery { repo.solicitarCodigo(any()) } just Runs

        runTest {
            vm.onCorreoChange("ana@junta.cl")
            vm.enviarCodigo()
            llenarPaso2()
            vm.cambiarCorreo()

            vm.form.value shouldBe RecuperarFormState(correo = "ana@junta.cl")
        }
    }
})
