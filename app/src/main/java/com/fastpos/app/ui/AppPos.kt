package com.fastpos.app.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.ui.ajustes.PantallaAjustes
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.BotonIcono
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TextoUnaLinea
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.facturas.PantallaFacturas
import com.fastpos.app.ui.productos.PantallaProductos
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema
import com.fastpos.app.ui.vender.PantallaVender
import com.fastpos.app.ui.ventas.PantallaVentas
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private enum class Seccion(val texto: String, val icono: ImageVector) {
    VENDER("Vender", Iconos.vender),
    VENTAS("Ventas", Iconos.ventas),
    FACTURAS("Facturas", Iconos.facturas),
    PRODUCTOS("Productos", Iconos.productos),
    AJUSTES("Ajustes", Iconos.ajustes),
}

@Composable
fun AppPos(vm: PosViewModel) {
    val c = Tema.colores
    val menu by vm.menu.collectAsStateWithLifecycle()
    val sinFacturar by vm.haySinFacturar.collectAsStateWithLifecycle()
    val oscuro by vm.oscuro.collectAsStateWithLifecycle()
    var seccion by rememberSaveable { mutableStateOf(Seccion.VENDER) }

    // Hasta Android 11, «Atrás» cierra la app y se lleva la orden en curso. Desde Android 12 ya solo la oculta.
    val actividad = LocalActivity.current
    BackHandler(seccion != Seccion.VENDER || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        if (seccion != Seccion.VENDER) seccion = Seccion.VENDER else actividad?.moveTaskToBack(true)
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.fondo).safeDrawingPadding()) {
        // Tableta horizontal: menú y venta a los lados. Equipo de mano: menú abajo y venta encima.
        val compacta = maxWidth < 600.dp
        val carritoAlLado = maxWidth >= 840.dp

        // Al girar el equipo cambia de lugar sin perder lo que se estaba haciendo.
        val contenido = remember(vm) {
            movableContentOf { modifier: Modifier, angosta: Boolean, conPanel: Boolean ->
                val ligero = Tema.ligero
                Box(modifier) {
                    AnimatedContent(
                        seccion,
                        transitionSpec = {
                            if (ligero) fadeIn(tween(90)) togetherWith fadeOut(tween(60)) else (fadeIn(tween(Movimiento.MEDIO, easing = Movimiento.salida)) +
                                slideInVertically(tween(Movimiento.MEDIO, easing = Movimiento.salida)) { it / 40 }) togetherWith fadeOut(tween(90))
                        },
                        label = "seccion",
                    ) { s ->
                        menu?.let { m ->
                            when (s) {
                                Seccion.VENDER -> PantallaVender(vm, m, conPanel, angosta) { seccion = Seccion.PRODUCTOS }
                                Seccion.VENTAS -> PantallaVentas(vm, angosta)
                                Seccion.FACTURAS -> PantallaFacturas(vm, angosta)
                                Seccion.PRODUCTOS -> PantallaProductos(vm, m, angosta)
                                Seccion.AJUSTES -> PantallaAjustes(vm, m, oscuro, angosta)
                            }
                        }
                    }
                    Avisos(vm, Modifier.align(Alignment.BottomCenter))
                }
            }
        }

        if (compacta) {
            Column(Modifier.fillMaxSize()) {
                contenido(Modifier.weight(1f).fillMaxWidth(), true, carritoAlLado)
                Row(Modifier.fillMaxWidth().background(c.tarjeta).padding(horizontal = 6.dp, vertical = if (Tema.baja) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Seccion.entries.forEach { s -> BotonSeccion(s, s == seccion, sinFacturar, Modifier.weight(1f), conFondo = true) { seccion = s } }
                }
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                MenuLateral(seccion, sinFacturar, oscuro, vm::alternarTema) { seccion = it }
                Box(Modifier.width(1.dp).fillMaxHeight().background(c.borde))
                contenido(Modifier.weight(1f).fillMaxHeight(), false, carritoAlLado)
            }
        }
    }
}


@Composable
private fun MenuLateral(actual: Seccion, sinFacturar: Boolean, oscuro: Boolean, alCambiarTema: () -> Unit, alElegir: (Seccion) -> Unit) {
    val c = Tema.colores
    val alto = if (Tema.baja) 50.dp else 74.dp
    val espacio = if (Tema.baja) 2.dp else 6.dp
    Column(Modifier.width(if (Tema.baja) 92.dp else 104.dp).fillMaxHeight().background(c.tarjeta).padding(if (Tema.baja) 4.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            // Un solo fondo que se desliza hasta la sección elegida.
            val y by animateDpAsState((alto + espacio) * actual.ordinal, tween(Movimiento.MEDIO, easing = Movimiento.salida), label = "indicador")
            Box(Modifier.offset { IntOffset(0, y.roundToPx()) }.fillMaxWidth().height(alto).clip(Forma.control).background(c.azulClaro))
            Column(verticalArrangement = Arrangement.spacedBy(espacio)) {
                Seccion.entries.forEach { s -> BotonSeccion(s, s == actual, sinFacturar, Modifier.fillMaxWidth().height(alto)) { alElegir(s) } }
            }
        }
        if (Tema.baja) return@Column
        Spacer(Modifier.weight(1f))
        BotonIcono(if (oscuro) Iconos.sol else Iconos.luna, if (oscuro) "Usar modo claro" else "Usar modo oscuro", alCambiarTema, color = c.texto)
    }
}

@Composable
private fun BotonSeccion(s: Seccion, elegida: Boolean, sinFacturar: Boolean, modifier: Modifier, conFondo: Boolean = false, alTocar: () -> Unit) {
    val c = Tema.colores
    val color = if (elegida) c.azul else c.texto
    Column(
        modifier
            .semantics { selected = elegida }
            .pulsable(Forma.control, if (elegida && conFondo) c.azulClaro else Color.Transparent, rol = Role.Tab, alTocar = alTocar)
            .padding(horizontal = 2.dp, vertical = if (Tema.baja) 3.dp else 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (Tema.baja) 1.dp else 3.dp, Alignment.CenterVertically),
    ) {
        Box {
            Icon(s.icono, null, Modifier.size(if (Tema.baja) 24.dp else 26.dp), tint = color)
            if (s == Seccion.VENTAS && sinFacturar) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-3).dp).size(11.dp).clip(Forma.pildora).background(Color(0xFFFFC845)).border(1.5.dp, c.tarjeta, Forma.pildora))
            }
        }
        TextoUnaLinea(s.texto, estilo = Letra.ayuda.copy(fontWeight = if (elegida) FontWeight.SemiBold else FontWeight.Normal), color = color)
    }
}

@Composable
private fun Avisos(vm: PosViewModel, modifier: Modifier = Modifier) {
    val c = Tema.colores
    var aviso by remember { mutableStateOf<Aviso?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Un aviso nuevo reemplaza al anterior: «Deshacer» siempre corresponde a lo último que se hizo.
        vm.avisos.collectLatest {
            aviso = it
            visible = true
            delay(if (it.error || it.deshacer != null || it.texto.length > 50) Aviso.DURACION_LARGA else Aviso.DURACION)
            visible = false
        }
    }
    AnimatedVisibility(
        visible, modifier.padding(16.dp),
        enter = fadeIn() + slideInVertically(tween(Movimiento.MEDIO, easing = Movimiento.salida)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 3 },
    ) {
        val error = aviso?.error == true
        Row(
            Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .widthIn(max = 560.dp)
                .clip(Forma.control)
                .background(if (error) c.errorClaro else c.verdeClaro)
                .border(2.dp, if (error) c.error else c.verde, Forma.control)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (error) Iconos.alerta else Iconos.check, null, Modifier.size(24.dp), tint = if (error) c.error else c.verde)
            Text(aviso?.texto.orEmpty(), Modifier.weight(1f, fill = false), color = c.titulo)
            aviso?.deshacer?.let { deshacer ->
                Boton("Deshacer", {
                    visible = false
                    deshacer()
                }, tipo = TipoBoton.SECUNDARIO)
            }
        }
    }
}
