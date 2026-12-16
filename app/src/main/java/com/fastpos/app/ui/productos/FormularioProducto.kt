package com.fastpos.app.ui.productos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.Categoria
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ModoIva
import com.fastpos.app.datos.Producto
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.datos.dibujoSugerido
import com.fastpos.app.datos.dibujoVisible
import com.fastpos.app.datos.llevaIva
import com.fastpos.app.datos.nombreUsado
import com.fastpos.app.datos.nuevoId
import com.fastpos.app.dominio.aCentavos
import com.fastpos.app.dominio.comoPorcentaje
import com.fastpos.app.dominio.comoTextoEditable
import com.fastpos.app.dominio.normalizar
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.FichaFiltro
import com.fastpos.app.ui.componentes.FilaInterruptor
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.pulsable
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema
import com.fastpos.app.ui.vender.TarjetaProducto

internal val FRASES = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

@Composable
fun FormularioProducto(vm: PosViewModel, menu: Menu, previo: Producto?, alCerrar: () -> Unit) {
    val c = Tema.colores
    val ocupado by vm.ocupado.collectAsStateWithLifecycle()
    var nombre by rememberSaveable { mutableStateOf(previo?.nombre.orEmpty()) }
    var descripcion by rememberSaveable { mutableStateOf(previo?.descripcion.orEmpty()) }
    var codigo by rememberSaveable { mutableStateOf(previo?.codigo.orEmpty()) }
    var precio by rememberSaveable { mutableStateOf(previo?.precioCentavos?.comoTextoEditable().orEmpty()) }
    var categoriaId by rememberSaveable { mutableStateOf(previo?.categoriaId) }
    var conIva by rememberSaveable { mutableStateOf(previo?.conIva ?: false) }
    /** Null mientras el dueño no elija uno: se sugiere según el nombre y la categoría. */
    var dibujoElegido by rememberSaveable { mutableStateOf(previo?.dibujo) }
    var intento by rememberSaveable { mutableStateOf(false) }
    var masOpciones by rememberSaveable { mutableStateOf(false) }
    var eligiendoCategoria by rememberSaveable { mutableStateOf(false) }
    var eligiendoDibujo by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (codigo.isEmpty()) codigo = vm.codigoLibre() }

    val centavos = precio.aCentavos()?.takeIf { it > 0 }
    val categoria = menu.categorias.firstOrNull { it.id == categoriaId }
    val dibujo = dibujoElegido ?: dibujoSugerido(categoria?.nombre.orEmpty(), nombre)
    val codigoRepetido = menu.productos.any { it.producto.codigo.equals(codigo.trim(), ignoreCase = true) && it.producto.id != previo?.id }
    val errorCodigo = when {
        codigo.isBlank() -> "Escribe un código"
        codigoRepetido -> "Otro producto ya usa este código"
        else -> null
    }

    fun guardar() {
        intento = true
        if (errorCodigo != null) masOpciones = true
        if (nombre.isBlank() || centavos == null || categoria == null || errorCodigo != null) return
        vm.guardar(
            Producto(
                id = previo?.id ?: nuevoId(), codigo = codigo.trim(), nombre = nombre.trim(), descripcion = descripcion.trim(),
                categoriaId = categoria.id, precioCentavos = centavos, dibujo = dibujo, activo = previo?.activo ?: true,
                vendidosPrevios = previo?.vendidosPrevios ?: 0, conIva = conIva,
            ),
            alCerrar,
        )
    }

    val vistaPrevia: @Composable (Modifier) -> Unit = { m ->
        Column(m.clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Así se verá al vender", style = Letra.ayuda, color = c.texto)
            TarjetaProducto(
                ProductoMenu(
                    Producto("", "", nombre.ifBlank { "Nombre del producto" }, "", "", centavos ?: 0, dibujo),
                    categoria ?: Categoria("", "", 0), menu.tarifaGeneral,
                ),
                cantidad = 0,
            ) { }
        }
    }
    val cambiarDibujo = @Composable { Boton("Cambiar dibujo", { eligiendoDibujo = true }, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO) }
    val datos: @Composable () -> Unit = {
        Campo(
            "Nombre", nombre, { nombre = it.take(60) }, ejemplo = "Ejemplo: Encebollado mixto",
            error = if (intento && nombre.isBlank()) "Escribe el nombre" else null, teclado = FRASES,
        )
        Campo(
            "Precio al cliente", precio, { precio = it.take(10) }, ejemplo = "0,00", prefijo = "$", estilo = Letra.seccion,
            error = if (intento && centavos == null) "Escribe un precio mayor a cero" else null,
            ayuda = when {
                previo != null -> "Solo cambia las ventas nuevas."
                llevaIva(menu.modoIva, conIva) -> "Con IVA incluido."
                else -> null
            },
            teclado = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        if (menu.modoIva == ModoIva.POR_PRODUCTO) {
            val tarifa = menu.tarifaGeneral.puntosBase.comoPorcentaje()
            FilaInterruptor("Agregar IVA", if (conIva) "El precio ya incluye el $tarifa." else "Se vende sin IVA.", conIva) { conIva = it }
        }
        val faltaCategoria = intento && categoria == null
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Categoría", style = Letra.fuerte)
            Row(
                Modifier
                    .fillMaxWidth()
                    .pulsable(
                        Forma.control, c.tarjeta,
                        BorderStroke(if (faltaCategoria) 2.dp else 1.dp, if (faltaCategoria) c.error else c.bordeCampo), hundir = .985f,
                    ) { eligiendoCategoria = true }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(categoria?.nombre ?: "Elegir categoría", Modifier.weight(1f), color = if (categoria == null) c.deshabTexto else c.titulo)
                Icon(Iconos.flecha, null, Modifier.size(18.dp), tint = c.texto)
            }
            if (faltaCategoria) Text("Elige una categoría", style = Letra.ayuda, color = c.error)
        }
        Column {
            Row(
                Modifier.pulsable(Forma.chica, c.tarjeta) { masOpciones = !masOpciones }.heightIn(min = 48.dp).padding(end = 10.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                Icon(Iconos.flecha, null, Modifier.size(16.dp).rotate(if (masOpciones) -90f else 90f), tint = c.azul)
                Text(if (masOpciones) "Menos opciones" else "Más opciones", style = Letra.fuerte, color = c.azul)
            }
            AnimatedVisibility(masOpciones) {
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Campo("Qué incluye", descripcion, { descripcion = it.take(200) }, ejemplo = "Ejemplo: arroz, patacones y jugo", teclado = FRASES)
                    Campo(
                        "Código", codigo, { codigo = it.take(25) }, error = errorCodigo.takeIf { intento || codigoRepetido },
                        ayuda = "Sirve para buscarlo y saldrá en la factura.",
                    )
                }
            }
        }
    }

    Dialogo(
        if (previo == null) "Nuevo producto" else "Editar producto", alCerrar, ancho = 860.dp, fallo = vm.falloVisible(),
        pie = { Boton("Guardar producto", ::guardar, Modifier.fillMaxWidth(), grande = true, habilitado = !ocupado) },
    ) {
        BoxWithConstraints {
            if (maxWidth >= 620.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Column(Modifier.width(224.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        vistaPrevia(Modifier.fillMaxWidth())
                        cambiarDibujo()
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { datos() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    datos()
                    vistaPrevia(Modifier.fillMaxWidth())
                    cambiarDibujo()
                }
            }
        }
    }

    if (eligiendoDibujo) {
        SelectorDibujo(dibujo, { eligiendoDibujo = false }) {
            dibujoElegido = it
            eligiendoDibujo = false
        }
    }
    if (eligiendoCategoria) {
        SelectorCategoria(
            menu.categorias, categoriaId, ocupado, vm.falloVisible(), { eligiendoCategoria = false },
            alElegir = {
                categoriaId = it
                eligiendoCategoria = false
            },
            alCrear = { nueva ->
                vm.crearCategoria(nueva) {
                    categoriaId = it.id
                    eligiendoCategoria = false
                }
            },
        )
    }
}

/** Buscar, elegir o crear en el mismo lugar: lo escrito que no existe se ofrece como categoría nueva. */
@Composable
private fun SelectorCategoria(
    categorias: List<Categoria>,
    elegida: String?,
    ocupado: Boolean,
    fallo: String?,
    alCerrar: () -> Unit,
    alElegir: (String) -> Unit,
    alCrear: (String) -> Unit,
) {
    var texto by rememberSaveable { mutableStateOf("") }
    val buscado = normalizar(texto.trim())
    val visibles = categorias.filter { buscado in normalizar(it.nombre) }
    val nueva = texto.trim().takeIf { t -> t.isNotEmpty() && !categorias.nombreUsado(t) }
    Dialogo("Categoría", alCerrar, ancho = 620.dp, fallo = fallo, pie = {
        if (nueva != null) {
            Boton("Crear «$nueva»", { alCrear(nueva) }, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO, habilitado = !ocupado, icono = Iconos.mas)
        }
    }) {
        Campo(
            "Buscar o crear categoría", texto, { texto = it.take(40) }, ejemplo = "Buscar o escribir una nueva",
            icono = Iconos.buscar, mostrarEtiqueta = false, teclado = FRASES,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visibles.forEach { FichaFiltro(it.nombre, it.id == elegida, { alElegir(it.id) }, dibujo = it.dibujoVisible()) }
        }
    }
}
