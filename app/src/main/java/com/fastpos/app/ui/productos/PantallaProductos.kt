package com.fastpos.app.ui.productos

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ModoIva
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.dominio.comoPorcentaje
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.Dibujo
import com.fastpos.app.ui.componentes.EstadoVacio
import com.fastpos.app.ui.componentes.FiltrosCatalogo
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.ListaPorFiltro
import com.fastpos.app.ui.componentes.Pestana
import com.fastpos.app.ui.componentes.Pestanas
import com.fastpos.app.ui.componentes.SinResultados
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.TituloPantalla
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

private const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

@Composable
fun PantallaProductos(vm: PosViewModel, menu: Menu, compacta: Boolean) {
    val c = Tema.colores
    val margen = if (compacta) 14.dp else 22.dp
    /** El id que se edita, [NUEVO] al crear, o null si está cerrado. */
    var editando by rememberSaveable { mutableStateOf<String?>(null) }
    var enCategorias by rememberSaveable { mutableStateOf(false) }
    var editandoCategoria by rememberSaveable { mutableStateOf<String?>(null) }
    var nombreCategoria by rememberSaveable { mutableStateOf("") }
    val importando by vm.importando.collectAsStateWithLifecycle()
    val elegirArchivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importar) }
    fun abrirCategoria(id: String, nombre: String = "") {
        nombreCategoria = nombre
        editandoCategoria = id
    }
    val importar = { elegirArchivo.launch(arrayOf(XLSX)) }

    val buscador = vm.buscadorProductos
    val resultado by buscador.resultado.collectAsStateWithLifecycle()
    val inactivos = menu.productos.count { !it.producto.activo }

    Column(Modifier.fillMaxSize().padding(top = margen)) {
        // En una tableta pequeña el menú lateral ya quita ancho: los botones se abrevian antes que el título.
        val breve = LocalConfiguration.current.screenWidthDp < 760
        Row(Modifier.padding(horizontal = margen), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            TituloPantalla("Productos", Modifier.weight(1f))
            if (menu.productos.isNotEmpty()) {
                if (enCategorias) {
                    Boton(if (breve) "Nueva" else "Nueva categoría", { abrirCategoria(NUEVO) }, icono = Iconos.mas)
                } else {
                    Boton(if (breve) "Nuevo" else "Nuevo producto", { editando = NUEVO }, icono = Iconos.mas)
                }
            }
        }

        if (menu.productos.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                EstadoVacio(
                    Iconos.productos, "Carga tu menú",
                    "Importa la planilla de Excel de tu sistema anterior o crea los productos uno por uno. Se guardan en este equipo.",
                    Modifier.verticalScroll(rememberScrollState()),
                ) {
                    Boton(if (importando) "Cargando…" else "Importar desde Excel", importar, icono = Iconos.importar, habilitado = !importando)
                    Boton("Crear el primer producto", { editando = NUEVO }, tipo = TipoBoton.SECUNDARIO)
                    if (vm.hayPlanillaDePrueba) {
                        Boton("Cargar menú de ejemplo", vm::importarPlanillaDePrueba, tipo = TipoBoton.SECUNDARIO, habilitado = !importando)
                    }
                }
            }
        } else {
            fun verProductos(activos: Boolean) {
                enCategorias = false
                buscador.activos = activos
            }
            Pestanas(
                listOf(
                    Pestana("A la venta", menu.activos.size, !enCategorias && buscador.activos) { verProductos(true) },
                    Pestana("Desactivados", inactivos, !enCategorias && !buscador.activos) { verProductos(false) },
                    Pestana("Categorías", menu.categorias.size, enCategorias) { enCategorias = true },
                ),
                compacta, Modifier.padding(horizontal = margen, vertical = if (Tema.baja) 8.dp else 14.dp),
            )
            if (enCategorias) ListaCategorias(menu, margen, { abrirCategoria(it.id) }, { abrirCategoria(NUEVO, it) })
            else resultado?.let { r ->
                FiltrosCatalogo(buscador, r, margen)
                if (r.items.isNotEmpty()) {
                    ListaPorFiltro(r) { suyo ->
                        LazyColumn(
                            modifier = suyo,
                            contentPadding = PaddingValues(start = margen, end = margen, bottom = margen),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(r.items, key = { it.producto.id }) { item ->
                                FilaProducto(
                                    item, menu.modoIva == ModoIva.POR_PRODUCTO, compacta, { editando = item.producto.id }, { vm.cambiarActivo(item.producto, !item.producto.activo) },
                                    if (Tema.ligero) Modifier else Modifier.animateItem(placementSpec = tween(Movimiento.MEDIO, easing = Movimiento.salida), fadeOutSpec = null),
                                )
                            }
                        }
                    }
                } else if (r.busqueda.isNotEmpty()) {
                    SinResultados(r)
                } else {
                    EstadoVacio(
                        Iconos.productos,
                        if (r.activos) "No hay productos a la venta" else "No hay productos desactivados",
                        if (r.activos) "Reactiva uno o crea uno nuevo." else "Los que desactives aparecerán aquí y podrás reactivarlos.",
                        Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }

    // Con «key», lo escrito en un formulario nunca aparece en el de otro producto.
    editando?.let { id ->
        val previo = menu.productos.firstOrNull { it.producto.id == id }?.producto
        if (previo != null || id == NUEVO) key(id) { FormularioProducto(vm, menu, previo) { editando = null } }
    }
    editandoCategoria?.let { id ->
        val previa = menu.categorias.firstOrNull { it.id == id }
        if (previa != null || id == NUEVO) key(id) { FormularioCategoria(vm, menu, previa, nombreCategoria) { editandoCategoria = null } }
    }
}

private const val NUEVO = "nuevo"

@Composable
private fun FilaProducto(item: ProductoMenu, ivaPorProducto: Boolean, compacta: Boolean, alEditar: () -> Unit, alCambiarEstado: () -> Unit, modifier: Modifier = Modifier) {
    val c = Tema.colores
    val p = item.producto
    Row(
        modifier
            .fillMaxWidth()
            .pulsable(Forma.tarjeta, c.tarjeta, BorderStroke(1.dp, c.borde), hundir = 0.99f, alTocar = alEditar)
            .heightIn(min = 72.dp)
            .padding(horizontal = if (compacta) 12.dp else 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compacta) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dibujo(p.dibujo, Modifier.alpha(if (p.activo) 1f else .45f), 40.dp)
        Column(Modifier.weight(1f)) {
            Text(p.nombre, style = Letra.fuerte, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(item.categoria.nombre, p.codigo.takeUnless { compacta }, "IVA ${item.tarifa.puntosBase.comoPorcentaje()}".takeIf { ivaPorProducto && p.conIva }).joinToString(" · "),
                style = Letra.ayuda, color = c.texto, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        val precio = @Composable { Text(p.precioCentavos.comoDinero(), style = Letra.precio) }
        val accion = @Composable {
            Box(
                Modifier
                    .semantics { contentDescription = if (p.activo) "Desactivar ${p.nombre}" else "Reactivar ${p.nombre}" }
                    .pulsable(Forma.control, c.tarjeta, BorderStroke(1.5.dp, if (p.activo) c.bordeCampo else c.verde), alTocar = alCambiarEstado)
                    .heightIn(min = 48.dp)
                    .widthIn(min = if (compacta) 92.dp else 112.dp)
                    .padding(horizontal = if (compacta) 10.dp else 12.dp),
                Alignment.Center,
            ) { Text(if (p.activo) "Desactivar" else "Reactivar", style = if (compacta) Letra.ayuda.copy(fontWeight = FontWeight.SemiBold) else Letra.fuerte, color = if (p.activo) c.titulo else c.verde) }
        }
        if (compacta) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                precio()
                accion()
            }
        } else {
            precio()
            accion()
        }
    }
}
