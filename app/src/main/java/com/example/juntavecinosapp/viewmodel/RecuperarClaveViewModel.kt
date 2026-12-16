package com.example.juntavecinosapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.juntavecinosapp.data.repository.UsuarioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Formulario "Recuperar clave". Paso 1: correo. Paso 2: código y clave nueva. */
data class RecuperarFormState(
    val correo: String = "",
    val codigo: String = "",
    val clave: String = "",
    val confirmar: String = "",
    val errorCorreo: String? = null,
    val errorCodigo: String? = null,
    val errorClave: String? = null,
    val errorConfirmar: String? = null,
    val codigoEnviado: Boolean = false,   // true = se muestra el paso 2
    val claveCambiada: Boolean = false,   // true = terminó bien
    val cargando: Boolean = false
) {
    val tieneErrores: Boolean
        get() = listOf(errorCorreo, errorCodigo, errorClave, errorConfirmar).any { it != null }
}

class RecuperarClaveViewModel(
    private val repository: UsuarioRepository
) : ViewModel() {

    private val _form = MutableStateFlow(RecuperarFormState())
    val form: StateFlow<RecuperarFormState> = _form.asStateFlow()

    private val _eventos = Channel<EventoFormulario>(Channel.BUFFERED)
    val eventos: Flow<EventoFormulario> = _eventos.receiveAsFlow()

    fun onCorreoChange(valor: String) = _form.update {
        it.copy(correo = valor, errorCorreo = ValidadorUsuario.correo(valor))
    }

    fun onCodigoChange(valor: String) {
        val limpio = valor.filter { it.isDigit() }.take(ValidadorUsuario.LARGO_CODIGO)
        _form.update { it.copy(codigo = limpio, errorCodigo = ValidadorUsuario.codigo(limpio)) }
    }

    fun onClaveChange(valor: String) = _form.update {
        it.copy(
            clave = valor,
            errorClave = ValidadorUsuario.claveNueva(valor),
            // si ya escribió la confirmación, se vuelve a comparar
            errorConfirmar = if (it.confirmar.isNotEmpty())
                ValidadorUsuario.confirmacion(valor, it.confirmar) else it.errorConfirmar
        )
    }

    fun onConfirmarChange(valor: String) = _form.update {
        it.copy(confirmar = valor, errorConfirmar = ValidadorUsuario.confirmacion(it.clave, valor))
    }

    /** Vuelve al paso 1, por si el correo estaba mal escrito. */
    fun cambiarCorreo() = _form.update { RecuperarFormState(correo = it.correo) }

    /** Paso 1: pide el código. */
    fun enviarCodigo() {
        val actual = _form.value
        if (actual.cargando) return

        val validado = actual.copy(errorCorreo = ValidadorUsuario.correo(actual.correo))
        _form.value = validado
        if (validado.errorCorreo != null) {
            _eventos.trySend(EventoFormulario.Invalido)
            return
        }
        ejecutar("No se pudo enviar el código. Intenta de nuevo.") {
            repository.solicitarCodigo(correoLimpio(actual.correo))
            _form.update { it.copy(codigoEnviado = true) }
        }
    }

    /** Paso 2: valida todo y cambia la clave. */
    fun cambiarClave() {
        val actual = _form.value
        if (actual.cargando) return

        val validado = actual.copy(
            errorCodigo = ValidadorUsuario.codigo(actual.codigo),
            errorClave = ValidadorUsuario.claveNueva(actual.clave),
            errorConfirmar = ValidadorUsuario.confirmacion(actual.clave, actual.confirmar)
        )
        _form.value = validado
        if (validado.tieneErrores) {
            _eventos.trySend(EventoFormulario.Invalido)
            return
        }
        ejecutar("No se pudo cambiar la clave. Intenta de nuevo.") {
            repository.restablecerClave(correoLimpio(actual.correo), actual.codigo, actual.clave)
            _form.update { it.copy(claveCambiada = true) }
            _eventos.send(EventoFormulario.Guardado)
        }
    }

    private fun correoLimpio(correo: String) = correo.trim().lowercase()

    private fun ejecutar(mensajePorDefecto: String, accion: suspend () -> Unit) {
        _form.update { it.copy(cargando = true) }
        viewModelScope.launch {
            try {
                accion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // ej: "El código no es válido o ya venció"
                _eventos.send(EventoFormulario.Error(e.message ?: mensajePorDefecto))
            } finally {
                _form.update { it.copy(cargando = false) }
            }
        }
    }
}

class RecuperarClaveViewModelFactory(
    private val repository: UsuarioRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(RecuperarClaveViewModel::class.java))
        return RecuperarClaveViewModel(repository) as T
    }
}
