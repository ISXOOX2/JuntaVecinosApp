package com.example.juntavecinosapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ColoresClaros = lightColorScheme(
    primary = Petroleo,
    onPrimary = Color.White,
    primaryContainer = PetroleoClaro,
    onPrimaryContainer = PetroleoOscuro,
    inversePrimary = PetroleoNoche,
    secondary = Verde,
    onSecondary = Color.White,
    secondaryContainer = VerdeClaro,
    onSecondaryContainer = VerdeOscuro,
    tertiary = Terracota,
    onTertiary = Color.White,
    tertiaryContainer = TerracotaClaro,
    onTertiaryContainer = TerracotaOscuro,
    background = Papel,
    onBackground = Tinta,
    surface = Papel,
    onSurface = Tinta,
    surfaceVariant = PapelTarjeta,
    onSurfaceVariant = TintaSuave,
    surfaceTint = Petroleo,
    inverseSurface = NocheTarjeta,
    inverseOnSurface = Luna,
    outline = Borde,
    outlineVariant = BordeSuave,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PapelMedio,
    surfaceContainer = PapelMedio,
    surfaceContainerHigh = PapelMedio,
    surfaceContainerHighest = PapelTarjeta
)

private val ColoresOscuros = darkColorScheme(
    primary = PetroleoNoche,
    onPrimary = PetroleoOscuro,
    primaryContainer = Petroleo,
    onPrimaryContainer = PetroleoClaro,
    inversePrimary = Petroleo,
    secondary = VerdeNoche,
    onSecondary = VerdeOscuro,
    secondaryContainer = Verde,
    onSecondaryContainer = VerdeClaro,
    tertiary = TerracotaNoche,
    onTertiary = TerracotaOscuro,
    tertiaryContainer = Terracota,
    onTertiaryContainer = TerracotaClaro,
    background = Noche,
    onBackground = Luna,
    surface = Noche,
    onSurface = Luna,
    surfaceVariant = NocheTarjeta,
    onSurfaceVariant = LunaSuave,
    surfaceTint = PetroleoNoche,
    inverseSurface = Luna,
    inverseOnSurface = Tinta,
    outline = BordeNoche,
    outlineVariant = BordeSuaveNoche,
    surfaceContainerLowest = Noche,
    surfaceContainerLow = NocheMedia,
    surfaceContainer = NocheMedia,
    surfaceContainerHigh = NocheMedia,
    surfaceContainerHighest = NocheTarjeta
)

/**
 * Tema de la app. No usa los colores dinámicos de Android 12+ para que
 * la identidad de la junta sea la misma en todos los teléfonos.
 */
@Composable
fun JuntaVecinosAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ColoresOscuros else ColoresClaros,
        typography = Typography,
        content = content
    )
}
