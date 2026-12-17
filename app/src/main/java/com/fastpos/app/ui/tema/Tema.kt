package com.fastpos.app.ui.tema

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Paleta del prototipo de la feria (estilos.css). Los textos cumplen contraste AA en los dos modos. */
@Immutable
data class Colores(
    val fondo: Color,
    val tarjeta: Color,
    val relleno: Color,
    val borde: Color,
    val bordeCampo: Color,
    val titulo: Color,
    val texto: Color,
    val azul: Color,
    val azulClaro: Color,
    val accion: Color,
    val verde: Color,
    val verdeClaro: Color,
    val exito: Color,
    val morado: Color,
    val moradoClaro: Color,
    val amarilloClaro: Color,
    val ambar: Color,
    val error: Color,
    val errorClaro: Color,
    val sobreAccion: Color,
    val deshabFondo: Color,
    val deshabTexto: Color,
    val papel: Color,
    val punteado: Color,
)

private val Claros = Colores(
    fondo = Color(0xFFF3F4F7), tarjeta = Color.White, relleno = Color(0xFFF3F4F7),
    borde = Color(0xFFE1E4E9), bordeCampo = Color(0xFF868A92),
    titulo = Color(0xFF2F3237), texto = Color(0xFF52565E),
    azul = Color(0xFF0262BD), azulClaro = Color(0xFFE8F3FE), accion = Color(0xFF0262BD),
    verde = Color(0xFF00703F), verdeClaro = Color(0xFFE4F8EE), exito = Color(0xFF00703F),
    morado = Color(0xFF6B3FC0), moradoClaro = Color(0xFFF1EBFC),
    amarilloClaro = Color(0xFFFFF6DC), ambar = Color(0xFF7A5100),
    error = Color(0xFFC8312B), errorClaro = Color(0xFFFDECEA),
    sobreAccion = Color.White, deshabFondo = Color(0xFFE4E6EA), deshabTexto = Color(0xFF5E626A),
    papel = Color(0xFFFFFDF6), punteado = Color(0xFFCACCD1),
)

private val Oscuros = Colores(
    fondo = Color(0xFF16181C), tarjeta = Color(0xFF23262C), relleno = Color(0xFF2C3037),
    borde = Color(0xFF33373F), bordeCampo = Color(0xFF8B9099),
    titulo = Color(0xFFF1F2F5), texto = Color(0xFFC3C6CD),
    azul = Color(0xFF5AAEFF), azulClaro = Color(0xFF1A2E45), accion = Color(0xFF2470C4),
    verde = Color(0xFF3DD68C), verdeClaro = Color(0xFF143527), exito = Color(0xFF1B7A4C),
    morado = Color(0xFFC4A5FF), moradoClaro = Color(0xFF33284D),
    amarilloClaro = Color(0xFF3A321C), ambar = Color(0xFFFFC845),
    error = Color(0xFFFF8078), errorClaro = Color(0xFF3B2121),
    sobreAccion = Color.White, deshabFondo = Color(0xFF33363D), deshabTexto = Color(0xFFA9ADB5),
    papel = Color(0xFF2A2D33), punteado = Color(0xFF4A4F58),
)

private val LocalColores = staticCompositionLocalOf { Claros }

private val LocalLigero = staticCompositionLocalOf { false }

object Tema {
    /** Equipo modesto: se quitan las animaciones que se repiten en cada tarjeta de una lista. */
    val ligero: Boolean
        @Composable @ReadOnlyComposable get() = LocalLigero.current
    val colores: Colores
        @Composable @ReadOnlyComposable get() = LocalColores.current

    val alto: Dp
        @Composable @ReadOnlyComposable get() = LocalConfiguration.current.screenHeightDp.dp

    /** Teléfono acostado o equipo de mano muy corto: se aprieta todo para que las acciones queden a la vista. */
    val baja: Boolean
        @Composable @ReadOnlyComposable get() = alto < 520.dp

    /** Pantalla angosta o letra del sistema agrandada: un texto de una línea puede no caber. */
    val justa: Boolean
        @Composable @ReadOnlyComposable get() = LocalConfiguration.current.run { screenWidthDp < 400 || fontScale > 1.15f }
}

object Letra {
    private const val CIFRAS = "tnum"
    val pantalla = TextStyle(fontSize = 28.sp, lineHeight = 33.sp, fontWeight = FontWeight.SemiBold)
    val seccion = TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
    val fuerte = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val cuerpo = TextStyle(fontSize = 17.sp, lineHeight = 24.sp)
    val ayuda = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
    val boton = TextStyle(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val precio = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = CIFRAS)
    val total = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = CIFRAS)
    val recibo = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontFamily = FontFamily.Monospace)
}

object Forma {
    val chica = RoundedCornerShape(8.dp)
    val control = RoundedCornerShape(10.dp)
    val tarjeta = RoundedCornerShape(12.dp)
    val pildora = RoundedCornerShape(50)
}

object Movimiento {
    /** La misma curva del prototipo: sale rápido y se asienta con suavidad. */
    val salida = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    const val CORTO = 180
    const val MEDIO = 320
}

@Composable
fun TemaFastPos(oscuro: Boolean, ligero: Boolean, contenido: @Composable () -> Unit) {
    val c = if (oscuro) Oscuros else Claros
    val base = if (oscuro) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(primary = c.azul, background = c.fondo, surface = c.tarjeta, onSurface = c.titulo, error = c.error),
    ) {
        CompositionLocalProvider(
            LocalColores provides c,
            LocalLigero provides ligero,
            LocalContentColor provides c.titulo,
            LocalTextStyle provides Letra.cuerpo,
            content = contenido,
        )
    }
}
