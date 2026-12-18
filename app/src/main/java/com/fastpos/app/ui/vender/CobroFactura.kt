package com.fastpos.app.ui.vender

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fastpos.app.factura.Comprador
import com.fastpos.app.factura.Entrega
import com.fastpos.app.factura.LARGO_CEDULA
import com.fastpos.app.factura.LARGO_RUC
import com.fastpos.app.factura.identificacionValida
import com.fastpos.app.ui.Cobro
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.BotonIcono
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.Ficha
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

/**
 * La pregunta queda siempre a la vista, junto a la cuenta.
 * @param falta lo que el dueño debe completar en Ajustes para poder facturar.
 * @param sinCuenta no hay desde dónde enviar correos: se puede elegir, pero el envío quedará pendiente.
 */
@Composable
internal fun PreguntaFactura(
    cobro: Cobro, falta: String?, dePrueba: Boolean, sinCuenta: Boolean, editando: Boolean, corto: Boolean,
    alElegir: (Boolean) -> Unit, alElegirEntrega: (Entrega) -> Unit, alEditar: () -> Unit,
) {
    val facturar = cobro.facturar
    val comprador = cobro.comprador
    val c = Tema.colores
    Column(
        Modifier
            .fillMaxWidth().clip(Forma.tarjeta).background(c.relleno).border(1.dp, c.borde, Forma.tarjeta)
            .animateContentSize(tween(Movimiento.CORTO))
            .padding(horizontal = if (corto) 8.dp else 14.dp, vertical = if (Tema.baja) 0.dp else if (corto) 2.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!corto) Icon(Iconos.ventas, null, Modifier.size(22.dp), tint = c.azul)
            Text("¿Con factura?", Modifier.weight(1f), style = Letra.fuerte, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Ficha("No", !facturar, { alElegir(false) })
            Ficha("Sí", facturar, { alElegir(true) })
        }
        if (falta != null) Text(falta, style = Letra.ayuda, color = c.error)
        if (facturar) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Entrega.OPCIONES.forEach { e -> Ficha(e.texto, cobro.entrega == e, { alElegirEntrega(e) }, Modifier.weight(1f)) }
            }
            if (dePrueba) Text("Ambiente de pruebas: no tendrá validez tributaria.", style = Letra.ayuda, color = c.azul)
            if (sinCuenta) {
                Text("Falta configurar el correo en Ajustes. Hasta entonces, el envío quedará pendiente.", style = Letra.ayuda, color = c.error)
            }
        }
        if (facturar && !editando) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (comprador.completo) {
                        Text(comprador.nombre, style = Letra.fuerte, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${comprador.identificacion} · ${comprador.correo}",
                            style = Letra.ayuda, color = c.texto, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text("Faltan los datos del cliente", style = Letra.ayuda, color = c.error)
                    }
                }
                BotonIcono(Iconos.editar, "Editar los datos del cliente", alEditar, color = c.azul)
            }
        }
    }
}

/** @param revisado ya se intentó cobrar: se marca todo lo que falta. */
@Composable
internal fun FormularioComprador(comprador: Comprador, revisado: Boolean, alCambiar: (Comprador) -> Unit, alTerminar: () -> Unit) {
    val c = Tema.colores
    val numero = comprador.identificacion
    val valida = identificacionValida(numero)
    Column(verticalArrangement = Arrangement.spacedBy(if (Tema.baja) 8.dp else 14.dp)) {
        Text("Datos para la factura", style = Letra.seccion)
        Campo(
            "Cédula o RUC", numero, { escrito -> alCambiar(comprador.copy(identificacion = escrito.filter { it in '0'..'9' }.take(LARGO_RUC))) },
            ejemplo = "10 o 13 números",
            teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            error = when {
                valida -> null
                numero.length == LARGO_CEDULA || numero.length == LARGO_RUC -> "Ese número no es válido. Revísalo."
                revisado -> "La cédula tiene 10 números y el RUC, 13."
                else -> null
            },
            ayuda = if (!valida) null else if (numero.length == LARGO_RUC) "Factura con RUC" else "Factura con cédula",
            final = if (!valida || numero.length != LARGO_CEDULA) null else {
                { Ficha("+ 001", false, { alCambiar(comprador.copy(identificacion = numero + "001")) }) }
            },
        )
        Campo(
            "Nombre y apellido", comprador.nombre, { alCambiar(comprador.copy(nombre = it.take(300))) }, ejemplo = "O la razón social",
            teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            error = "Escribe el nombre.".takeIf { revisado && comprador.nombre.isBlank() },
        )
        Campo(
            "Correo electrónico", comprador.correo, { alCambiar(comprador.copy(correo = it.filterNot(Char::isWhitespace).take(100))) },
            ejemplo = "cliente@correo.com",
            teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            error = when {
                !revisado -> null
                comprador.correo.isBlank() -> "Escribe el correo: el SRI exige enviarle la factura."
                !comprador.correoValido -> "Revisa el correo."
                else -> null
            },
        )
        Text("Se guardan en este equipo y se envían al SRI dentro de la factura.", style = Letra.ayuda, color = c.texto)
        Boton("Listo", alTerminar, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO)
    }
}
