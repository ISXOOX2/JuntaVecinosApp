package com.example.juntavecinosapp.viewmodel

import com.example.juntavecinosapp.data.repository.ArriendoRepository
import com.example.juntavecinosapp.model.Arriendo
import com.example.juntavecinosapp.model.EstadoArriendo
import com.example.juntavecinosapp.model.RolUsuario
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class ArriendoViewModelTest : StringSpec({

    lateinit var repo: ArriendoRepository
    lateinit var vm: ArriendoViewModel

    // Una fecha válida: dentro de 3 días (ni pasada ni a más de 6 meses)
    val fechaValida: LocalDate = LocalDate.now().plusDays(3)

    // Llena el formulario con datos correctos: Salón multiuso de 10:00 a 12:00
    fun llenarFormularioValido() {
        vm.onDependenciaChange("Salón multiuso")
        vm.onFechaChange(fechaValida)
        vm.onHoraInicioChange(LocalTime.of(10, 0))
        vm.onHoraFinChange(LocalTime.of(12, 0))
        vm.onMotivoChange("  Reunión de vecinos del pasaje  ")
    }

    fun arriendoGuardado(estado: String) = Arriendo(
        id = 1, usuarioId = 4, dependencia = "Salón multiuso", fecha = fechaValida,
        horaInicio = LocalTime.of(10, 0), horaFin = LocalTime.of(12, 0),
        motivo = "Reunión de vecinos del pasaje", monto = 24000, estado = estado
    )

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repo = mockk()
        every { repo.observarTodos() } returns flowOf(emptyList())
        vm = ArriendoViewModel(repo)
    }

    afterTest { Dispatchers.resetMain() }

    // ---------- VALIDACIONES DEL FORMULARIO ----------

    "formulario vacío muestra todos los errores y no guarda" {
        runTest {
            vm.solicitar(usuarioId = 4)

            val f = vm.form.value
            f.errorDependencia shouldBe "Elige una dependencia"
            f.errorFecha shouldBe "Elige una fecha"
            f.errorHoraInicio shouldBe "Elige la hora de inicio"
            f.errorHoraFin shouldBe "Elige la hora de término"
            f.errorMotivo shouldBe "Cuéntanos el motivo (mínimo 10 caracteres)"
            vm.eventos.first() shouldBe EventoFormulario.Invalido
            coVerify(exactly = 0) { repo.guardar(any()) }
        }
    }

    "el monto estimado se calcula con la tarifa por hora" {
        llenarFormularioValido()
        // Salón multiuso: $12.000 por hora x 2 horas
        vm.form.value.montoEstimado shouldBe 24000
    }

    "la fecha no puede ser pasada ni a más de 6 meses" {
        vm.onFechaChange(LocalDate.now().minusDays(1))
        vm.form.value.errorFecha shouldBe "La fecha no puede ser pasada"
        vm.onFechaChange(LocalDate.now().plusMonths(7))
        vm.form.value.errorFecha shouldBe "Solo se puede reservar con hasta 6 meses de anticipación"
        vm.onFechaChange(fechaValida)
        vm.form.value.errorFecha shouldBe null
    }

    "el horario debe estar entre las 08:00 y las 22:00" {
        vm.onFechaChange(fechaValida)
        vm.onHoraInicioChange(LocalTime.of(7, 0))
        vm.form.value.errorHoraInicio shouldBe "La sede abre a las 08:00"
        vm.onHoraInicioChange(LocalTime.of(22, 0))
        vm.form.value.errorHoraInicio shouldBe "La hora de inicio debe ser antes de las 22:00"
        vm.onHoraFinChange(LocalTime.of(22, 30))
        vm.form.value.errorHoraFin shouldBe "La sede cierra a las 22:00"
    }

    "el arriendo dura entre 1 y 8 horas" {
        vm.onFechaChange(fechaValida)
        vm.onHoraInicioChange(LocalTime.of(10, 0))
        vm.onHoraFinChange(LocalTime.of(9, 0))
        vm.form.value.errorHoraFin shouldBe "Debe ser posterior a la hora de inicio"
        vm.onHoraFinChange(LocalTime.of(10, 30))
        vm.form.value.errorHoraFin shouldBe "El arriendo mínimo es de 1 hora"
        vm.onHoraInicioChange(LocalTime.of(9, 0))
        vm.onHoraFinChange(LocalTime.of(18, 0))
        vm.form.value.errorHoraFin shouldBe "El arriendo máximo es de 8 horas"
    }

    "el motivo debe tener entre 10 y 200 caracteres" {
        vm.onMotivoChange("Fiesta")
        vm.form.value.errorMotivo shouldBe "Cuéntanos el motivo (mínimo 10 caracteres)"
        vm.onMotivoChange("a".repeat(201))
        vm.form.value.errorMotivo shouldBe "El motivo es demasiado largo (máximo 200)"
    }

    // ---------- SOLICITAR ----------

    "una solicitud válida se guarda como PENDIENTE" {
        coEvery { repo.hayChoque(any(), any(), any(), any()) } returns false
        coEvery { repo.guardar(any()) } returns 1L

        runTest {
            llenarFormularioValido()
            vm.solicitar(usuarioId = 4)

            vm.eventos.first() shouldBe EventoFormulario.Guardado
            coVerify {
                repo.guardar(match {
                    it.usuarioId == 4 && it.monto == 24000 &&
                        it.estado == EstadoArriendo.PENDIENTE &&
                        it.motivo == "Reunión de vecinos del pasaje"   // sin espacios extra
                })
            }
            vm.form.value shouldBe SolicitudFormState()
        }
    }

    "si el horario ya está ocupado no se guarda" {
        coEvery { repo.hayChoque(any(), any(), any(), any()) } returns true

        runTest {
            llenarFormularioValido()
            vm.solicitar(usuarioId = 4)

            vm.form.value.errorHoraFin shouldBe "Ese horario ya está ocupado en esa dependencia"
            vm.eventos.first() shouldBe EventoFormulario.Invalido
            coVerify(exactly = 0) { repo.guardar(any()) }
        }
    }

    "si ms-reservas rechaza la solicitud se muestra su mensaje" {
        coEvery { repo.hayChoque(any(), any(), any(), any()) } returns false
        coEvery { repo.guardar(any()) } throws Exception("Ese horario ya está ocupado en Salón multiuso")

        runTest {
            llenarFormularioValido()
            vm.solicitar(usuarioId = 4)

            vm.eventos.first() shouldBe EventoFormulario.Error("Ese horario ya está ocupado en Salón multiuso")
            vm.form.value.cargando shouldBe false
        }
    }

    // ---------- APROBAR / RECHAZAR ----------

    "un vecino no puede aprobar solicitudes" {
        runTest {
            vm.resolverSolicitud(1, EstadoArriendo.APROBADO, RolUsuario.VECINO)
            vm.eventos.first() shouldBe EventoFormulario.Error("Solo la directiva puede aprobar o rechazar")
        }
    }

    "solo se puede aprobar o rechazar" {
        runTest {
            vm.resolverSolicitud(1, EstadoArriendo.PENDIENTE, RolUsuario.DIRECTIVA)
            vm.eventos.first() shouldBe EventoFormulario.Error("Estado no válido")
        }
    }

    "la directiva aprueba una solicitud pendiente" {
        coEvery { repo.buscarPorId(1) } returnsMany listOf(
            arriendoGuardado(EstadoArriendo.PENDIENTE),
            arriendoGuardado(EstadoArriendo.APROBADO)
        )
        coEvery { repo.cambiarEstado(1, EstadoArriendo.APROBADO) } just Runs

        runTest {
            vm.resolverSolicitud(1, EstadoArriendo.APROBADO, RolUsuario.DIRECTIVA)

            vm.eventos.first() shouldBe EventoFormulario.Guardado
            vm.detalle.value?.estado shouldBe EstadoArriendo.APROBADO
            coVerify { repo.cambiarEstado(1, EstadoArriendo.APROBADO) }
        }
    }

    "no se puede resolver una solicitud que ya fue resuelta o que no existe" {
        coEvery { repo.buscarPorId(1) } returns arriendoGuardado(EstadoArriendo.RECHAZADO)
        coEvery { repo.buscarPorId(2) } returns null

        runTest {
            vm.resolverSolicitud(1, EstadoArriendo.APROBADO, RolUsuario.DIRECTIVA)
            vm.eventos.first() shouldBe EventoFormulario.Error("Esta solicitud ya fue resuelta")

            vm.resolverSolicitud(2, EstadoArriendo.APROBADO, RolUsuario.DIRECTIVA)
            vm.eventos.first() shouldBe EventoFormulario.Error("No se encontró la solicitud")
            coVerify(exactly = 0) { repo.cambiarEstado(any(), any()) }
        }
    }

    "si el servidor falla al aprobar se muestra el error" {
        coEvery { repo.buscarPorId(1) } returns arriendoGuardado(EstadoArriendo.PENDIENTE)
        coEvery { repo.cambiarEstado(any(), any()) } throws Exception("Reserva no encontrada")

        runTest {
            vm.resolverSolicitud(1, EstadoArriendo.RECHAZADO, RolUsuario.DIRECTIVA)
            vm.eventos.first() shouldBe EventoFormulario.Error("Reserva no encontrada")
        }
    }

    // ---------- ELIMINAR ----------

    "un vecino no puede eliminar arriendos" {
        runTest {
            vm.eliminar(1, RolUsuario.VECINO) {}
            vm.eventos.first() shouldBe EventoFormulario.Error("Solo la directiva puede eliminar")
            coVerify(exactly = 0) { repo.eliminar(any()) }
        }
    }

    "la directiva elimina un arriendo" {
        coEvery { repo.eliminar(1) } just Runs
        var eliminado = false

        runTest {
            vm.eliminar(1, RolUsuario.DIRECTIVA) { eliminado = true }

            eliminado shouldBe true
            vm.detalle.value shouldBe null
        }
    }

    "si el servidor falla al eliminar se muestra el error" {
        coEvery { repo.eliminar(1) } throws Exception("No se pudo eliminar")

        runTest {
            vm.eliminar(1, RolUsuario.DIRECTIVA) {}
            vm.eventos.first() shouldBe EventoFormulario.Error("No se pudo eliminar")
        }
    }

    // ---------- LISTAS Y DETALLE ----------

    "listar sincroniza con ms-reservas y no falla si hay error" {
        coEvery { repo.listar(4) } just Runs
        coEvery { repo.listar(null) } throws Exception("Error del servidor (500)")

        runTest {
            vm.listar(4)
            vm.listar()
            coVerify { repo.listar(4) }
        }
    }

    "cargarDetalle y arriendosDe leen los datos del repositorio" {
        val arriendo = arriendoGuardado(EstadoArriendo.PENDIENTE)
        coEvery { repo.buscarPorId(1) } returns arriendo
        every { repo.observarPorUsuario(4) } returns flowOf(listOf(arriendo))

        runTest {
            vm.cargarDetalle(1)
            vm.detalle.value shouldBe arriendo
            vm.arriendosDe(4).first() shouldBe listOf(arriendo)
        }
    }
})
