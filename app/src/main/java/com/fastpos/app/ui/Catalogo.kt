package com.fastpos.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.fastpos.app.datos.Categoria
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.dominio.normalizar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

sealed interface Filtro {
    data object MasVendidos : Filtro
    data object Todos : Filtro
    data class DeCategoria(val id: String) : Filtro
}

/**
 * El menú en memoria, con los textos ya listos para buscar.
 * Se arma una vez por cada cambio del menú: buscar y filtrar no consultan la base.
 */
class Catalogo(menu: Menu) {
    private class Entrada(val item: ProductoMenu, val texto: String)

    private val categorias = menu.categorias
    private val entradas = menu.productos.map {
        Entrada(it, normalizar("${it.producto.nombre} ${it.producto.descripcion} ${it.producto.codigo}"))
    }

    /** Al buscar se recorren todas las categorías. Cada palabra debe aparecer en el nombre, la descripción o el código. */
    fun filtrar(activos: Boolean, filtro: Filtro, busqueda: String, vendidas: Map<String, Int>): Resultado {
        val delEstado = entradas.filter { it.item.producto.activo == activos }
        fun unidades(e: Entrada) = e.item.producto.vendidosPrevios + (vendidas[e.item.producto.id] ?: 0)

        val conProductos = delEstado.mapTo(mutableSetOf()) { it.item.categoria.id }
        val hayVendidos = delEstado.any { unidades(it) > 0 }
        val efectivo = when {
            filtro == Filtro.MasVendidos && !hayVendidos -> Filtro.Todos
            filtro is Filtro.DeCategoria && filtro.id !in conProductos -> Filtro.Todos
            else -> filtro
        }
        val palabras = normalizar(busqueda).split(' ').filter { it.isNotBlank() }
        val elegidas = when {
            palabras.isNotEmpty() -> delEstado.filter { e -> palabras.all { it in e.texto } }
            efectivo is Filtro.DeCategoria -> delEstado.filter { it.item.categoria.id == efectivo.id }
            efectivo == Filtro.MasVendidos -> delEstado.filter { unidades(it) > 0 }.sortedByDescending(::unidades)
            else -> delEstado
        }
        return Resultado(
            items = elegidas.map { it.item },
            categorias = categorias.filter { it.id in conProductos },
            hayVendidos = hayVendidos,
            activos = activos,
            filtro = efectivo.takeIf { palabras.isEmpty() },
            busqueda = busqueda.trim(),
        )
    }
}

data class Resultado(
    val items: List<ProductoMenu>,
    val categorias: List<Categoria>,
    val hayVendidos: Boolean,
    val activos: Boolean,
    /** Null mientras se busca: la búsqueda no depende del filtro. */
    val filtro: Filtro?,
    val busqueda: String,
)

internal const val ESPERA_AL_ESCRIBIR = 200L

/** Búsqueda y filtros de una pantalla. Vender y Productos tienen el suyo sobre el mismo [Catalogo]. */
@OptIn(FlowPreview::class)
class Buscador(catalogo: Flow<Catalogo?>, vendidas: Flow<Map<String, Int>>, alcance: CoroutineScope) {
    var texto by mutableStateOf("")
    var activos by mutableStateOf(true)
    var filtro by mutableStateOf<Filtro>(Filtro.MasVendidos)
        private set

    fun elegir(nuevo: Filtro) {
        filtro = nuevo
        texto = ""
    }

    /** Espera a que se termine de escribir y filtra fuera del hilo de la pantalla. Borrar es inmediato. */
    val resultado: StateFlow<Resultado?> = combine(
        catalogo,
        vendidas,
        snapshotFlow { activos to filtro },
        snapshotFlow { texto }.debounce { if (it.isBlank()) 0 else ESPERA_AL_ESCRIBIR },
    ) { c, v, (a, f), t -> c?.filtrar(a, f, t, v) }
        .flowOn(Dispatchers.Default)
        .stateIn(alcance, SharingStarted.Eagerly, null)
}
