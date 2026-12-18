package com.fastpos.app.ui.facturas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.EstadoFactura
import com.fastpos.app.datos.FiltroFacturas
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.ui.EstadoEntrega
import com.fastpos.app.ui.HistorialFacturas
import com.fastpos.app.ui.Periodo
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.CampoBusqueda
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.EstadoVacio
import com.fastpos.app.ui.componentes.EtiquetaEstado
import com.fastpos.app.ui.componentes.FacturaDeVenta
import com.fastpos.app.ui.componentes.FichaFiltro
import com.fastpos.app.ui.componentes.FilaDeslizable
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.Paginas
import com.fastpos.app.ui.componentes.Pestana
import com.fastpos.app.ui.componentes.Pestanas
import com.fastpos.app.ui.componentes.Recibo
import com.fastpos.app.ui.componentes.TextoUnaLinea
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.TituloPantalla
import com.fastpos.app.ui.componentes.comoDia
import com.fastpos.app.ui.componentes.comoFecha
import com.fastpos.app.ui.componentes.comoHora
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

private val ANCHO_DETALLE = 400.dp

/** El historial de facturas: en qué estado están y cómo entregarlas otra vez. Se distribuye igual que Ventas. */
@Composable
fun PantallaFacturas(vm: PosViewModel, compacta: Boolean) {
    val margen = if (compacta) 14.dp else 22.dp
    val historial = vm.facturas.collectAsStateWithLifecycle().value ?: return
    val lista = historial.facturas
    var abiertaId by rememberSaveable { mutableStateOf<String?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val conPanel = maxWidth >= 900.dp
        val hayFacturas = historial.cantidad(FiltroFacturas.TODAS) > 0
        val elegida = lista.firstOrNull { it.venta.id == abiertaId } ?: lista.firstOrNull().takeIf { conPanel }

        Column(Modifier.fillMaxSize().padding(top = margen)) {
            val pestanas = @Composable { m: Modifier ->
                Pestanas(Periodo.entries.map { p -> Pestana(p.texto, null, p == historial.periodo) { vm.verPeriodoFacturas(p) } }, compacta, m)
            }
            Row(Modifier.padding(horizontal = margen), verticalAlignment = Alignment.CenterVertically) {
                TituloPantalla("Facturas", Modifier.weight(1f))
                if (!compacta) pestanas(Modifier)
            }
            if (compacta) pestanas(Modifier.padding(start = margen, end = margen, top = if (Tema.baja) 8.dp else 14.dp))

            Row(Modifier.weight(1f).padding(top = if (Tema.baja) 8.dp else 14.dp)) {
                Column(Modifier.weight(1f)) {
                    val fijas = Tema.alto >= if (compacta) 700.dp else 600.dp
                    val paginas = @Composable {
                        Paginas(
                            historial.pagina, historial.porPagina, lista.size, historial.total, Modifier.padding(horizontal = margen, vertical = 10.dp),
                            vm::irAPaginaFacturas, vm::mostrarPorPagina,
                        )
                    }
                    ListaFacturas(vm, historial, hayFacturas, margen, elegida?.venta?.id.takeIf { conPanel }, compacta, Modifier.weight(1f), paginas.takeUnless { fijas }) { abiertaId = it }
                    if (fijas && historial.total > 0) paginas()
                }
                if (conPanel && hayFacturas) PanelFactura(vm, elegida, Modifier.width(ANCHO_DETALLE + margen).padding(end = margen, bottom = margen))
            }
        }
        if (!conPanel && elegida != null) {
            key(elegida.venta.id) {
                Dialogo("Detalle de la factura", { abiertaId = null }, pie = { AccionesFactura(vm, elegida) }, ancho = 500.dp) { CuerpoFactura(vm, elegida) }
            }
        }
    }
}

@Composable
private fun ListaFacturas(
    vm: PosViewModel, historial: HistorialFacturas, hayFacturas: Boolean, margen: Dp, elegidaId: String?, compacta: Boolean,
    modifier: Modifier, alFinal: (@Composable () -> Unit)?, alElegir: (String) -> Unit,
) {
    val lista = historial.facturas
    val porDia = remember(lista) { lista.groupBy { it.venta.creadaEn.comoFecha() } }
    val posicion = rememberLazyListState()
    LaunchedEffect(historial.periodo, historial.filtro, historial.busqueda, historial.pagina, historial.porPagina) { posicion.scrollToItem(0) }

    LazyColumn(modifier.fillMaxSize(), posicion, PaddingValues(bottom = margen), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hayFacturas) {
            item("filtros") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CampoBusqueda("Buscar factura", vm.textoFacturas, { vm.textoFacturas = it.take(40) }, "Buscar por número, cliente, cédula o RUC", Modifier.padding(horizontal = margen))
                    FilaDeslizable(margen) {
                        items(FiltroFacturas.entries) { f ->
                            FichaFiltro(f.texto, f == historial.filtro, { vm.filtrarFacturas(f) }, icono = f.icono(), colorIcono = f.color(), cantidad = historial.cantidad(f))
                        }
                    }
                }
            }
        }
        if (lista.isEmpty()) {
            item("vacio") {
                when {
                    !hayFacturas -> EstadoVacio(
                        Iconos.facturas, if (historial.periodo == Periodo.HOY) "Todavía no hay facturas hoy" else "No hay facturas en este período",
                        "Aparecerán aquí cuando cobres con factura.",
                    )
                    historial.busqueda.isNotEmpty() -> EstadoVacio(
                        Iconos.buscar, "No encontramos «${historial.busqueda}»", "Prueba con el número de la factura, el nombre del cliente, su cédula o RUC.",
                    )
                    else -> EstadoVacio(Iconos.facturas, "No hay facturas con este filtro", "Elige «Todas» para ver el período completo.")
                }
            }
        }
        porDia.forEach { (dia, facturas) ->
            item("dia $dia") {
                Text(
                    dia.comoDia(), Modifier.padding(start = margen, end = margen, top = 10.dp).semantics { heading() },
                    style = Letra.fuerte, color = Tema.colores.texto,
                )
            }
            items(facturas, key = { it.venta.id }) { v ->
                FilaFactura(v, v.venta.id == elegidaId, compacta, Modifier.padding(horizontal = margen)) { alElegir(v.venta.id) }
            }
        }
        if (alFinal != null && historial.total > 0) item("paginas") { alFinal() }
    }
}

private fun FiltroFacturas.icono(): ImageVector = when (this) {
    FiltroFacturas.TODAS -> Iconos.cuadricula
    FiltroFacturas.AUTORIZADAS -> Iconos.check
    FiltroFacturas.PENDIENTES -> Iconos.reloj
    FiltroFacturas.RECHAZADAS -> Iconos.alerta
}

@Composable
@ReadOnlyComposable
private fun FiltroFacturas.color(): Color? = when (this) {
    FiltroFacturas.TODAS, FiltroFacturas.PENDIENTES -> null
    FiltroFacturas.AUTORIZADAS -> Tema.colores.verde
    FiltroFacturas.RECHAZADAS -> Tema.colores.error
}

@Composable
private fun FilaFactura(v: VentaConLineas, elegida: Boolean, compacta: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val factura = v.factura ?: return
    val c = Tema.colores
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
        Column(Modifier.weight(1f)) {
            Text(factura.nombre, style = Letra.fuerte, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val prueba = "Prueba".takeIf { factura.ambiente == Ambiente.PRUEBAS }
            val hora = v.venta.creadaEn.comoHora()
            // En un equipo de mano el número ocupa todo el renglón: cortado no serviría para buscarla.
            if (compacta) TextoUnaLinea(factura.numero, estilo = Letra.ayuda, color = c.texto)
            Text(
                (if (compacta) listOfNotNull(hora, prueba) else listOfNotNull(prueba, factura.numero, hora)).joinToString(" · "),
                style = Letra.ayuda, color = c.texto, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(v.venta.totalCentavos.comoDinero(), style = Letra.precio)
            EtiquetaEstado(v.venta)
        }
    }
}

@Composable
private fun PanelFactura(vm: PosViewModel, v: VentaConLineas?, modifier: Modifier) {
    val c = Tema.colores
    Column(modifier.fillMaxHeight().clip(Forma.tarjeta).background(c.tarjeta).border(1.dp, c.borde, Forma.tarjeta)) {
        if (v == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { EstadoVacio(Iconos.facturas, "Sin factura elegida", "Toca una factura de la lista para ver su detalle.") }
            return@Column
        }
        Text("Detalle de la factura", Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp).semantics { heading() }, style = Letra.seccion)
        key(v.venta.id) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) { CuerpoFactura(vm, v) }
            Box(Modifier.padding(18.dp)) { AccionesFactura(vm, v) }
        }
    }
}

@Composable
private fun CuerpoFactura(vm: PosViewModel, v: VentaConLineas) {
    val c = Tema.colores
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FacturaDeVenta(vm, v)
        Box(Modifier.clip(Forma.control).background(c.relleno).padding(12.dp)) { Recibo(v) }
        val clave = v.factura?.claveAcceso.orEmpty()
        if (clave.isNotEmpty()) {
            Column {
                Text("Clave de acceso", style = Letra.ayuda, color = c.texto)
                SelectionContainer { Text(clave, style = Letra.ayuda) }
            }
        }
    }
}

/** Solo se entrega lo que el SRI ya autorizó. */
@Composable
private fun AccionesFactura(vm: PosViewModel, v: VentaConLineas) {
    val factura = v.factura ?: return
    val c = Tema.colores
    val entregas by vm.entregas.collectAsStateWithLifecycle()
    val entrega = entregas[factura.ventaId] ?: EstadoEntrega()
    val autorizada = v.venta.estadoFactura == EstadoFactura.AUTORIZADA
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!autorizada) {
            Text("Podrás imprimirla o enviarla cuando el SRI la autorice.", style = Letra.ayuda, color = c.texto)
        } else if (factura.correo.isBlank()) {
            Text("El cliente no dejó un correo: solo se puede imprimir.", style = Letra.ayuda, color = c.texto)
        }
        val imprimir = @Composable { m: Modifier ->
            Boton(
                if (entrega.imprimiendo) "Imprimiendo…" else if (factura.impresaEn == null) "Imprimir factura" else "Imprimir otra vez",
                { vm.imprimirFactura(factura.ventaId) }, m, habilitado = autorizada && !entrega.imprimiendo, icono = Iconos.imprimir,
            )
        }
        val enviar = @Composable { m: Modifier ->
            Boton(
                if (entrega.enviando) "Enviando correo…" else if (factura.correoEnviadoEn == null) "Enviar por correo" else "Enviar correo otra vez",
                { vm.enviarPorCorreo(factura.ventaId) }, m, TipoBoton.SECUNDARIO,
                habilitado = autorizada && factura.correo.isNotBlank() && !entrega.enviando, icono = Iconos.correo,
            )
        }
        // Teléfono acostado: uno al lado del otro, para que quede alto para la factura.
        if (Tema.baja && LocalConfiguration.current.screenWidthDp >= 560) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                imprimir(Modifier.weight(1f))
                enviar(Modifier.weight(1f))
            }
        } else {
            imprimir(Modifier.fillMaxWidth())
            enviar(Modifier.fillMaxWidth())
        }
    }
}
