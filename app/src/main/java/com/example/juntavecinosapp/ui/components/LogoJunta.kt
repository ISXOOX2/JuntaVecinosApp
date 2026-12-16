package com.example.juntavecinosapp.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.example.juntavecinosapp.R
import com.example.juntavecinosapp.ui.theme.Petroleo

/** Logo de la junta: tres vecinos bajo un mismo techo. Usa el mismo dibujo que el ícono de la app. */
@Composable
fun LogoJunta(tamano: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(tamano)
            .clip(RoundedCornerShape(percent = 26))
            .background(Petroleo),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = "Logo de la Junta de Vecinos Zaror",
            // El dibujo trae margen para el ícono del teléfono; aquí se agranda para aprovechar el espacio
            modifier = Modifier.requiredSize(tamano * 1.35f)
        )
    }
}
