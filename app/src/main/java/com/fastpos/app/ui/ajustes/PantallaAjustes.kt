package com.fastpos.app.ui.ajustes

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ModoIva
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.dominio.ImporteGravado
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.dominio.comoPorcentaje
import com.fastpos.app.dominio.desglosarIvaIncluido
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.Corte
import com.fastpos.app.ui.componentes.Dato
import com.fastpos.app.ui.componentes.FilaInterruptor
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.PapelCortado
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.TituloPantalla
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

@Composable
fun PantallaAjustes(vm: PosViewModel, menu: Menu, oscuro: Boolean, compacta: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dosColumnas = maxWidth >= 840.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (compacta) 14.dp else 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TituloPantalla("Ajustes")
            if (dosColumnas) {
                Row(Modifier.widthIn(max = 1180.dp), Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1.15f)) { SeccionIva(menu, vm::elegirIva) }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) {
                        SeccionNegocio(vm)
                        SeccionFirma(vm)
                        SeccionCorreo(vm)
                        SeccionAmbiente(vm)
                        SeccionClientes(vm)
                        SeccionImpresora(vm)
                        SeccionEquipo(vm, menu, oscuro, compacta)
                    }
                }
            } else {
                SeccionIva(menu, vm::elegirIva)
                SeccionNegocio(vm)
                SeccionFirma(vm)
                SeccionCorreo(vm)
                SeccionAmbiente(vm)
                SeccionClientes(vm)
                SeccionImpresora(vm)
                SeccionEquipo(vm, menu, oscuro, compacta)
            }
        }
    }
}

@Composable
internal fun Seccion(icono: ImageVector, titulo: String, texto: String, contenido: @Composable ColumnScope.() -> Unit) {
    val c = Tema.colores
    Column(
        Modifier.fillMaxWidth().clip(Forma.tarjeta).background(c.tarjeta).border(1.dp, c.borde, Forma.tarjeta).padding(if (Tema.justa) 14.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(Forma.control).background(c.azulClaro), Alignment.Center) {
                Icon(icono, null, Modifier.size(24.dp), tint = c.azul)
            }
            Column(Modifier.weight(1f)) {
                Text(titulo, Modifier.semantics { heading() }, style = Letra.seccion)
                Text(texto, style = Letra.ayuda, color = c.texto)
            }
        }
        contenido()
    }
}

// ---------- IVA

@Composable
private fun SeccionIva(menu: Menu, alElegir: (ModoIva) -> Unit) {
    val c = Tema.colores
    val tarifa = menu.tarifaGeneral.puntosBase.comoPorcentaje()
    val marcados = menu.activos.count { it.producto.conIva }
    Seccion(Iconos.ventas, "IVA", "Elige qué productos lo llevan") {
        // Una sola lista: se lee como tres respuestas a la misma pregunta.
        Column(Modifier.clip(Forma.tarjeta).border(1.dp, c.borde, Forma.tarjeta)) {
            ModoDeIva("Con IVA", "Todos llevan $tarifa", menu.modoIva == ModoIva.CON_IVA) { alElegir(ModoIva.CON_IVA) }
            HorizontalDivider(color = c.borde)
            ModoDeIva("Sin IVA", "Ninguno lo lleva", menu.modoIva == ModoIva.SIN_IVA) { alElegir(ModoIva.SIN_IVA) }
            HorizontalDivider(color = c.borde)
            ModoDeIva(
                "Por producto",
                if (menu.modoIva == ModoIva.POR_PRODUCTO) "Lo llevan $marcados de ${menu.activos.size}. Se activa al editar cada uno" else "Tú decides en cada uno",
                menu.modoIva == ModoIva.POR_PRODUCTO,
            ) { alElegir(ModoIva.POR_PRODUCTO) }
        }
        val ejemplo = menu.activos.firstOrNull { it.tarifa.puntosBase > 0 } ?: menu.activos.firstOrNull()
        if (ejemplo != null) EjemploDeIva(ejemplo)
        Text("Al cambiarlo, tus precios y las ventas anteriores quedan igual.", style = Letra.ayuda, color = c.texto)
    }
}

@Composable
private fun ModoDeIva(titulo: String, texto: String, elegido: Boolean, alTocar: () -> Unit) {
    val c = Tema.colores
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { selected = elegido }
            .pulsable(RectangleShape, if (elegido) c.azulClaro else c.tarjeta, hundir = 1f, rol = Role.RadioButton) { if (!elegido) alTocar() }
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Marca(elegido)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Letra.fuerte, color = if (elegido) c.azul else c.titulo)
            Text(texto, style = Letra.ayuda, color = c.texto)
        }
    }
}

@Composable
private fun Marca(elegida: Boolean) {
    val c = Tema.colores
    val punto by animateDpAsState(if (elegida) 12.dp else 0.dp, tween(Movimiento.CORTO, easing = Movimiento.salida), label = "marca")
    Box(Modifier.size(24.dp).border(2.dp, if (elegida) c.azul else c.bordeCampo, Forma.pildora), Alignment.Center) {
        Box(Modifier.size(punto).clip(Forma.pildora).background(c.azul))
    }
}

/** El efecto de la elección en un producto real del menú, como saldría en el recibo. */
@Composable
private fun EjemploDeIva(item: ProductoMenu) {
    val c = Tema.colores
    val precio = item.producto.precioCentavos
    val desglose = desglosarIvaIncluido(listOf(ImporteGravado(precio, item.tarifa.puntosBase)))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PapelCortado)
            .background(c.papel)
            .border(1.dp, c.punteado, PapelCortado)
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Ejemplo: ${item.producto.nombre}", style = Letra.fuerte, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Corte()
        Dato("Valor sin IVA", desglose.subtotal.comoDinero())
        Dato("IVA ${item.tarifa.puntosBase.comoPorcentaje()}", desglose.iva.comoDinero())
        Corte()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("El cliente paga", Modifier.weight(1f), style = Letra.fuerte)
            Text(precio.comoDinero(), style = Letra.seccion, color = c.verde)
        }
    }
}

// ---------- Impresora

@Composable
private fun SeccionImpresora(vm: PosViewModel) {
    val imprimiendo by vm.imprimiendo.collectAsStateWithLifecycle()
    Seccion(Iconos.imprimir, "Impresora", "La que viene integrada en este equipo") {
        Boton(
            if (imprimiendo) "Imprimiendo…" else "Imprimir prueba",
            vm::imprimirPrueba,
            Modifier.fillMaxWidth(),
            TipoBoton.SECUNDARIO,
            habilitado = !imprimiendo,
            icono = Iconos.imprimir,
        )
    }
}

// ---------- Este equipo

@Composable
private fun SeccionEquipo(vm: PosViewModel, menu: Menu, oscuro: Boolean, compacta: Boolean) {
    val contexto = LocalContext.current
    val version = remember { contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName.orEmpty() }
    Seccion(Iconos.productos, "Este equipo", "Tus productos y ventas se guardan solo aquí") {
        // En tableta, el modo oscuro ya está en el menú lateral. Con poco alto no cabe allí.
        if (compacta || Tema.baja) FilaInterruptor("Modo oscuro", "Cansa menos la vista con poca luz", oscuro) { vm.alternarTema() }
        FilaInterruptor("Menos animaciones", "Más agilidad en equipos lentos o con poca memoria", Tema.ligero, vm::usarLigero)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Dato("Productos a la venta", menu.activos.size.toString())
            HorizontalDivider(color = Tema.colores.borde)
            Dato("Categorías", menu.categorias.size.toString())
            HorizontalDivider(color = Tema.colores.borde)
            Dato("Versión de la app", version)
        }
    }
}
