package com.example.juntavecinosapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.juntavecinosapp.ui.components.BarraSuperior
import com.example.juntavecinosapp.ui.components.CampoClave
import com.example.juntavecinosapp.ui.components.CampoValidado
import com.example.juntavecinosapp.ui.utils.Vibracion
import com.example.juntavecinosapp.viewmodel.EventoFormulario
import com.example.juntavecinosapp.viewmodel.RecuperarClaveViewModel
import com.example.juntavecinosapp.viewmodel.RecuperarFormState

/** Recuperar clave en dos pasos: pedir el código y elegir una clave nueva. */
@Composable
fun RecuperarClaveScreen(
    viewModel: RecuperarClaveViewModel,
    onVolver: () -> Unit
) {
    val form by viewModel.form.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.eventos.collect { evento ->
            when (evento) {
                EventoFormulario.Guardado -> Vibracion.exito(context)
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
        topBar = { BarraSuperior(titulo = "Recuperar clave", onVolver = onVolver) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            // Al pasar del paso 1 al 2, el formulario entra deslizándose
            AnimatedContent(
                targetState = form.codigoEnviado,
                transitionSpec = {
                    (fadeIn(tween(250)) + slideInHorizontally(tween(250)) { it / 6 }) togetherWith
                            fadeOut(tween(120))
                },
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(24.dp),
                label = "pasoRecuperar"
            ) { codigoEnviado ->
                if (codigoEnviado) PasoClaveNueva(form, viewModel) else PasoCorreo(form, viewModel)
            }
        }
    }

    if (form.claveCambiada) {
        AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
            title = { Text("Clave actualizada") },
            text = { Text("Ya puedes iniciar sesión con tu clave nueva.") },
            confirmButton = { TextButton(onClick = onVolver) { Text("Iniciar sesión") } }
        )
    }
}

@Composable
private fun PasoCorreo(form: RecuperarFormState, viewModel: RecuperarClaveViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("¿Olvidaste tu clave?", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Escribe el correo de tu cuenta y te enviaremos un código de 6 números.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CampoValidado(
            valor = form.correo,
            onValorChange = viewModel::onCorreoChange,
            etiqueta = "Correo",
            error = form.errorCorreo,
            iconoInicial = Icons.Filled.Email,
            tipoTeclado = KeyboardType.Email,
            capitalizacion = KeyboardCapitalization.None
        )
        BotonCarga("Enviar código", form.cargando, viewModel::enviarCodigo)
    }
}

@Composable
private fun PasoClaveNueva(form: RecuperarFormState, viewModel: RecuperarClaveViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Crea una clave nueva", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Si ${form.correo.trim()} tiene una cuenta, le llegará un código que vence en 10 minutos.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        CampoValidado(
            valor = form.codigo,
            onValorChange = viewModel::onCodigoChange,
            etiqueta = "Código",
            error = form.errorCodigo,
            iconoInicial = Icons.Filled.Pin,
            tipoTeclado = KeyboardType.Number
        )
        CampoClave(
            valor = form.clave,
            onValorChange = viewModel::onClaveChange,
            etiqueta = "Clave nueva",
            error = form.errorClave
        )
        CampoClave(
            valor = form.confirmar,
            onValorChange = viewModel::onConfirmarChange,
            etiqueta = "Repite la clave nueva",
            error = form.errorConfirmar
        )
        BotonCarga("Cambiar clave", form.cargando, viewModel::cambiarClave)
        TextButton(
            onClick = viewModel::cambiarCorreo,
            enabled = !form.cargando,
            modifier = Modifier.fillMaxWidth()
        ) { Text("No me llegó el código") }
    }
}

@Composable
private fun BotonCarga(texto: String, cargando: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !cargando,
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        if (cargando) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current
            )
        } else {
            Text(texto)
        }
    }
}
