package com.fastpos.app.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema
import kotlinx.coroutines.delay

private val ALTO = 46.dp
private val ANCHO_NUMERO = 52.dp

/**
 * Cantidad con − y +. Al tocar el número se abre el teclado para escribirla.
 * @param alSumar recibe 1 o −1. Con una sola unidad, el − la quita.
 * @param alPoner recibe la cantidad escrita, siempre mayor que cero.
 */
@Composable
fun SelectorCantidad(cantidad: Int, nombre: String, alSumar: (Int) -> Unit, alPoner: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Tema.colores
    val foco = LocalFocusManager.current
    var editando by remember { mutableStateOf(false) }
    val sumar = { delta: Int ->
        if (editando) foco.clearFocus()
        editando = false
        alSumar(delta)
    }
    Row(modifier.border(1.dp, c.bordeCampo, Forma.chica), verticalAlignment = Alignment.CenterVertically) {
        val uno = cantidad == 1
        BotonIcono(
            if (uno) Iconos.basura else Iconos.menos, if (uno) "Quitar $nombre" else "Uno menos de $nombre", { sumar(-1) },
            color = if (uno) c.error else c.titulo, tamano = ALTO,
        )
        if (editando) {
            NumeroEditable(cantidad, "Cantidad de $nombre", alPoner) { editando = false }
        } else {
            Box(
                Modifier
                    .width(ANCHO_NUMERO).height(ALTO)
                    .pulsable(Forma.chica, c.relleno) { editando = true }
                    .semantics { contentDescription = "Cantidad de $nombre: $cantidad. Toca para escribirla" },
                Alignment.Center,
            ) {
                AnimatedContent(
                    cantidad,
                    transitionSpec = { (scaleIn(tween(Movimiento.CORTO, easing = Movimiento.salida), initialScale = 1.35f) + fadeIn(tween(80))) togetherWith fadeOut(tween(60)) },
                    label = "cantidad",
                ) { Text("$it", style = Letra.fuerte, textAlign = TextAlign.Center) }
            }
        }
        BotonIcono(Iconos.mas, "Uno más de $nombre", { sumar(1) }, tamano = ALTO)
    }
}

/** Cada cifra vale al escribirla: así se puede cobrar sin cerrar antes el teclado. Vacío o en cero, vuelve la cantidad de antes. */
@Composable
private fun NumeroEditable(cantidad: Int, descripcion: String, alPoner: (Int) -> Unit, alTerminar: () -> Unit) {
    val c = Tema.colores
    val foco = LocalFocusManager.current
    val pedirFoco = remember { FocusRequester() }
    val inicial = remember { cantidad }
    var tuvoFoco by remember { mutableStateOf(false) }
    // Todo seleccionado: lo primero que se escribe reemplaza al número.
    var texto by remember { mutableStateOf(TextFieldValue("$cantidad", TextRange(0, "$cantidad".length))) }
    val escrita = texto.text.toIntOrNull()?.takeIf { it > 0 } ?: inicial

    LaunchedEffect(Unit) { pedirFoco.requestFocus() }
    // Si la cantidad cambió por otro lado, como al tocar otra vez el producto, manda la de la orden.
    LaunchedEffect(cantidad, escrita) {
        delay(200)
        if (cantidad != escrita) {
            foco.clearFocus()
            alTerminar()
        }
    }
    BasicTextField(
        value = texto,
        onValueChange = { nuevo ->
            if (nuevo.text.length <= 3 && nuevo.text.all { it in '0'..'9' }) {
                val cambio = nuevo.text != texto.text
                texto = nuevo
                if (cambio) alPoner(nuevo.text.toIntOrNull()?.takeIf { it > 0 } ?: inicial)
            }
        },
        modifier = Modifier
            .width(ANCHO_NUMERO)
            .focusRequester(pedirFoco)
            .onFocusChanged {
                if (it.isFocused) tuvoFoco = true else if (tuvoFoco) alTerminar()
            }
            .semantics { contentDescription = descripcion },
        textStyle = Letra.fuerte.copy(color = c.titulo, textAlign = TextAlign.Center),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { foco.clearFocus(); alTerminar() }),
        cursorBrush = SolidColor(c.azul),
        decorationBox = { interno ->
            Box(Modifier.height(ALTO).background(c.tarjeta, Forma.chica).border(2.dp, c.azul, Forma.chica), Alignment.Center) { interno() }
        },
    )
}
