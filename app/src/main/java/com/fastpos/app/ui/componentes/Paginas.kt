package com.fastpos.app.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fastpos.app.datos.EstadoFactura
import com.fastpos.app.datos.Venta
import com.fastpos.app.ui.HistorialVentas
import com.fastpos.app.ui.paginasDe
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

@Composable
internal fun Paginas(pagina: Int, porPagina: Int, mostradas: Int, total: Int, modifier: Modifier, alIr: (Int) -> Unit, alMostrar: (Int) -> Unit) {
    val c = Tema.colores
    val primera = pagina * porPagina + 1
    val paginas = paginasDe(total, porPagina)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val conTexto = maxWidth >= 780.dp
        val rango = @Composable { m: Modifier ->
            Text(
                "${primera.conMiles()}–${(primera + mostradas - 1).conMiles()} de ${total.conMiles()}", m,
                style = Letra.ayuda, color = c.texto, maxLines = 1, textAlign = TextAlign.End, overflow = TextOverflow.Ellipsis,
            )
        }
        val anterior = @Composable {
            BotonPagina(if (conTexto) "Anterior" else null, "Página anterior", pagina > 0, haciaAtras = true) { alIr(pagina - 1) }
        }
        val siguiente = @Composable {
            BotonPagina(if (conTexto) "Siguiente" else null, "Página siguiente", pagina < paginas - 1, haciaAtras = false) { alIr(pagina + 1) }
        }
        val actual = @Composable { Text("Página ${(pagina + 1).conMiles()} de ${paginas.conMiles()}", style = Letra.fuerte, maxLines = 1) }

        if (maxWidth >= 560.dp) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                PorPagina(porPagina, alMostrar)
                rango(Modifier.weight(1f))
                anterior()
                actual()
                siguiente()
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    PorPagina(porPagina, alMostrar)
                    rango(Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    anterior()
                    actual()
                    siguiente()
                }
            }
        }
    }
}

/** Cuántas se listan en cada página. */
@Composable
private fun PorPagina(actual: Int, alElegir: (Int) -> Unit) {
    val c = Tema.colores
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Ver", Modifier.clearAndSetSemantics { }, style = Letra.ayuda, color = c.texto)
        Row(Modifier.clip(Forma.control).background(c.tarjeta).border(1.dp, c.borde, Forma.control).padding(3.dp)) {
            HistorialVentas.TAMANOS.forEach { n ->
                val elegido = n == actual
                Box(
                    Modifier
                        .semantics {
                            selected = elegido
                            contentDescription = "Ver $n por página"
                        }
                        .pulsable(Forma.chica, if (elegido) c.azulClaro else c.tarjeta, rol = Role.RadioButton) { if (!elegido) alElegir(n) }
                        .heightIn(min = 44.dp)
                        .widthIn(min = 44.dp)
                        .padding(horizontal = 6.dp),
                    Alignment.Center,
                ) { Text("$n", style = Letra.fuerte, color = if (elegido) c.azul else c.titulo, maxLines = 1) }
            }
        }
    }
}

private fun Int.conMiles(): String = toString().reversed().chunked(3).joinToString(".").reversed()

@Composable
private fun BotonPagina(texto: String?, descripcion: String, habilitado: Boolean, haciaAtras: Boolean, alTocar: () -> Unit) {
    val c = Tema.colores
    val color = if (habilitado) c.titulo else c.deshabTexto
    val flecha = @Composable { Icon(Iconos.flecha, null, Modifier.size(18.dp).rotate(if (haciaAtras) 180f else 0f), tint = color) }
    Row(
        Modifier
            .semantics { contentDescription = descripcion }
            .pulsable(Forma.control, if (habilitado) c.tarjeta else c.deshabFondo, if (habilitado) BorderStroke(1.5.dp, c.bordeCampo) else null, habilitado, alTocar = alTocar)
            .heightIn(min = 50.dp)
            .padding(horizontal = 16.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        if (haciaAtras) flecha()
        if (texto != null) Text(texto, style = Letra.fuerte, color = color)
        if (!haciaAtras) flecha()
    }
}

@Composable
internal fun EtiquetaEstado(v: Venta) {
    val c = Tema.colores
    val (fondo, color) = when {
        v.anulada -> c.errorClaro to c.error
        v.estadoFactura == EstadoFactura.AUTORIZADA -> c.verdeClaro to c.verde
        v.estadoFactura == EstadoFactura.DEVUELTA || v.estadoFactura == EstadoFactura.NO_AUTORIZADA -> c.errorClaro to c.error
        v.estadoFactura == EstadoFactura.SIN_FACTURA -> c.amarilloClaro to c.ambar
        else -> c.azulClaro to c.azul
    }
    Text(
        if (v.anulada) "Anulada" else v.estadoFactura.texto,
        Modifier.clip(Forma.pildora).background(fondo).padding(horizontal = 10.dp, vertical = 2.dp),
        style = Letra.ayuda.copy(fontWeight = FontWeight.SemiBold), color = color,
    )
}
