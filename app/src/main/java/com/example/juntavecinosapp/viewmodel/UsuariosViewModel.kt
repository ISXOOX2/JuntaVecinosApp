package com.example.juntavecinosapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.juntavecinosapp.data.model.UsuarioDto
import com.example.juntavecinosapp.data.repository.UsuarioRepository
import com.example.juntavecinosapp.model.Permiso
import com.example.juntavecinosapp.model.Rol
import com.example.juntavecinosapp.model.Usuario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UsuariosUiState(
    val usuarios: List<UsuarioDto> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null
)

/** Gestión de usuarios: solo la usa el administrador. */
class UsuariosViewModel(
    private val repository: UsuarioRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(UsuariosUiState())
    val estado: StateFlow<UsuariosUiState> = _estado.asStateFlow()

    private val _eventos = Channel<EventoFormulario>(Channel.BUFFERED)
    val eventos: Flow<EventoFormulario> = _eventos.receiveAsFlow()

    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val usuarios = repository.listarUsuarios().sortedBy { it.nombre.lowercase() }
                _estado.value = UsuariosUiState(usuarios = usuarios)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update {
                    it.copy(cargando = false, error = e.message ?: "No se pudieron cargar los usuarios")
                }
            }
        }
    }

    fun cambiarRol(quien: Usuario, id: Int, nuevoRol: Rol) =
        modificar(quien, id) { repository.cambiarRol(id, nuevoRol.codigo) }

    fun cambiarActivo(quien: Usuario, id: Int, activo: Boolean) =
        modificar(quien, id) { repository.cambiarActivo(id, activo) }

    /** Revisa las reglas, guarda en ms-admin y reemplaza al usuario en la lista. */
    private fun modificar(quien: Usuario, id: Int, accion: suspend () -> UsuarioDto) {
        val error = when {
            !Rol.desde(quien.rol).puede(Permiso.GESTIONAR_USUARIOS) ->
                "Solo el administrador puede modificar usuarios"
            quien.id == id -> "No puedes modificar tu propia cuenta"
            else -> null
        }
        if (error != null) {
            _eventos.trySend(EventoFormulario.Error(error))
            return
        }
        viewModelScope.launch {
            try {
                val actualizado = accion()
                _estado.update { estado ->
                    estado.copy(usuarios = estado.usuarios.map { if (it.id == id) actualizado else it })
                }
                _eventos.send(EventoFormulario.Guardado)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _eventos.send(EventoFormulario.Error(e.message ?: "No se pudo guardar el cambio"))
            }
        }
    }
}

class UsuariosViewModelFactory(
    private val repository: UsuarioRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(UsuariosViewModel::class.java))
        return UsuariosViewModel(repository) as T
    }
}
