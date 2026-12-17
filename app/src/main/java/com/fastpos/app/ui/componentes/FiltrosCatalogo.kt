package com.fastpos.app.ui.componentes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fastpos.app.datos.dibujoVisible
import com.fastpos.app.ui.Buscador
import com.fastpos.app.ui.Filtro
import com.fastpos.app.ui.Resultado
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

/** Búsqueda y categorías: la misma cabecera en Vender y en Productos. */
@Composable
fun FiltrosCatalogo(buscador: Buscador, resultado: Resultado, margen: Dp, modifier: Modifier = Modifier) {
    val campo = @Composable { m: Modifier, ejemplo: String ->
        CampoBusqueda("Buscar producto", buscador.texto, { buscador.texto = it }, ejemplo, m)
    }
    val filtros = @Composable { m: Modifier, lado: Dp ->
        FilaDeslizable(lado, m) {
            if (resultado.hayVendidos) {
                item("mas") { FichaFiltro("Más vendidos", resultado.filtro == Filtro.MasVendidos, { buscador.elegir(Filtro.MasVendidos) }, icono = Iconos.estrella) }
            }
            item("todos") { FichaFiltro("Todos", resultado.filtro == Filtro.Todos, { buscador.elegir(Filtro.Todos) }, icono = Iconos.cuadricula) }
            items(resultado.categorias, key = { it.id }) {
                val suyo = Filtro.DeCategoria(it.id)
                FichaFiltro(it.nombre, resultado.filtro == suyo, { buscador.elegir(suyo) }, dibujo = it.dibujoVisible())
            }
        }
    }
    val aire = if (Tema.baja) 8.dp else 14.dp
    BoxWithConstraints(modifier) {
        if (Tema.baja && maxWidth >= 440.dp) {
            // Acostado sobra ancho y falta alto: todo en una sola fila.
            Row(Modifier.padding(start = margen, end = margen, bottom = aire), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                campo(Modifier.weight(.8f), "Buscar producto")
                filtros(Modifier.weight(1f), 0.dp)
            }
        } else {
            Column {
                campo(Modifier.padding(horizontal = margen), "Buscar por nombre o código")
                filtros(Modifier.padding(vertical = aire), margen)
            }
        }
    }
}

@Composable
fun SinResultados(resultado: Resultado) {
    EstadoVacio(Iconos.buscar, "No encontramos «${resultado.busqueda}»", "Revisa cómo lo escribiste o busca por otra palabra.", Modifier.verticalScroll(rememberScrollState()))
}

/**
 * Cada combinación de filtro y búsqueda tiene su propia lista, que empieza arriba.
 * Si la compartieran, las tarjetas que salen podrían quedar dibujadas sobre las nuevas.
 */
@Composable
fun ListaPorFiltro(resultado: Resultado, contenido: @Composable (Modifier) -> Unit) {
    key(resultado.activos, resultado.filtro, resultado.busqueda) {
        if (Tema.ligero) {
            contenido(Modifier)
        } else {
            val entrada = remember { Animatable(0f) }
            LaunchedEffect(Unit) { entrada.animateTo(1f, tween(Movimiento.CORTO)) }
            contenido(Modifier.graphicsLayer { alpha = entrada.value })
        }
    }
}
