package com.example.juntavecinosapp.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.juntavecinosapp.data.model.UsuarioDto
import com.example.juntavecinosapp.model.Rol
import com.example.juntavecinosapp.model.Usuario
import com.example.juntavecinosapp.ui.components.BarraSuperior
import com.example.juntavecinosapp.ui.utils.Vibracion
import com.example.juntavecinosapp.viewmodel.EventoFormulario
import com.example.juntavecinosapp.viewmodel.UsuariosViewModel

/** Gestión de usuarios (administrador): cambiar el rol y activar o desactivar cuentas. */
@Composable
fun UsuariosScreen(
    viewModel: UsuariosViewModel,
    administrador: Usuario,
    onVolver: () -> Unit
) {
    val estado by viewModel.estado.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Usuario elegido en cada diálogo; null = diálogo cerrado
    var cambiandoRol by remember { mutableStateOf<UsuarioDto?>(null) }
    var cambiandoActivo by remember { mutableStateOf<UsuarioDto?>(null) }

    LaunchedEffect(Unit) { viewModel.cargar() }

    LaunchedEffect(Unit) {
        viewModel.eventos.collect { evento ->
            when (evento) {
                EventoFormulario.Guardado -> {
                    Vibracion.exito(context)
                    snackbarHostState.showSnackbar("Usuario actualizado")
                }
                EventoFormulario.Invalido -> Vibracion.error(context)
                is EventoFormulario.Error -> {
                    Vibracion.error(context)
                    snackbarHostState.showSnackbar(evento.mensaje)
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = { BarraSuperior(titulo = "Usuarios", onVolver = onVolver) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            val error = estado.error
            when {
                estado.cargando && estado.usuarios.isEmpty() ->
                    CircularProgressIndicator(modifier = Modifier.padding(48.dp))

                error != null && estado.usuarios.isEmpty() ->
                    ErrorCarga(mensaje = error, onReintentar = viewModel::cargar)

                else -> LazyColumn(
                    modifier = Modifier.widthIn(max = 700.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(estado.usuarios, key = { it.id }) { usuario ->
                        TarjetaUsuario(
                            usuario = usuario,
                            esMiCuenta = usuario.id == administrador.id,
                            onCambiarRol = { cambiandoRol = usuario },
                            onCambiarActivo = { cambiandoActivo = usuario },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    cambiandoRol?.let { usuario ->
        DialogoRol(
            usuario = usuario,
            onConfirmar = { rol ->
                viewModel.cambiarRol(administrador, usuario.id, rol)
                cambiandoRol = null
            },
            onCancelar = { cambiandoRol = null }
        )
    }

    cambiandoActivo?.let { usuario ->
        val desactivar = usuario.activo != false
        AlertDialog(
            onDismissRequest = { cambiandoActivo = null },
            title = { Text(if (desactivar) "¿Desactivar cuenta?" else "¿Activar cuenta?") },
            text = {
                Text(
                    if (desactivar) "${usuario.nombre} no podrá iniciar sesión hasta que la actives de nuevo."
                    else "${usuario.nombre} podrá volver a iniciar sesión."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.cambiarActivo(administrador, usuario.id, !desactivar)
                    cambiandoActivo = null
                }) { Text(if (desactivar) "Desactivar" else "Activar") }
            },
            dismissButton = {
                TextButton(onClick = { cambiandoActivo = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun TarjetaUsuario(
    usuario: UsuarioDto,
    esMiCuenta: Boolean,
    onCambiarRol: () -> Unit,
    onCambiarActivo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activo = usuario.activo != false
    Card(modifier = modifier.fillMaxWidth().animateContentSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = usuario.nombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = usuario.email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = Rol.desde(usuario.rol).nombre,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (!activo) {
                Text(
                    text = "Cuenta desactivada",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(12.dp))
            if (esMiCuenta) {
                Text(
                    text = "Esta es tu cuenta",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onCambiarRol, modifier = Modifier.weight(1f)) {
                        Text("Cambiar rol")
                    }
                    OutlinedButton(onClick = onCambiarActivo, modifier = Modifier.weight(1f)) {
                        Text(if (activo) "Desactivar" else "Activar")
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogoRol(
    usuario: UsuarioDto,
    onConfirmar: (Rol) -> Unit,
    onCancelar: () -> Unit
) {
    val rolActual = Rol.desde(usuario.rol)
    var elegido by remember { mutableStateOf(rolActual) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Rol de ${usuario.nombre}") },
        text = {
            Column {
                Rol.todos.forEach { rol ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = elegido == rol,
                                role = Role.RadioButton,
                                onClick = { elegido = rol }
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = elegido == rol, onClick = null)
                        Text(rol.nombre)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirmar(elegido) }, enabled = elegido != rolActual) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

@Composable
private fun ErrorCarga(mensaje: String, onReintentar: () -> Unit) {
    Column(
        modifier = Modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = mensaje,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        Button(onClick = onReintentar) { Text("Reintentar") }
    }
}
