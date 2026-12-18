package com.fastpos.app.ui.vender

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.dominio.MontoTecleado
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.dominio.sugerirBilletes
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.ui.Cobro
import com.fastpos.app.ui.EstadoCuenta
import com.fastpos.app.ui.EstadoFirma
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.CifraAnimada
import com.fastpos.app.ui.componentes.Corte
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.PapelCortado
import com.fastpos.app.ui.componentes.TextoUnaLinea
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema
import kotlin.math.abs

private const val BORRAR = "borrar"
private val TECLAS = listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("00", "0", BORRAR))

/** Una fila menos, para pantallas con poco alto. */
private val TECLAS_BAJAS = listOf(listOf("7", "8", "9", BORRAR), listOf("4", "5", "6", "00"), listOf("1", "2", "3", "0"))

@Composable
fun DialogoCobro(vm: PosViewModel, cobro: Cobro, total: Long) {
    val ocupado by vm.ocupado.collectAsStateWithLifecycle()
    val pago = cobro.pago
    val monto = cobro.monto ?: MontoTecleado(total)
    val centavos = monto.centavos
    val enEfectivo = pago == FormaPago.EFECTIVO
    val emisor by vm.emisor.collectAsStateWithLifecycle()
    val firma by vm.firma.collectAsStateWithLifecycle()
    val cuenta by vm.cuentaCorreo.collectAsStateWithLifecycle()
    val falta = when {
        emisor == null -> "Para facturar, completa los datos del negocio en Ajustes."
        firma == EstadoFirma.SinFirma || firma == EstadoFirma.Ilegible -> "Para facturar, carga la firma electrónica en Ajustes."
        else -> null
    }
    /** El formulario ocupa el lugar del teclado de billetes: se usa uno a la vez. */
    var enFormulario by rememberSaveable { mutableStateOf(cobro.facturar && !cobro.comprador.completo) }
    var revisado by rememberSaveable { mutableStateOf(false) }
    var avisarFalta by rememberSaveable { mutableStateOf(false) }
    fun elegirFactura(si: Boolean) {
        avisarFalta = si && falta != null
        vm.elegirFactura(si && falta == null)
        enFormulario = si && falta == null && !cobro.comprador.completo
    }
    fun confirmar() {
        if (cobro.facturar && !cobro.comprador.completo) {
            revisado = true
            enFormulario = true
        } else {
            vm.cobrar()
        }
    }
    // En un equipo de mano todo debe verse junto, del total a la última tecla, sin deslizar.
    val corto = Tema.baja || Tema.alto < 780.dp && LocalConfiguration.current.screenWidthDp < 600

    fun teclear(tecla: String) = vm.ponerRecibido(if (tecla == BORRAR) monto.borrar() else monto.digitar(tecla))

    Dialogo(
        if (corto) "Cobrar ${total.comoDinero()}" else "Cobrar", vm::cerrarCobro, ancho = 820.dp, fallo = vm.falloVisible(),
        pie = {
            Boton(
                if (cobro.facturar) "Cobrar y facturar" else "Confirmar cobro", ::confirmar,
                Modifier.fillMaxWidth(), TipoBoton.EXITO, habilitado = !ocupado && (!enEfectivo || centavos >= total), grande = true,
            )
        },
    ) {
        // El teclado es propio, pero si hay uno físico conectado también sirve.
        val foco = remember { FocusRequester() }
        LaunchedEffect(Unit) { foco.requestFocus() }
        BoxWithConstraints(
            Modifier
                .onKeyEvent { e ->
                    val cifra = e.utf16CodePoint.toChar()
                    when {
                        !enEfectivo || enFormulario || e.type != KeyEventType.KeyDown -> false
                        e.key == Key.Backspace -> { teclear(BORRAR); true }
                        cifra in '0'..'9' -> { teclear(cifra.toString()); true }
                        else -> false
                    }
                }
                .focusRequester(foco)
                .focusable(),
        ) {
            val ancho = maxWidth >= if (corto) 480.dp else 600.dp
            val resumen: @Composable (Modifier) -> Unit = { m ->
                Resumen(total, pago, centavos, ancho, corto, { enFormulario = false; vm.elegirPago(it) }, m) {
                    PreguntaFactura(
                        cobro, falta.takeIf { avisarFalta }, emisor?.ambiente == Ambiente.PRUEBAS, cuenta == EstadoCuenta.SinCuenta, enFormulario, corto, ::elegirFactura, vm::elegirEntrega,
                    ) { enFormulario = true }
                }
            }
            val derecha: @Composable (Modifier) -> Unit = { m ->
                AnimatedContent(
                    if (enFormulario) Lado.FACTURA else if (enEfectivo) Lado.TECLADO else Lado.TRANSFERENCIA, m,
                    transitionSpec = { fadeIn(tween(Movimiento.CORTO)) togetherWith fadeOut(tween(90)) },
                    label = "pago",
                ) { lado ->
                    when (lado) {
                        Lado.FACTURA -> FormularioComprador(cobro.comprador, revisado, vm::ponerComprador) { enFormulario = false }
                        Lado.TECLADO -> Teclado(total, centavos, ancho, corto, { vm.ponerRecibido(MontoTecleado(it)) }, ::teclear)
                        Lado.TRANSFERENCIA -> AvisoTransferencia(total, corto)
                    }
                }
            }
            if (ancho) {
                Row(horizontalArrangement = Arrangement.spacedBy(if (corto) 14.dp else 28.dp)) {
                    resumen(Modifier.weight(1f))
                    derecha(Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(if (corto) 6.dp else 12.dp)) {
                    resumen(Modifier)
                    derecha(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private enum class Lado { TECLADO, TRANSFERENCIA, FACTURA }

@Composable
private fun Resumen(
    total: Long, pago: FormaPago, recibido: Long, ancho: Boolean, corto: Boolean, alElegir: (FormaPago) -> Unit, modifier: Modifier, factura: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (corto) 6.dp else if (ancho) 18.dp else 12.dp)) {
        SelectorPago(pago, ancho && !corto, corto, alElegir)
        if (!corto) MiniRecibo(total, pago, recibido, ajustar = puedeFaltarEspacio(ancho)) else if (pago == FormaPago.EFECTIVO) CuentaCorta(total, recibido)
        factura()
    }
}

/** Una sola pieza con dos mitades: el fondo se desliza hasta la elegida. */
@Composable
private fun SelectorPago(pago: FormaPago, ancho: Boolean, corto: Boolean, alElegir: (FormaPago) -> Unit) {
    val c = Tema.colores
    BoxWithConstraints(Modifier.fillMaxWidth().clip(Forma.tarjeta).background(c.relleno).border(1.dp, c.borde, Forma.tarjeta).padding(4.dp)) {
        val mitad = maxWidth / 2
        val x by animateDpAsState(if (pago == FormaPago.EFECTIVO) 0.dp else mitad, tween(Movimiento.MEDIO, easing = Movimiento.salida), label = "pago")
        Box(
            Modifier.matchParentSize().wrapContentWidth(Alignment.Start).offset { IntOffset(x.roundToPx(), 0) }
                .width(mitad).fillMaxHeight().clip(Forma.chica).background(c.tarjeta).border(2.dp, c.azul, Forma.chica),
        )
        Row {
            MitadPago(FormaPago.EFECTIVO, Iconos.efectivo, c.verde, pago, ancho, corto, Modifier.weight(1f), alElegir)
            MitadPago(FormaPago.TRANSFERENCIA, Iconos.transferencia, c.morado, pago, ancho, corto, Modifier.weight(1f), alElegir)
        }
    }
}

@Composable
private fun MitadPago(cual: FormaPago, icono: ImageVector, colorIcono: Color, actual: FormaPago, ancho: Boolean, corto: Boolean, modifier: Modifier, alElegir: (FormaPago) -> Unit) {
    val c = Tema.colores
    val elegida = cual == actual
    Row(
        modifier
            .semantics { selected = elegida }
            .pulsable(Forma.chica, Color.Transparent, rol = Role.RadioButton) { alElegir(cual) }
            .heightIn(min = if (Tema.baja) 40.dp else if (corto) 44.dp else if (ancho) 54.dp else 48.dp)
            .padding(horizontal = 4.dp),
        Arrangement.spacedBy(if (ancho) 10.dp else 6.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(icono, null, Modifier.size(if (ancho) 24.dp else 20.dp), tint = colorIcono)
        TextoUnaLinea(
            cual.texto, Modifier.weight(1f, fill = false), (if (ancho) Letra.cuerpo else Letra.ayuda).copy(fontWeight = FontWeight.SemiBold),
            if (elegida) c.azul else c.texto,
        )
    }
}

/** En tableta los importes caben siempre, salvo que la letra del sistema esté muy agrandada. */
@Composable
private fun puedeFaltarEspacio(ancho: Boolean) = !ancho || LocalDensity.current.fontScale > 1.15f

/** La cuenta como saldrá en el papel: total, lo que entrega el cliente y lo que se le devuelve. */
@Composable
private fun MiniRecibo(total: Long, pago: FormaPago, recibido: Long, ajustar: Boolean) {
    val c = Tema.colores
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PapelCortado)
            .background(c.papel)
            .border(1.dp, c.punteado, PapelCortado)
            .animateContentSize(tween(Movimiento.CORTO))
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Renglon("Total", total, Letra.total, ajustar)
        Corte()
        if (pago == FormaPago.EFECTIVO) {
            // Resaltado: es el valor que cambia con el teclado.
            Renglon("Recibido", recibido, Letra.seccion, ajustar, c.azul, Modifier.clip(Forma.chica).background(c.azulClaro).padding(horizontal = 10.dp, vertical = 8.dp))
            val falta = recibido < total
            Renglon(
                if (falta) "Faltan" else "Cambio", abs(recibido - total), Letra.total, ajustar, if (falta) c.error else c.verde,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else {
            Text("Por transferencia, sin cambio", style = Letra.ayuda, color = c.texto)
        }
    }
}

/** Lo mismo en una sola fila, para equipos de mano. El total ya está en el título. */
@Composable
private fun CuentaCorta(total: Long, recibido: Long) {
    val c = Tema.colores
    val falta = recibido < total
    val celda = Modifier.heightIn(min = if (Tema.baja) 36.dp else 40.dp).padding(horizontal = 8.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f).clip(Forma.chica).background(c.azulClaro)) {
            Renglon("Recibido", recibido, Letra.precio, true, c.azul, celda, Letra.ayuda)
        }
        Box(Modifier.weight(1f).clip(Forma.chica).background(if (falta) c.errorClaro else c.verdeClaro)) {
            Renglon(
                if (falta) "Faltan" else "Cambio", abs(recibido - total), Letra.precio, true, if (falta) c.error else c.verde,
                celda.semantics { liveRegion = LiveRegionMode.Polite }, Letra.ayuda,
            )
        }
    }
}

@Composable
private fun Renglon(
    nombre: String, centavos: Long, estilo: TextStyle, ajustar: Boolean, color: Color = Tema.colores.titulo, modifier: Modifier = Modifier, estiloNombre: TextStyle = Letra.fuerte,
) {
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
        Arrangement.spacedBy(if (estiloNombre == Letra.fuerte) 12.dp else 6.dp), Alignment.CenterVertically,
    ) {
        Text(nombre, style = estiloNombre, color = color, maxLines = 1)
        CifraAnimada(centavos, estilo.copy(textAlign = TextAlign.End, fontFeatureSettings = "tnum"), Modifier.weight(1f), color, ajustar)
    }
}

@Composable
private fun Teclado(total: Long, recibido: Long, ancho: Boolean, corto: Boolean, alFijar: (Long) -> Unit, alTeclear: (String) -> Unit) {
    val c = Tema.colores
    val haptica = LocalHapticFeedback.current
    val alto = if (Tema.baja) 40.dp else if (ancho) 62.dp else if (Tema.alto < 640.dp) 42.dp else 52.dp
    val espacio = if (corto) 6.dp else 8.dp
    val ajustar = puedeFaltarEspacio(ancho)
    Column(verticalArrangement = Arrangement.spacedBy(espacio)) {
        Row(Modifier.padding(bottom = if (corto) 0.dp else 4.dp), Arrangement.spacedBy(espacio)) {
            Exacto(total, recibido == total, ajustar, Modifier.weight(1.25f)) { alFijar(total) }
            sugerirBilletes(total).forEach { monto -> Billete(monto, recibido == monto, Modifier.weight(1f)) { alFijar(monto) } }
        }
        (if (Tema.baja) TECLAS_BAJAS else TECLAS).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(espacio)) {
                fila.forEach { tecla ->
                    Box(
                        Modifier
                            .weight(1f)
                            .semantics { contentDescription = if (tecla == BORRAR) "Borrar una cifra" else "Tecla $tecla" }
                            .pulsable(Forma.control, c.relleno, hundir = 0.94f) {
                                haptica.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                alTeclear(tecla)
                            }
                            .height(alto),
                        Alignment.Center,
                    ) {
                        if (tecla == BORRAR) Icon(Iconos.borrar, null, Modifier.size(26.dp), tint = c.titulo) else Text(tecla, style = if (Tema.baja) Letra.seccion else Letra.pantalla)
                    }
                }
            }
        }
    }
}

private val altoBillete: Dp
    @Composable get() = if (Tema.baja) 44.dp else if (Tema.alto < 640.dp) 50.dp else 58.dp
private val ASOMA = 5.dp
private val BILLETES = setOf(1L, 5L, 10L, 20L, 50L, 100L)

@Composable
private fun Exacto(total: Long, elegido: Boolean, ajustar: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = Tema.colores
    Column(
        modifier
            .semantics { selected = elegido }
            .pulsable(
                Forma.control, if (elegido) c.azulClaro else c.tarjeta,
                BorderStroke(if (elegido) 2.dp else 1.dp, if (elegido) c.azul else c.bordeCampo), alTocar = alTocar,
            )
            .height(altoBillete)
            .padding(horizontal = 4.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        TextoUnaLinea("Exacto", estilo = if (Tema.baja) Letra.ayuda.copy(fontWeight = FontWeight.SemiBold, lineHeight = 18.sp) else Letra.fuerte, color = if (elegido) c.azul else c.titulo)
        CifraAnimada(total, if (Tema.baja) Letra.ayuda.copy(lineHeight = 18.sp) else Letra.ayuda, color = if (elegido) c.azul else c.texto, ajustar = ajustar)
    }
}

/** Se dibuja como un billete. Un monto que no existe en uno solo, como $15, se ve como varios apilados. */
@Composable
private fun Billete(centavos: Long, elegido: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = Tema.colores
    val dolares = centavos / 100
    val varios = dolares !in BILLETES
    val tinta = if (elegido) c.azul else c.verde
    val papel = if (elegido) c.azulClaro else c.verdeClaro
    Box(modifier.height(altoBillete)) {
        if (varios) {
            Box(Modifier.matchParentSize().padding(start = ASOMA, bottom = ASOMA).clip(Forma.chica).background(papel).border(1.dp, tinta, Forma.chica))
        }
        Box(
            Modifier
                .matchParentSize()
                .padding(top = if (varios) ASOMA else 0.dp, end = if (varios) ASOMA else 0.dp)
                .semantics { selected = elegido }
                .pulsable(Forma.chica, papel, BorderStroke(if (elegido) 2.dp else 1.dp, tinta), alTocar = alTocar)
                .drawBehind {
                    val margen = 5.dp.toPx()
                    val linea = Stroke(1.dp.toPx())
                    drawRoundRect(tinta, Offset(margen, margen), Size(size.width - 2 * margen, size.height - 2 * margen), CornerRadius(4.dp.toPx()), linea, alpha = .35f)
                    drawCircle(tinta, size.height * .34f, alpha = .12f)
                    listOf(margen * 2.2f, size.width - margen * 2.2f).forEach { drawCircle(tinta, 2.dp.toPx(), Offset(it, size.height / 2), alpha = .45f) }
                },
            Alignment.Center,
        ) { Text("$$dolares", style = Letra.precio, color = tinta, maxLines = 1, softWrap = false) }
    }
}

@Composable
private fun AvisoTransferencia(total: Long, corto: Boolean) {
    val c = Tema.colores
    Column(
        Modifier.fillMaxWidth().clip(Forma.control).background(c.azulClaro).heightIn(min = if (corto) 120.dp else 180.dp).padding(if (corto) 12.dp else 20.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icon(Iconos.transferencia, null, Modifier.size(34.dp), tint = c.azul)
        Text("Revisa que llegaron ${total.comoDinero()} antes de confirmar.", style = Letra.fuerte, textAlign = TextAlign.Center)
    }
}
