package com.fastpos.app.ui.vender

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.dominio.Carrito
import com.fastpos.app.dominio.LineaCarrito
import com.fastpos.app.ui.EstadoComanda
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.BotonIcono
import com.fastpos.app.ui.componentes.BotonImprimir
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.CifraAnimada
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.EstadoVacio
import com.fastpos.app.ui.componentes.FacturaDeVenta
import com.fastpos.app.ui.componentes.Ficha
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.Recibo
import com.fastpos.app.ui.componentes.SelectorCantidad
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

@Composable
fun PanelVenta(
    vm: PosViewModel,
    carrito: Carrito,
    ultimaVenta: VentaConLineas?,
    alAnotar: (Long) -> Unit,
    modifier: Modifier = Modifier,
    alVolver: (() -> Unit)? = null,
) {
    AnimatedContent(
        targetState = ultimaVenta,
        modifier = modifier.then(if (alVolver != null) Modifier.safeDrawingPadding() else Modifier),
        transitionSpec = {
            (fadeIn(tween(Movimiento.MEDIO)) + scaleIn(tween(420, easing = Movimiento.salida), initialScale = 0.96f)) togetherWith fadeOut(tween(120))
        },
        contentAlignment = Alignment.TopCenter,
        label = "panel",
        // La misma venta cambia cuando responde el SRI: se actualiza en su sitio, sin repetir la entrada.
        contentKey = { it?.venta?.id },
    ) { venta ->
        if (venta != null) VentaRegistrada(vm, venta) else VentaActual(vm, carrito, alAnotar, alVolver)
    }
}

@Composable
private fun VentaRegistrada(vm: PosViewModel, venta: VentaConLineas) {
    val comandas by vm.comandas.collectAsStateWithLifecycle()
    val estado = comandas[venta.venta.id]
    val imprimir: @Composable (Modifier) -> Unit = {
        BotonImprimir(
            if (estado == EstadoComanda.Impresa) "Imprimir copia" else "Imprimir comanda",
            estado == EstadoComanda.Imprimiendo, (estado as? EstadoComanda.Fallida)?.motivo, { vm.imprimirComanda(venta) }, it,
        )
    }
    Column(Modifier.fillMaxSize().padding(if (Tema.baja) 10.dp else 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 460.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            Recibo(venta, celebrar = true)
            FacturaDeVenta(vm, venta)
        }
        if (Tema.baja && LocalConfiguration.current.screenWidthDp >= 560) {
            Row(Modifier.widthIn(max = 640.dp).padding(top = 10.dp), Arrangement.spacedBy(10.dp), Alignment.Bottom) {
                imprimir(Modifier.weight(1f))
                Boton("Empezar otra venta", vm::nuevaVenta, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.widthIn(max = 460.dp).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                imprimir(Modifier)
                Boton("Empezar otra venta", vm::nuevaVenta, Modifier.fillMaxWidth(), grande = true)
            }
        }
    }
}

@Composable
private fun VentaActual(vm: PosViewModel, carrito: Carrito, alAnotar: (Long) -> Unit, alVolver: (() -> Unit)?) {
    val c = Tema.colores
    val lista = rememberLazyListState()
    val cuantas = carrito.lineas.size
    LaunchedEffect(cuantas) { if (cuantas > 0) lista.animateScrollToItem(cuantas - 1) }

    // Con poco alto, al escribir una cantidad el teclado no dejaría ver la línea: se le cede todo el espacio.
    val soloLista = Tema.baja && !carrito.vacio && WindowInsets.ime.getBottom(LocalDensity.current) > 0

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = if (soloLista) 4.dp else 14.dp)) {
        if (!soloLista) Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Venta actual", Modifier.weight(1f).semantics { heading() }, style = Letra.seccion)
            if (!carrito.vacio) {
                Row(
                    Modifier
                        .pulsable(Forma.chica, c.tarjeta, BorderStroke(1.dp, c.bordeCampo), alTocar = vm::vaciar)
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Iconos.basura, null, Modifier.size(18.dp), tint = c.texto)
                    Text("Vaciar", style = Letra.ayuda)
                }
            }
            if (alVolver != null) BotonIcono(Iconos.cerrar, "Volver a los productos", alVolver, Modifier.padding(start = 8.dp), fondo = c.relleno)
        }

        if (carrito.vacio) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                EstadoVacio(Iconos.vender, "Sin productos", "Toca un producto para agregarlo.", Modifier.verticalScroll(rememberScrollState()))
            }
        } else {
            LazyColumn(Modifier.weight(1f), lista) {
                items(carrito.lineas, key = { it.id }) { linea ->
                    Linea(
                        linea,
                        alSumar = { vm.cambiarCantidad(linea.id, it) },
                        alPoner = { vm.ponerCantidad(linea.id, it) },
                        alAnotar = { alAnotar(linea.id) },
                        Modifier.animateItem(
                            fadeInSpec = tween(Movimiento.MEDIO),
                            placementSpec = tween(Movimiento.MEDIO, easing = Movimiento.salida),
                            fadeOutSpec = null,
                        ),
                    )
                }
            }
        }

        if (soloLista) return@Column
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Total", style = Letra.fuerte)
                if (!carrito.vacio) Text(if (carrito.unidades == 1) "1 unidad" else "${carrito.unidades} unidades", style = Letra.ayuda, color = c.texto)
            }
            CifraAnimada(carrito.total, Letra.total)
        }
        Boton("Cobrar", vm::abrirCobro, Modifier.fillMaxWidth(), TipoBoton.EXITO, habilitado = !carrito.vacio, grande = true)
    }
}

@Composable
private fun Linea(linea: LineaCarrito, alSumar: (Int) -> Unit, alPoner: (Int) -> Unit, alAnotar: () -> Unit, modifier: Modifier = Modifier) {
    val c = Tema.colores
    val nombre = linea.item.producto.nombre
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(nombre, Modifier.weight(1f), style = Letra.fuerte)
            CifraAnimada(linea.total, Letra.fuerte)
        }
        Row(Modifier.padding(top = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .pulsable(Forma.chica, c.tarjeta, alTocar = alAnotar)
                    .heightIn(min = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Iconos.nota, null, Modifier.size(18.dp), tint = c.azul)
                Text(linea.nota.ifEmpty { "Agregar nota" }, Modifier.padding(end = 8.dp), style = Letra.ayuda, color = if (linea.nota.isEmpty()) c.azul else c.titulo)
            }
            SelectorCantidad(linea.cantidad, nombre, alSumar, alPoner)
        }
        HorizontalDivider(color = c.borde)
    }
}

@Composable
internal fun DialogoNota(linea: LineaCarrito, alCerrar: () -> Unit, alGuardar: (String) -> Unit) {
    var texto by rememberSaveable { mutableStateOf(linea.nota) }
    val sugerencias = listOf("Para llevar", "Sin cebolla", "Sin picante", "Con café", "Con jugo")
    Dialogo("Nota para cocina", alCerrar, pie = { Boton("Guardar nota", { alGuardar(texto) }, Modifier.fillMaxWidth()) }, ancho = 480.dp) {
        Campo(
            linea.item.producto.nombre, texto, { texto = it.take(80) },
            ejemplo = "Ejemplo: sin cebolla",
            teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            ayuda = "Saldrá impresa en la comanda.",
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sugerencias.forEach { s ->
                Ficha(s, false, { if (!texto.contains(s, ignoreCase = true)) texto = (if (texto.isBlank()) s else "$texto, ${s.lowercase()}").take(80) })
            }
        }
    }
}
