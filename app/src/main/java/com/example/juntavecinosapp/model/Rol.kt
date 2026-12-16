package com.example.juntavecinosapp.model

// Lo que se puede hacer desde el menú principal.
enum class Permiso {
    SOLICITAR_ARRIENDO,
    VER_DISPONIBILIDAD,
    VER_TRANSPARENCIA,
    REGISTRAR_MOVIMIENTOS,
    VER_HISTORIAL,
    VER_REPORTE,
    GESTIONAR_USUARIOS
}

/**
 * Rol de un usuario. Cada rol hereda de esta clase y define sus propios permisos
 * (herencia y polimorfismo): la pantalla solo pregunta rol.puede(...).
 */
sealed class Rol(val codigo: String, val nombre: String) {

    abstract val permisos: Set<Permiso>

    fun puede(permiso: Permiso): Boolean = permiso in permisos

    object Vecino : Rol(RolUsuario.VECINO, "Vecino") {
        override val permisos = setOf(
            Permiso.SOLICITAR_ARRIENDO, Permiso.VER_DISPONIBILIDAD, Permiso.VER_TRANSPARENCIA
        )
    }

    object Directiva : Rol(RolUsuario.DIRECTIVA, "Directiva") {
        override val permisos = setOf(
            Permiso.SOLICITAR_ARRIENDO, Permiso.VER_DISPONIBILIDAD, Permiso.VER_TRANSPARENCIA,
            Permiso.VER_HISTORIAL, Permiso.VER_REPORTE
        )
    }

    object Tesoreria : Rol(RolUsuario.TESORERIA, "Tesorería") {
        override val permisos = setOf(
            Permiso.REGISTRAR_MOVIMIENTOS, Permiso.VER_HISTORIAL, Permiso.VER_REPORTE,
            Permiso.VER_TRANSPARENCIA, Permiso.VER_DISPONIBILIDAD
        )
    }

    object Administrador : Rol(RolUsuario.ADMIN, "Administrador") {
        override val permisos = setOf(
            Permiso.GESTIONAR_USUARIOS, Permiso.VER_DISPONIBILIDAD,
            Permiso.VER_TRANSPARENCIA, Permiso.VER_REPORTE
        )
    }

    companion object {
        // "get()" evita usar los objetos antes de que estén creados
        val todos: List<Rol> get() = listOf(Vecino, Directiva, Tesoreria, Administrador)

        /** Un código desconocido se trata como Vecino, el rol con menos permisos. */
        fun desde(codigo: String?): Rol = todos.firstOrNull { it.codigo == codigo } ?: Vecino
    }
}
