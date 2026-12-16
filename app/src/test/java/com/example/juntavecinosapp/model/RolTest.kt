package com.example.juntavecinosapp.model

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class RolTest : StringSpec({

    "hay 4 roles y ninguno tiene los mismos permisos que otro" {
        Rol.todos.size shouldBe 4
        Rol.todos.map { it.permisos }.toSet().size shouldBe 4
    }

    "solo el administrador gestiona usuarios y solo tesorería registra movimientos" {
        Rol.todos.filter { it.puede(Permiso.GESTIONAR_USUARIOS) } shouldBe listOf(Rol.Administrador)
        Rol.todos.filter { it.puede(Permiso.REGISTRAR_MOVIMIENTOS) } shouldBe listOf(Rol.Tesoreria)
    }

    "desde devuelve el rol del código y Vecino si no lo conoce" {
        Rol.desde(RolUsuario.ADMIN) shouldBe Rol.Administrador
        Rol.desde("OTRO") shouldBe Rol.Vecino
        Rol.desde(null) shouldBe Rol.Vecino
    }
})
