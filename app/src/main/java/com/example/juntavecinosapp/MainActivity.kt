package com.example.juntavecinosapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.example.juntavecinosapp.ui.AppNavigation
import com.example.juntavecinosapp.ui.theme.JuntaVecinosAppTheme

class MainActivity : ComponentActivity() {

    // Muestra la ventana del sistema para pedir el permiso de red local
    private val permisoRedLocal =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (!concedido) {
                Toast.makeText(
                    this,
                    "Sin este permiso la app no puede conectarse al servidor",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Solo al abrir la app (no al rotar la pantalla)
        if (savedInstanceState == null) pedirPermisoRedLocal()
        setContent {
            JuntaVecinosAppTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        AppNavigation()
                    }
                }
            }
        }
    }

    // Desde Android 17 (API 37) la app necesita este permiso para llegar a los microservicios.
    // En versiones anteriores no existe, por eso no se pide.
    private fun pedirPermisoRedLocal() {
        if (Build.VERSION.SDK_INT < 37) return
        val concedido = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_LOCAL_NETWORK
        ) == PackageManager.PERMISSION_GRANTED
        if (!concedido) permisoRedLocal.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
}
