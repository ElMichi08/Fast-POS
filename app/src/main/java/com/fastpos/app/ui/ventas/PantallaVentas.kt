package com.fastpos.app.ui.ventas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.EstadoFactura
import com.fastpos.app.datos.FiltroVentas
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.datos.ResumenVentas
import com.fastpos.app.datos.Venta
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.ui.HistorialVentas
import com.fastpos.app.ui.Periodo
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.BotonImprimir
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.CampoBusqueda
import com.fastpos.app.ui.componentes.CifraAnimada
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.EstadoVacio
import com.fastpos.app.ui.componentes.FichaFiltro
import com.fastpos.app.ui.componentes.FilaDeslizable
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.Pestana
import com.fastpos.app.ui.componentes.Pestanas
import com.fastpos.app.ui.componentes.Recibo
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.comoDia
import com.fastpos.app.ui.componentes.comoFecha
import com.fastpos.app.ui.componentes.comoFechaHora
import com.fastpos.app.ui.componentes.comoHora
import com.fastpos.app.ui.componentes.comoNumeroVenta
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema
import kotlinx.coroutines.flow.first

private val ANCHO_DETALLE = 400.dp

/** En tableta, la lista y el detalle se ven juntos; en equipos angostos el detalle se abre encima. */
@Composable
fun PantallaVentas(vm: PosViewModel, compacta: Boolean) {
    val margen = if (compacta) 14.dp else 22.dp
    val historial = vm.ventas.collectAsStateWithLifecycle().value ?: return
    val lista = historial.ventas
    var abiertaId by rememberSaveable { mutableStateOf<String?>(null) }
    var anulandoId by rememberSaveable { mutableStateOf<String?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val conPanel = maxWidth >= 900.dp
        val hayVentas = historial.resumen.ventas + historial.resumen.anuladas > 0
        val elegida = lista.firstOrNull { it.venta.id == abiertaId } ?: lista.firstOrNull().takeIf { conPanel }

        Column(Modifier.fillMaxSize().padding(top = margen)) {
            val pestanas = @Composable { m: Modifier ->
                Pestanas(Periodo.entries.map { p -> Pestana(p.texto, null, p == historial.periodo) { vm.verPeriodo(p) } }, compacta, m)
            }
            Row(Modifier.padding(horizontal = margen), verticalAlignment = Alignment.CenterVertically) {
                Text("Ventas", Modifier.weight(1f).semantics { heading() }, style = Letra.pantalla)
                if (!compacta) pestanas(Modifier)
            }
            if (compacta) pestanas(Modifier.padding(start = margen, end = margen, top = 14.dp))

            Row(Modifier.weight(1f).padding(top = 14.dp)) {
                Column(Modifier.weight(1f)) {
                    ListaVentas(vm, historial, hayVentas, margen, elegida?.venta?.id.takeIf { conPanel }, Modifier.weight(1f)) { abiertaId = it }
                    if (historial.total > 0) Paginas(historial, Modifier.padding(horizontal = margen, vertical = 10.dp), vm::irAPagina, vm::mostrarPorPagina)
                }
                if (conPanel && hayVentas) {
                    PanelDetalle(elegida, Modifier.width(ANCHO_DETALLE + margen).padding(end = margen, bottom = margen)) { anulandoId = it }
                }
            }
        }
        if (!conPanel && elegida != null) key(elegida.venta.id) { DetalleVenta(vm, elegida) { abiertaId = null } }
        lista.firstOrNull { it.venta.id == anulandoId }?.let { v ->
            key(v.venta.id) { DetalleVenta(vm, v, soloAnular = true) { anulandoId = null } }
        }
    }
}

@Composable
private fun ListaVentas(
    vm: PosViewModel,
    historial: HistorialVentas,
    hayVentas: Boolean,
    margen: Dp,
    elegidaId: String?,
    modifier: Modifier,
    alElegir: (String) -> Unit,
) {
    val lista = historial.ventas
    val porDia = remember(lista) { lista.groupBy { it.venta.creadaEn.comoFecha() } }
    val posicion = rememberLazyListState()
    LaunchedEffect(historial.periodo, historial.filtro, historial.busqueda, historial.pagina, historial.porPagina) { posicion.scrollToItem(0) }

    LazyColumn(modifier.fillMaxSize(), posicion, PaddingValues(bottom = margen), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item("resumen") { Resumen(historial.resumen, Modifier.padding(horizontal = margen)) }
        if (hayVentas) {
            item("filtros") {
                Column(Modifier.padding(top = 6.dp), Arrangement.spacedBy(14.dp)) {
                    CampoBusqueda("Buscar venta", vm.textoVentas, { vm.textoVentas = it.take(40) }, "Buscar por número o producto", Modifier.padding(horizontal = margen))
                    FilaDeslizable(margen) {
                        items(FiltroVentas.entries) { f ->
                            FichaFiltro(
                                f.texto, f == historial.filtro, { vm.filtrarVentas(f) }, icono = f.icono(), colorIcono = f.pago?.colores()?.first,
                                cantidad = when (f) {
                                    FiltroVentas.SIN_FACTURA -> historial.resumen.sinFactura
                                    FiltroVentas.ANULADAS -> historial.resumen.anuladas
                                    else -> null
                                },
                            )
                        }
                    }
                }
            }
        }
        if (lista.isEmpty()) {
            item("vacio") {
                when {
                    !hayVentas -> EstadoVacio(
                        Iconos.ventas, if (historial.periodo == Periodo.HOY) "Todavía no hay ventas hoy" else "No hay ventas en este período", "Cada cobro aparecerá aquí.",
                    )
                    historial.busqueda.isNotEmpty() -> EstadoVacio(
                        Iconos.buscar, "No encontramos «${historial.busqueda}»", "Prueba con el número de la venta, un producto u otro período.",
                    )
                    else -> EstadoVacio(Iconos.ventas, "No hay ventas con este filtro", "Elige «Todas» para ver el período completo.")
                }
            }
        }
        porDia.forEach { (dia, ventas) ->
            item("dia $dia") {
                Text(
                    dia.comoDia(), Modifier.padding(start = margen, end = margen, top = 10.dp).semantics { heading() },
                    style = Letra.fuerte, color = Tema.colores.texto,
                )
            }
            items(ventas, key = { it.venta.id }) { v ->
                FilaVenta(v, v.venta.id == elegidaId, Modifier.padding(horizontal = margen)) { alElegir(v.venta.id) }
            }
        }
    }
}

@Composable
private fun Paginas(h: HistorialVentas, modifier: Modifier, alIr: (Int) -> Unit, alMostrar: (Int) -> Unit) {
    val c = Tema.colores
    val primera = h.pagina * h.porPagina + 1
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val conTexto = maxWidth >= 780.dp
        val rango = @Composable { m: Modifier ->
            Text(
                "${primera.conMiles()}–${(primera + h.ventas.size - 1).conMiles()} de ${h.total.conMiles()}", m,
                style = Letra.ayuda, color = c.texto, maxLines = 1, textAlign = TextAlign.End, overflow = TextOverflow.Ellipsis,
            )
        }
        val anterior = @Composable {
            BotonPagina(if (conTexto) "Anterior" else null, "Página anterior", h.pagina > 0, haciaAtras = true) { alIr(h.pagina - 1) }
        }
        val siguiente = @Composable {
            BotonPagina(if (conTexto) "Siguiente" else null, "Página siguiente", h.pagina < h.paginas - 1, haciaAtras = false) { alIr(h.pagina + 1) }
        }
        val actual = @Composable { Text("Página ${(h.pagina + 1).conMiles()} de ${h.paginas.conMiles()}", style = Letra.fuerte, maxLines = 1) }

        if (maxWidth >= 560.dp) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                PorPagina(h.porPagina, alMostrar)
                rango(Modifier.weight(1f))
                anterior()
                actual()
                siguiente()
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    PorPagina(h.porPagina, alMostrar)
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

/** Cuántas ventas se listan en cada página. */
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
                            contentDescription = "Ver $n ventas por página"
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

private fun FiltroVentas.icono(): ImageVector = when (this) {
    FiltroVentas.TODAS -> Iconos.cuadricula
    FiltroVentas.EFECTIVO -> Iconos.efectivo
    FiltroVentas.TRANSFERENCIA -> Iconos.transferencia
    FiltroVentas.SIN_FACTURA -> Iconos.ventas
    FiltroVentas.ANULADAS -> Iconos.cerrar
}

private fun FormaPago.icono(): ImageVector = when (this) {
    FormaPago.EFECTIVO -> Iconos.efectivo
    FormaPago.TRANSFERENCIA -> Iconos.transferencia
    FormaPago.DEBITO, FormaPago.CREDITO -> Iconos.tarjeta
}

/** Color del ícono y de su fondo. El azul se reserva para lo elegido. */
@Composable
@ReadOnlyComposable
private fun FormaPago.colores(): Pair<Color, Color> {
    val c = Tema.colores
    return when (this) {
        FormaPago.EFECTIVO -> c.verde to c.verdeClaro
        FormaPago.TRANSFERENCIA -> c.morado to c.moradoClaro
        FormaPago.DEBITO, FormaPago.CREDITO -> c.texto to c.relleno
    }
}

/** Lo que se necesita para cuadrar la caja: cuánto se vendió y cómo se pagó. */
@Composable
private fun Resumen(r: ResumenVentas, modifier: Modifier) {
    val ventas = if (r.ventas == 1) "1 venta" else "${r.ventas} ventas"
    val vendido = @Composable { m: Modifier ->
        Dato("Vendido", r.totalCentavos, if (r.ventas > 0) "$ventas · promedio ${r.promedioCentavos.comoDinero()}" else ventas, Iconos.ventas, m, Tema.colores.azul, principal = true)
    }
    fun parte(centavos: Long) = if (r.totalCentavos == 0L) "Sin cobros" else "${Math.round(centavos * 100.0 / r.totalCentavos)} % de lo vendido"
    val efectivo = @Composable { m: Modifier -> Dato("Efectivo", r.efectivoCentavos, parte(r.efectivoCentavos), Iconos.efectivo, m, FormaPago.EFECTIVO.colores().first) }
    val transferencia = @Composable { m: Modifier -> Dato("Transferencia", r.transferenciaCentavos, parte(r.transferenciaCentavos), Iconos.transferencia, m, FormaPago.TRANSFERENCIA.colores().first) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= 620.dp) {
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                vendido(Modifier.weight(1.35f).fillMaxHeight())
                efectivo(Modifier.weight(1f).fillMaxHeight())
                transferencia(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                vendido(Modifier.fillMaxWidth())
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                    efectivo(Modifier.weight(1f).fillMaxHeight())
                    transferencia(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun Dato(titulo: String, centavos: Long, detalle: String, icono: ImageVector, modifier: Modifier, colorIcono: Color, principal: Boolean = false) {
    val c = Tema.colores
    Column(
        modifier
            .clip(Forma.tarjeta)
            .background(if (principal) c.azulClaro else c.tarjeta)
            .border(1.dp, if (principal) c.azul else c.borde, Forma.tarjeta)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, null, Modifier.size(20.dp), tint = colorIcono)
            Text(titulo, style = Letra.ayuda.copy(fontWeight = FontWeight.SemiBold), color = if (principal) c.azul else c.texto, maxLines = 1)
        }
        CifraAnimada(centavos, if (principal) Letra.total else Letra.seccion, Modifier.padding(vertical = 4.dp))
        Text(detalle, style = Letra.ayuda, color = c.texto)
    }
}

@Composable
private fun FilaVenta(v: VentaConLineas, elegida: Boolean, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val c = Tema.colores
    val anulada = v.venta.anulada
    val (colorPago, fondoPago) = if (anulada) c.error to c.errorClaro else v.venta.formaPago.colores()
    Row(
        modifier
            .fillMaxWidth()
            .semantics { selected = elegida }
            .pulsable(
                Forma.tarjeta, if (elegida) c.azulClaro else c.tarjeta,
                BorderStroke(if (elegida) 2.dp else 1.dp, if (elegida) c.azul else c.borde), hundir = 0.99f, alTocar = alTocar,
            )
            .heightIn(min = 68.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(Forma.control).background(fondoPago), Alignment.Center) {
            Icon(
                if (anulada) Iconos.cerrar else v.venta.formaPago.icono(), v.venta.formaPago.texto,
                Modifier.size(22.dp), tint = colorPago,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(v.venta.numero.comoNumeroVenta(), style = Letra.fuerte, color = if (anulada) c.texto else c.titulo, maxLines = 1)
            Text(v.venta.creadaEn.comoHora(), style = Letra.ayuda, color = c.texto, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                v.venta.totalCentavos.comoDinero(), style = Letra.precio, color = if (anulada) c.texto else c.titulo,
                textDecoration = if (anulada) TextDecoration.LineThrough else null,
            )
            // Solo lo que pide atención: «sin factura» ya se ve en el filtro y en el detalle.
            if (anulada || v.venta.estadoFactura != EstadoFactura.SIN_FACTURA) EtiquetaEstado(v.venta)
        }
    }
}

@Composable
private fun PanelDetalle(v: VentaConLineas?, modifier: Modifier, alAnular: (String) -> Unit) {
    val c = Tema.colores
    Column(modifier.fillMaxHeight().clip(Forma.tarjeta).background(c.tarjeta).border(1.dp, c.borde, Forma.tarjeta)) {
        if (v == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { EstadoVacio(Iconos.ventas, "Sin venta elegida", "Toca una venta de la lista para ver su detalle.") }
            return@Column
        }
        Text("Detalle de la venta", Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp).semantics { heading() }, style = Letra.seccion)
        key(v.venta.id) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) { CuerpoDetalle(v) }
            if (!v.venta.anulada) {
                Box(Modifier.padding(18.dp)) { AccionesVenta(v) { alAnular(v.venta.id) } }
            } else {
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun CuerpoDetalle(v: VentaConLineas) {
    val c = Tema.colores
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (v.venta.anulada) {
            Box(Modifier.fillMaxWidth().clip(Forma.control).background(c.errorClaro).padding(14.dp)) {
                Text("Anulada el ${v.venta.anuladaEn?.comoFechaHora()}: ${v.venta.motivoAnulacion}", color = c.error)
            }
        }
        Box(Modifier.clip(Forma.control).background(c.relleno).padding(12.dp)) { Recibo(v) }
    }
}

@Composable
private fun AccionesVenta(v: VentaConLineas, alAnular: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BotonImprimir("Reimprimir comanda")
        if (v.venta.estadoFactura == EstadoFactura.SIN_FACTURA) Boton("Anular venta", alAnular, Modifier.fillMaxWidth(), TipoBoton.PELIGRO)
    }
}

@Composable
private fun EtiquetaEstado(v: Venta) {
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

@Composable
private fun DetalleVenta(vm: PosViewModel, v: VentaConLineas, soloAnular: Boolean = false, alCerrar: () -> Unit) {
    var anulando by rememberSaveable { mutableStateOf(soloAnular) }
    var motivo by rememberSaveable { mutableStateOf("") }
    val ocupado by vm.ocupado.collectAsStateWithLifecycle()

    Dialogo(
        if (anulando) "Anular venta" else "Detalle de la venta", alCerrar, ancho = 500.dp, fallo = vm.falloVisible(),
        pie = {
            if (anulando) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Boton("Volver", { if (soloAnular) alCerrar() else anulando = false }, Modifier.weight(1f), TipoBoton.SECUNDARIO)
                    Boton(
                        "Sí, anular", { vm.anular(v.venta.id, motivo, alCerrar) },
                        Modifier.weight(1f), TipoBoton.PELIGRO, habilitado = motivo.isNotBlank() && !ocupado,
                    )
                }
            } else if (!v.venta.anulada) {
                AccionesVenta(v) { anulando = true }
            }
        },
    ) {
        AnimatedContent(anulando, transitionSpec = { fadeIn(tween(Movimiento.CORTO)) togetherWith fadeOut(tween(90)) }, label = "detalle") { anula ->
            if (anula) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("La venta ${v.venta.numero.comoNumeroVenta()} de ${v.venta.totalCentavos.comoDinero()} dejará de sumar en tus totales. Esto no se puede deshacer.")
                    Campo(
                        "¿Por qué la anulas?", motivo, { motivo = it.take(120) }, ejemplo = "Ejemplo: el cliente cambió su pedido",
                        teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                }
            } else {
                CuerpoDetalle(v)
            }
        }
    }
}
