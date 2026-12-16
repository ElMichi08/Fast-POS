package com.fastpos.app.ui.productos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fastpos.app.dominio.normalizar
import com.fastpos.app.ui.componentes.CampoBusqueda
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.Dibujo
import com.fastpos.app.ui.componentes.DibujoMenu
import com.fastpos.app.ui.componentes.EstadoVacio
import com.fastpos.app.ui.componentes.FichaFiltro
import com.fastpos.app.ui.componentes.FilaDeslizable
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.gruposDeDibujos
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

/** Buscar recorre todos los grupos, igual que en el catálogo. */
internal fun filtrarDibujos(grupo: String?, busqueda: String): List<Pair<String, List<DibujoMenu>>> {
    val texto = normalizar(busqueda.trim())
    if (texto.isEmpty()) return gruposDeDibujos.filter { grupo == null || it.first == grupo }
    return gruposDeDibujos
        .map { (nombre, dibujos) -> nombre to if (texto in normalizar(nombre)) dibujos else dibujos.filter { texto in normalizar(it.nombre) } }
        .filter { it.second.isNotEmpty() }
}

@Composable
internal fun SelectorDibujo(elegido: String, alCerrar: () -> Unit, alElegir: (String) -> Unit) {
    var grupo by rememberSaveable { mutableStateOf<String?>(null) }
    var texto by rememberSaveable { mutableStateOf("") }
    val desplazamiento = rememberScrollState()
    LaunchedEffect(grupo, texto) { desplazamiento.scrollTo(0) }
    val buscando = texto.isNotBlank()
    val visibles = filtrarDibujos(grupo, texto)
    fun elegirGrupo(nuevo: String?) {
        grupo = nuevo
        texto = ""
    }

    Dialogo(
        "Elige un dibujo", alCerrar, pie = { }, ancho = 760.dp, altoFijo = true, desplazamiento = desplazamiento,
        cabecera = {
            Column(Modifier.padding(top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CampoBusqueda("Buscar dibujo", texto, { texto = it.take(30) }, "Buscar: camarón, jugo, arroz…", Modifier.padding(horizontal = 24.dp))
                FilaDeslizable(24.dp, fondo = Tema.colores.tarjeta) {
                    item { FichaFiltro("Todos", !buscando && grupo == null, { elegirGrupo(null) }, icono = Iconos.cuadricula) }
                    items(gruposDeDibujos, key = { it.first }) { (nombre, dibujos) ->
                        FichaFiltro(nombre, !buscando && grupo == nombre, { elegirGrupo(nombre) }, dibujo = dibujos.first().clave)
                    }
                }
            }
        },
    ) {
        if (visibles.isEmpty()) EstadoVacio(Iconos.buscar, "No hay un dibujo para «${texto.trim()}»", "Prueba con otra palabra o elige un grupo.")
        visibles.forEach { (nombre, dibujos) ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (buscando || grupo == null) Text(nombre, Modifier.semantics { heading() }, style = Letra.fuerte)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dibujos.forEach { d -> CasillaDibujo(d, d.clave == elegido) { alElegir(d.clave) } }
                }
            }
        }
    }
}

@Composable
private fun CasillaDibujo(dibujo: DibujoMenu, actual: Boolean, alTocar: () -> Unit) {
    val c = Tema.colores
    Column(
        Modifier
            .width(88.dp)
            .semantics { selected = actual }
            .pulsable(
                Forma.control, if (actual) c.azulClaro else c.relleno,
                if (actual) BorderStroke(2.5.dp, c.azul) else null, hundir = .94f, alTocar = alTocar,
            )
            .heightIn(min = 104.dp)
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Dibujo(dibujo.clave)
        Text(dibujo.nombre, style = Letra.ayuda.copy(fontSize = 14.sp, lineHeight = 17.sp), textAlign = TextAlign.Center, maxLines = 2)
    }
}
