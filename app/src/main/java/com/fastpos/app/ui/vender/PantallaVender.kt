package com.fastpos.app.ui.vender

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.Resultado
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.CifraAnimada
import com.fastpos.app.ui.componentes.Dibujo
import com.fastpos.app.ui.componentes.EstadoVacio
import com.fastpos.app.ui.componentes.FiltrosCatalogo
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.ListaPorFiltro
import com.fastpos.app.ui.componentes.SinResultados
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

@Composable
fun PantallaVender(vm: PosViewModel, menu: Menu, carritoAlLado: Boolean, compacta: Boolean, irAProductos: () -> Unit) {
    val carrito by vm.carrito.collectAsStateWithLifecycle()
    val ultimaVenta by vm.ultimaVenta.collectAsStateWithLifecycle()
    val resultado by vm.buscadorVenta.resultado.collectAsStateWithLifecycle()
    val cobro by vm.cobro.collectAsStateWithLifecycle()
    var anotandoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var viendoVenta by rememberSaveable { mutableStateOf(false) }
    val margen = if (compacta) 14.dp else 22.dp
    val cantidades = remember(carrito) { carrito.porProducto() }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            if (menu.activos.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    EstadoVacio(Iconos.productos, "Todavía no hay productos", "Agrega tu menú para empezar a vender.", Modifier.verticalScroll(rememberScrollState())) {
                        Boton("Ir a Productos", irAProductos)
                    }
                }
            } else {
                resultado?.let { Cuadricula(vm, it, cantidades, compacta, margen, Modifier.weight(1f)) }
                if (!carritoAlLado) {
                    AnimatedVisibility(
                        !carrito.vacio,
                        enter = slideInVertically(tween(Movimiento.MEDIO, easing = Movimiento.salida)) { it } + fadeIn(),
                        exit = slideOutVertically(tween(Movimiento.CORTO)) { it } + fadeOut(),
                    ) {
                        BarraVenta(carrito.unidades, carrito.total) { viendoVenta = true }
                    }
                }
            }
        }
        if (carritoAlLado) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(Tema.colores.borde))
            PanelVenta(vm, carrito, ultimaVenta, { anotandoId = it }, Modifier.width(360.dp).fillMaxHeight().background(Tema.colores.tarjeta))
        }
    }

    // En pantallas angostas la venta se abre encima. El recibo también aparece aquí al cobrar.
    if (!carritoAlLado && (viendoVenta || ultimaVenta != null)) {
        val cerrar = {
            viendoVenta = false
            vm.nuevaVenta()
        }
        LaunchedEffect(carrito.vacio, ultimaVenta) { if (carrito.vacio && ultimaVenta == null) viendoVenta = false }
        Dialog(cerrar, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Box(Modifier.fillMaxSize().background(Tema.colores.tarjeta)) {
                PanelVenta(vm, carrito, ultimaVenta, { anotandoId = it }, Modifier.fillMaxSize(), alVolver = cerrar)
            }
        }
    }

    // Van al final para quedar encima de la venta, y aquí para no perderse al girar la pantalla.
    carrito.lineas.firstOrNull { it.id == anotandoId }?.let { linea ->
        key(linea.id) {
            DialogoNota(linea, { anotandoId = null }) {
                vm.ponerNota(linea.id, it)
                anotandoId = null
            }
        }
    }
    cobro?.let { if (!carrito.vacio) DialogoCobro(vm, it, carrito.total) }
}

@Composable
private fun BarraVenta(unidades: Int, total: Long, alTocar: () -> Unit) {
    val c = Tema.colores
    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = if (Tema.baja) 6.dp else 10.dp)
            .fillMaxWidth()
            .pulsable(Forma.tarjeta, c.exito, alTocar = alTocar)
            .heightIn(min = if (Tema.baja) 48.dp else 60.dp)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (unidades == 1) "1 producto" else "$unidades productos", Modifier.weight(1f), style = Letra.cuerpo, color = c.sobreAccion)
        CifraAnimada(total, Letra.seccion, color = c.sobreAccion)
        Icon(Iconos.flecha, "Ver la venta", Modifier.size(20.dp), tint = c.sobreAccion)
    }
}

@Composable
private fun Cuadricula(vm: PosViewModel, resultado: Resultado, cantidades: Map<String, Int>, compacta: Boolean, margen: Dp, modifier: Modifier = Modifier) {
    val haptica = LocalHapticFeedback.current
    // Con la letra agrandada los nombres piden más ancho; si no hay para dos columnas, queda una.
    val minimo = if (compacta) (132 * LocalDensity.current.fontScale).coerceIn(132f, 156f).dp else 164.dp

    Column(modifier.padding(top = if (Tema.baja) 10.dp else margen)) {
        FiltrosCatalogo(vm.buscadorVenta, resultado, margen)
        if (resultado.items.isEmpty()) {
            SinResultados(resultado)
        } else {
            ListaPorFiltro(resultado) { suyo ->
                LazyVerticalGrid(
                    modifier = suyo,
                    columns = GridCells.Adaptive(minimo),
                    contentPadding = PaddingValues(start = margen, end = margen, top = 2.dp, bottom = margen),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(resultado.items, key = { it.producto.id }) { item ->
                        TarjetaProducto(
                            item, cantidades[item.producto.id] ?: 0,
                            if (Tema.ligero) Modifier else Modifier.animateItem(
                                fadeInSpec = tween(Movimiento.CORTO),
                                placementSpec = tween(Movimiento.MEDIO, easing = Movimiento.salida),
                                fadeOutSpec = null,
                            ),
                        ) {
                            haptica.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.agregar(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TarjetaProducto(item: ProductoMenu, cantidad: Int, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val c = Tema.colores
    val elegido = cantidad > 0
    val p = item.producto
    // Una sola animación por tarjeta, y solo cuando cambia la cantidad.
    val salto = remember { Animatable(1f) }
    val anterior = remember { intArrayOf(cantidad) }
    val ligero = Tema.ligero
    LaunchedEffect(cantidad) {
        if (!ligero && anterior[0] != cantidad) {
            anterior[0] = cantidad
            salto.snapTo(.5f)
            salto.animateTo(1f, tween(Movimiento.MEDIO, easing = Movimiento.salida))
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = "${p.nombre}, ${p.precioCentavos.comoDinero()}" + if (elegido) ", $cantidad en la venta" else "" }
            .pulsable(Forma.tarjeta, c.tarjeta, BorderStroke(if (elegido) 2.dp else 1.dp, if (elegido) c.azul else c.borde), alTocar = alTocar)
            .heightIn(min = if (Tema.baja) 116.dp else 148.dp)
            .padding(if (Tema.baja) 10.dp else 13.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
            Dibujo(p.dibujo, tamano = if (Tema.baja) 36.dp else 44.dp)
            Box(
                Modifier
                    .graphicsLayer { scaleX = salto.value; scaleY = salto.value }
                    .defaultMinSize(32.dp, 32.dp)
                    .clip(Forma.pildora)
                    .background(if (elegido) c.accion else c.relleno)
                    .padding(horizontal = 9.dp),
                Alignment.Center,
            ) {
                if (elegido) Text("$cantidad", style = Letra.fuerte, color = c.sobreAccion)
                else Icon(Iconos.mas, null, Modifier.size(16.dp), tint = c.texto)
            }
        }
        Text(p.nombre, Modifier.padding(top = 8.dp, bottom = 6.dp), style = Letra.fuerte, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Text(p.precioCentavos.comoDinero(), style = Letra.precio)
    }
}
