package com.fastpos.app.ui.productos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.Categoria
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.dibujoSugerido
import com.fastpos.app.datos.dibujoVisible
import com.fastpos.app.datos.nombreUsado
import com.fastpos.app.dominio.normalizar
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.CampoBusqueda
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.Dibujo
import com.fastpos.app.ui.componentes.EstadoVacio
import com.fastpos.app.ui.componentes.FichaFiltro
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

@Composable
internal fun ListaCategorias(menu: Menu, margen: Dp, alEditar: (Categoria) -> Unit, alCrear: (String) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    val porCategoria = remember(menu) { menu.productos.groupBy { it.categoria.id } }
    val palabras = normalizar(texto).split(' ').filter { it.isNotBlank() }
    val visibles = menu.categorias.filter { c -> normalizar(c.nombre).let { n -> palabras.all { it in n } } }
    val cuadricula = rememberLazyGridState()
    LaunchedEffect(texto) { cuadricula.scrollToItem(0) }

    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp)) {
        CampoBusqueda("Buscar categoría", texto, { texto = it.take(40) }, "Buscar categoría", Modifier.padding(horizontal = margen))
        if (visibles.isEmpty()) {
            val nombre = texto.trim()
            EstadoVacio(Iconos.buscar, "No encontramos «$nombre»", "Revisa cómo lo escribiste o créala ahora.") {
                Boton("Crear «$nombre»", { alCrear(nombre) }, tipo = TipoBoton.SECUNDARIO, icono = Iconos.mas)
            }
        } else {
            LazyVerticalGrid(
                GridCells.Adaptive(290.dp),
                Modifier.fillMaxSize(),
                state = cuadricula,
                contentPadding = PaddingValues(start = margen, end = margen, bottom = margen),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visibles, key = { it.id }) { categoria ->
                    val suyos = porCategoria[categoria.id].orEmpty()
                    val activos = suyos.count { it.producto.activo }
                    FilaCategoria(categoria, resumen(activos, suyos.size - activos)) { alEditar(categoria) }
                }
            }
        }
    }
}

private fun resumen(activos: Int, desactivados: Int): String = when {
    activos + desactivados == 0 -> "Sin productos"
    desactivados == 0 -> "$activos a la venta"
    else -> "$activos a la venta · $desactivados " + if (desactivados == 1) "desactivado" else "desactivados"
}

@Composable
private fun FilaCategoria(categoria: Categoria, resumen: String, alEditar: () -> Unit) {
    val c = Tema.colores
    Row(
        Modifier
            .fillMaxWidth()
            .pulsable(Forma.tarjeta, c.tarjeta, BorderStroke(1.dp, c.borde), hundir = .98f, alTocar = alEditar)
            .heightIn(min = 76.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Dibujo(categoria.dibujoVisible(), tamano = 44.dp)
        Column(Modifier.weight(1f)) {
            Text(categoria.nombre, style = Letra.fuerte, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(resumen, style = Letra.ayuda, color = c.texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Iconos.editar, "Editar", Modifier.size(22.dp), tint = c.texto)
    }
}

@Composable
internal fun FormularioCategoria(vm: PosViewModel, menu: Menu, previa: Categoria?, nombreInicial: String = "", alCerrar: () -> Unit) {
    val ocupado by vm.ocupado.collectAsStateWithLifecycle()
    var nombre by rememberSaveable { mutableStateOf(previa?.nombre ?: nombreInicial) }
    /** Vacío mientras el dueño no elija uno: se sugiere según el nombre. */
    var dibujo by rememberSaveable { mutableStateOf(previa?.dibujo.orEmpty()) }
    var intento by rememberSaveable { mutableStateOf(false) }
    var eligiendoDibujo by rememberSaveable { mutableStateOf(false) }
    // Al terminar de guardar, el menú ya trae el nombre nuevo mientras el diálogo se cierra.
    val repetida = !ocupado && nombre.isNotBlank() && menu.categorias.nombreUsado(nombre, previa?.id)
    val visible = dibujo.ifEmpty { dibujoSugerido("", nombre) }
    val error = when {
        repetida -> "Ya existe una categoría con este nombre"
        intento && nombre.isBlank() -> "Escribe el nombre"
        else -> null
    }

    Dialogo(
        if (previa == null) "Nueva categoría" else "Editar categoría", alCerrar, fallo = vm.falloVisible(),
        pie = {
            Boton("Guardar categoría", {
                intento = true
                if (nombre.isNotBlank() && !repetida) vm.guardarCategoria(previa, nombre, dibujo, alCerrar)
            }, Modifier.fillMaxWidth(), grande = true, habilitado = !ocupado)
        },
    ) {
        Campo(
            "Nombre", nombre, { nombre = it.take(40) }, ejemplo = "Ejemplo: Postres", error = error, teclado = FRASES,
            ayuda = if (previa == null) "Aparecerá al vender cuando tenga un producto." else "Sus productos siguen en ella.",
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Así se verá al vender", style = Letra.ayuda, color = Tema.colores.texto)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FichaFiltro(
                    nombre.ifBlank { "Nombre" }, false, { eligiendoDibujo = true },
                    Modifier.clearAndSetSemantics { }, dibujo = visible,
                )
                Boton("Cambiar dibujo", { eligiendoDibujo = true }, tipo = TipoBoton.SECUNDARIO)
            }
        }
    }

    if (eligiendoDibujo) {
        SelectorDibujo(visible, { eligiendoDibujo = false }) {
            dibujo = it
            eligiendoDibujo = false
        }
    }
}
