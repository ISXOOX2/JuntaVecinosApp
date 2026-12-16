package com.example.juntavecinosapp.viewmodel

/**
 * Reglas que comparten el login, el registro y la recuperación de clave.
 * Funciones puras: devuelven el mensaje de error o null si está bien.
 */
object ValidadorUsuario {

    private val REGEX_CORREO = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    const val LARGO_CODIGO = 6

    fun correo(valor: String): String? {
        val correo = valor.trim()
        return when {
            correo.isEmpty() -> "Ingresa tu correo"
            !REGEX_CORREO.matches(correo) -> "Escribe un correo válido (ej: nombre@correo.cl)"
            else -> null
        }
    }

    fun claveNueva(valor: String): String? = when {
        valor.isEmpty() -> "Crea una clave"
        valor.length < 6 -> "La clave debe tener al menos 6 caracteres"
        valor.length > 30 -> "La clave es demasiado larga"
        !valor.any { it.isLetter() } || !valor.any { it.isDigit() } ->
            "La clave debe combinar letras y números"
        else -> null
    }

    fun confirmacion(clave: String, confirmar: String): String? = when {
        confirmar.isEmpty() -> "Repite la clave"
        clave != confirmar -> "Las claves no coinciden"
        else -> null
    }

    fun codigo(valor: String): String? = when {
        valor.isEmpty() -> "Ingresa el código"
        valor.length != LARGO_CODIGO -> "El código tiene $LARGO_CODIGO números"
        else -> null
    }
}
