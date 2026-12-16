package com.fastpos.app.ui.componentes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

private val ANCHO_DIFUMINADO = 44.dp

/**
 * Fila de filtros que termina donde termina el resto del contenido.
 * Las fichas se desvanecen al llegar al límite, y solo del lado donde quedan más por ver.
 * @param fondo el color que hay detrás de la fila: con él se pinta el desvanecido, que así no necesita otra capa.
 */
@Composable
fun FilaDeslizable(margen: Dp, modifier: Modifier = Modifier, fondo: Color = Tema.colores.fondo, contenido: LazyListScope.() -> Unit) {
    val estado = rememberLazyListState()
    val antes by animateFloatAsState(if (estado.canScrollBackward) 1f else 0f, tween(Movimiento.CORTO), label = "antes")
    val despues by animateFloatAsState(if (estado.canScrollForward) 1f else 0f, tween(Movimiento.CORTO), label = "despues")
    LazyRow(
        modifier.padding(horizontal = margen).drawWithContent {
            drawContent()
            val ancho = ANCHO_DIFUMINADO.toPx()
            val borde = Size(ancho, size.height)
            val nada = fondo.copy(alpha = 0f)
            if (antes > 0f) drawRect(Brush.horizontalGradient(listOf(fondo, nada), 0f, ancho), size = borde, alpha = antes)
            if (despues > 0f) {
                val x = size.width - ancho
                drawRect(Brush.horizontalGradient(listOf(nada, fondo), x, size.width), Offset(x, 0f), borde, despues)
            }
        },
        estado,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = contenido,
    )
}
