package com.example.juntavecinosapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.juntavecinosapp.model.Rol
import com.example.juntavecinosapp.ui.components.BarraSuperior
import com.example.juntavecinosapp.ui.components.CampoValidado
import com.example.juntavecinosapp.ui.utils.Vibracion
import com.example.juntavecinosapp.viewmodel.AuthViewModel
import com.example.juntavecinosapp.viewmodel.EventoFormulario

/** Mi perfil: cambiar el nombre y el correo de la cuenta. El rol solo lo cambia el administrador. */
@Composable
fun PerfilScreen(
    viewModel: AuthViewModel,
    onVolver: () -> Unit
) {
    val form by viewModel.perfil.collectAsState()
    val usuario by viewModel.usuarioActual.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Carga los datos solo la primera vez, para no perder lo escrito al rotar la pantalla
    var iniciado by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!iniciado) {
            viewModel.iniciarPerfil()
            iniciado = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.eventos.collect { evento ->
            when (evento) {
                EventoFormulario.Guardado -> {
                    Vibracion.exito(context)
                    snackbarHostState.showSnackbar("Perfil actualizado")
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
        topBar = { BarraSuperior(titulo = "Mi perfil", onVolver = onVolver) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Rol: ${Rol.desde(usuario?.rol).nombre}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                CampoValidado(
                    valor = form.nombre,
                    onValorChange = viewModel::onPerfilNombreChange,
                    etiqueta = "Nombre completo",
                    error = form.errorNombre,
                    iconoInicial = Icons.Filled.Person,
                    capitalizacion = KeyboardCapitalization.Words
                )
                CampoValidado(
                    valor = form.correo,
                    onValorChange = viewModel::onPerfilCorreoChange,
                    etiqueta = "Correo",
                    error = form.errorCorreo,
                    iconoInicial = Icons.Filled.Email,
                    tipoTeclado = KeyboardType.Email,
                    capitalizacion = KeyboardCapitalization.None
                )
                Button(
                    onClick = viewModel::guardarPerfil,
                    enabled = !form.cargando,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (form.cargando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current
                        )
                    } else {
                        Text("Guardar cambios")
                    }
                }
            }
        }
    }
}
