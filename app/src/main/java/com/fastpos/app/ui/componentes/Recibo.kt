package com.fastpos.app.ui.componentes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val formatoFecha = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.forLanguageTag("es-EC"))

fun Long.comoFechaHora(): String = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(formatoFecha)
private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
private val formatoDia = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-EC"))
private val formatoDiaConAnio = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-EC"))

fun Long.comoFecha(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
fun Long.comoHora(): String = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(formatoHora)

/** «Hoy», «Ayer» o la fecha; el año solo aparece cuando no es el actual. */
fun LocalDate.comoDia(hoy: LocalDate = LocalDate.now()): String = when {
    this == hoy -> "Hoy"
    this == hoy.minusDays(1) -> "Ayer"
    year == hoy.year -> format(formatoDia).replaceFirstChar { it.uppercase() }
    else -> format(formatoDiaConAnio)
}

fun Long.comoNumeroVenta(): String = "N.º " + toString().padStart(4, '0')

/** Papel con borde de corte en zigzag, como en el prototipo. */
internal object PapelCortado : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val diente = with(density) { 8.dp.toPx() }
        val n = ceil(size.width / (2 * diente)).toInt().coerceAtLeast(1)
        val paso = size.width / n
        return Outline.Generic(
            Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height - diente)
                for (i in n downTo 1) {
                    lineTo(paso * (i - .5f), size.height)
                    lineTo(paso * (i - 1), size.height - diente)
                }
                close()
            },
        )
    }
}

@Composable
fun Recibo(venta: VentaConLineas, modifier: Modifier = Modifier, celebrar: Boolean = false) {
    val c = Tema.colores
    val v = venta.venta
    Column(
        modifier.fillMaxWidth().clip(PapelCortado).background(c.papel).padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.semantics { if (celebrar) liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (celebrar) MarcaExito()
            Column {
                Text(if (celebrar) "Venta registrada" else v.numero.comoNumeroVenta(), style = Letra.seccion)
                Text(if (celebrar) "${v.numero.comoNumeroVenta()} · ${v.creadaEn.comoFechaHora()}" else v.creadaEn.comoFechaHora(), style = Letra.ayuda, color = c.texto)
            }
        }
        if (v.cambioCentavos > 0 && celebrar) {
            Row(
                Modifier.fillMaxWidth().clip(com.fastpos.app.ui.tema.Forma.control).background(c.verdeClaro).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Entrega de cambio", Modifier.weight(1f), style = Letra.fuerte, color = c.verde)
                Text(v.cambioCentavos.comoDinero(), style = Letra.total, color = c.verde)
            }
        }
        Corte()
        venta.lineas.forEach { l ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${l.cantidad} ×", style = Letra.recibo, color = c.texto)
                Column(Modifier.weight(1f)) {
                    Text(l.nombre, style = Letra.fuerte)
                    if (l.cantidad > 1) Text("${l.precioCentavos.comoDinero()} c/u", style = Letra.recibo, color = c.texto)
                    if (l.nota.isNotEmpty()) Text(l.nota, style = Letra.ayuda, color = c.texto)
                }
                Text(l.totalCentavos.comoDinero(), style = Letra.recibo)
            }
        }
        Corte()
        if (v.ivaCentavos > 0) {
            Dato("Subtotal sin IVA", v.subtotalCentavos.comoDinero())
            Dato("IVA", v.ivaCentavos.comoDinero())
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Total", Modifier.weight(1f), style = Letra.seccion)
            Text(v.totalCentavos.comoDinero(), style = Letra.total)
        }
        Dato("Pago", v.formaPago.texto)
        if (v.recibidoCentavos != null && !celebrar) {
            Dato("Recibido", v.recibidoCentavos.comoDinero())
            Dato("Cambio", v.cambioCentavos.comoDinero())
        }
        Dato("Factura", if (v.anulada) "No aplica" else v.estadoFactura.texto)
    }
}

@Composable
internal fun Dato(nombre: String, valor: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        // Si no caben juntos se parte el nombre, nunca el valor.
        Text(nombre, Modifier.weight(1f), color = Tema.colores.texto)
        Text(valor, style = Letra.fuerte)
    }
}

@Composable
internal fun Corte() {
    val color = Tema.colores.punteado
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
        drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
    }
}

/** Círculo que aparece, visto que se dibuja y una onda que se expande: la venta quedó guardada. */
@Composable
private fun MarcaExito() {
    val c = Tema.colores
    val circulo = remember { Animatable(0.4f) }
    val trazo = remember { Animatable(0f) }
    val onda = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { circulo.animateTo(1f, tween(480, easing = Movimiento.salida)) }
        launch { delay(220); trazo.animateTo(1f, tween(380, easing = Movimiento.salida)) }
        launch { delay(260); onda.animateTo(1f, tween(760, easing = Movimiento.salida)) }
    }
    Canvas(Modifier.size(50.dp)) {
        val radio = size.minDimension / 2
        if (onda.value > 0f && onda.value < 1f) drawCircle(c.exito, radio * (1 + .6f * onda.value), alpha = .4f * (1 - onda.value))
        drawCircle(c.exito, radio * circulo.value)
        val completo = Path().apply {
            moveTo(size.width * .30f, size.height * .52f)
            lineTo(size.width * .44f, size.height * .66f)
            lineTo(size.width * .71f, size.height * .36f)
        }
        val medida = PathMeasure().apply { setPath(completo, false) }
        val parte = Path()
        if (trazo.value > 0f) medida.getSegment(0f, medida.length * trazo.value, parte, true)
        drawPath(parte, c.sobreAccion, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
