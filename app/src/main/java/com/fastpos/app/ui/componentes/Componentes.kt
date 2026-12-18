package com.fastpos.app.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Movimiento
import com.fastpos.app.ui.tema.Tema

/** Superficie que responde al dedo: se hunde un poco al tocarla y regresa con un resorte suave. */
@Composable
fun Modifier.pulsable(
    forma: Shape,
    fondo: Color,
    borde: BorderStroke? = null,
    habilitado: Boolean = true,
    hundir: Float = 0.97f,
    rol: Role = Role.Button,
    alTocar: () -> Unit,
): Modifier {
    val fuente = remember { MutableInteractionSource() }
    val base = if (Tema.ligero) {
        // La onda al tocar se mantiene: es la respuesta más barata.
        Modifier.clip(forma).background(fondo)
    } else {
        val presionado by fuente.collectIsPressedAsState()
        val escala by animateFloatAsState(
            if (presionado) hundir else 1f,
            if (presionado) tween(70) else spring(dampingRatio = 0.6f, stiffness = 700f),
            label = "presion",
        )
        val color = animateColorAsState(fondo, tween(Movimiento.CORTO), label = "fondo")
        Modifier
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .clip(forma)
            .drawBehind { drawRect(color.value) }
    }
    return this
        .then(base)
        .then(if (borde != null) Modifier.border(borde, forma) else Modifier)
        .clickable(fuente, ripple(), habilitado, role = rol, onClick = alTocar)
}

enum class TipoBoton { PRIMARIO, EXITO, SECUNDARIO, PELIGRO }

@Composable
fun Boton(
    texto: String,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    tipo: TipoBoton = TipoBoton.PRIMARIO,
    habilitado: Boolean = true,
    icono: ImageVector? = null,
    grande: Boolean = false,
) {
    val c = Tema.colores
    val fondo = when {
        !habilitado -> c.deshabFondo
        tipo == TipoBoton.PRIMARIO -> c.accion
        tipo == TipoBoton.EXITO -> c.exito
        tipo == TipoBoton.PELIGRO -> c.errorClaro
        else -> c.tarjeta
    }
    val color = when {
        !habilitado -> c.deshabTexto
        tipo == TipoBoton.SECUNDARIO -> c.titulo
        tipo == TipoBoton.PELIGRO -> c.error
        else -> c.sobreAccion
    }
    val borde = when {
        !habilitado -> null
        tipo == TipoBoton.SECUNDARIO -> BorderStroke(1.5.dp, c.bordeCampo)
        tipo == TipoBoton.PELIGRO -> BorderStroke(1.5.dp, c.error)
        else -> null
    }
    Row(
        modifier
            .pulsable(Forma.control, fondo, borde, habilitado, alTocar = alTocar)
            .defaultMinSize(minHeight = if (grande && !Tema.baja) 60.dp else 50.dp)
            .padding(horizontal = if (Tema.justa) 14.dp else 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) Icon(icono, null, Modifier.size(22.dp), tint = color)
        Text(texto, style = if (grande) Letra.seccion else Letra.boton, color = color, textAlign = TextAlign.Center)
    }
}

@Composable
fun BotonIcono(
    icono: ImageVector,
    descripcion: String,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Tema.colores.titulo,
    fondo: Color = Color.Transparent,
    tamano: Dp = 48.dp,
) {
    Box(modifier.size(tamano).pulsable(Forma.chica, fondo, hundir = 0.9f, alTocar = alTocar), Alignment.Center) {
        Icon(icono, descripcion, Modifier.size(22.dp), tint = color)
    }
}

@Composable
fun Ficha(texto: String, elegida: Boolean, alTocar: () -> Unit, modifier: Modifier = Modifier) {
    val c = Tema.colores
    val color by animateColorAsState(if (elegida) c.sobreAccion else c.titulo, tween(Movimiento.CORTO), label = "ficha")
    Box(
        modifier
            .semantics { selected = elegida }
            .pulsable(
                Forma.pildora, if (elegida) c.accion else c.tarjeta,
                BorderStroke(1.dp, if (elegida) c.accion else c.borde), rol = Role.Tab, alTocar = alTocar,
            )
            .defaultMinSize(minWidth = 46.dp, minHeight = 46.dp)
            .padding(horizontal = if (Tema.justa) 10.dp else 18.dp),
        Alignment.Center,
    ) {
        TextoUnaLinea(texto, estilo = Letra.cuerpo.copy(fontWeight = FontWeight.Medium), color = color)
    }
}

/** Filtro o categoría: con dibujo se reconoce antes de leerlo. */
@Composable
fun FichaFiltro(
    texto: String,
    elegida: Boolean,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    dibujo: String? = null,
    icono: ImageVector? = null,
    cantidad: Int? = null,
    colorIcono: Color? = null,
) {
    val c = Tema.colores
    val color by animateColorAsState(if (elegida) c.azul else c.titulo, tween(Movimiento.CORTO), label = "filtro")
    Row(
        modifier
            .semantics {
                selected = elegida
                if (cantidad != null) contentDescription = "$texto ($cantidad)"
            }
            .pulsable(
                Forma.tarjeta, if (elegida) c.azulClaro else c.tarjeta,
                BorderStroke(if (elegida) 2.dp else 1.dp, if (elegida) c.azul else c.borde), rol = Role.Tab, alTocar = alTocar,
            )
            .heightIn(min = 52.dp)
            .padding(start = if (dibujo != null || icono != null) 12.dp else 18.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dibujo != null) Dibujo(dibujo, tamano = 30.dp)
        if (icono != null) Icon(icono, null, Modifier.size(22.dp), tint = colorIcono ?: if (elegida) c.azul else c.texto)
        Text(texto, style = Letra.cuerpo.copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (cantidad != null) Text(cantidad.toString(), style = Letra.ayuda, color = if (elegida) c.azul else c.texto, maxLines = 1)
    }
}

class Pestana(val texto: String, val cantidad: Int?, val elegida: Boolean, val alTocar: () -> Unit)

/** Cambia de vista dentro de una pantalla. Todas las pestañas se ven siempre, también en equipos angostos. */
@Composable
fun Pestanas(pestanas: List<Pestana>, compacta: Boolean, modifier: Modifier = Modifier) {
    val c = Tema.colores
    Row(
        modifier.clip(Forma.tarjeta).background(c.tarjeta).border(1.dp, c.borde, Forma.tarjeta).padding(4.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        pestanas.forEach { p ->
            val color by animateColorAsState(if (p.elegida) c.azul else c.titulo, tween(Movimiento.CORTO), label = "pestana")
            val contenido = @Composable {
                TextoUnaLinea(p.texto, estilo = if (compacta) Letra.ayuda.copy(fontWeight = FontWeight.SemiBold) else Letra.fuerte, color = color)
                if (p.cantidad != null) Text(p.cantidad.toString(), style = Letra.ayuda, color = if (p.elegida) c.azul else c.texto, maxLines = 1)
            }
            Box(
                (if (compacta) Modifier.weight(1f) else Modifier)
                    .semantics {
                        selected = p.elegida
                        if (p.cantidad != null) contentDescription = "${p.texto} (${p.cantidad})"
                    }
                    .pulsable(Forma.chica, if (p.elegida) c.azulClaro else c.tarjeta, rol = Role.Tab, alTocar = p.alTocar)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = if (compacta) 2.dp else 18.dp, vertical = 4.dp),
                Alignment.Center,
            ) {
                if (compacta) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { contenido() }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { contenido() }
                }
            }
        }
    }
}

@Composable
fun Campo(
    etiqueta: String,
    valor: String,
    alCambiar: (String) -> Unit,
    modifier: Modifier = Modifier,
    ejemplo: String = "",
    prefijo: String? = null,
    error: String? = null,
    ayuda: String? = null,
    teclado: KeyboardOptions = KeyboardOptions.Default,
    icono: ImageVector? = null,
    mostrarEtiqueta: Boolean = true,
    estilo: TextStyle = Letra.cuerpo,
    /** Para contraseñas: muestra puntos en lugar de letras. */
    oculto: Boolean = false,
    final: (@Composable () -> Unit)? = null,
) {
    val c = Tema.colores
    val fuente = remember { MutableInteractionSource() }
    val enfocado by fuente.collectIsFocusedAsState()
    val colorBorde by animateColorAsState(
        when {
            error != null -> c.error
            enfocado -> c.azul
            else -> c.bordeCampo
        },
        tween(Movimiento.CORTO), label = "borde",
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (mostrarEtiqueta) Text(etiqueta, style = Letra.fuerte, modifier = Modifier.clearAndSetSemantics { })
        BasicTextField(
            value = valor,
            onValueChange = alCambiar,
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = etiqueta
                if (error != null) error(error)
            },
            textStyle = estilo.copy(color = c.titulo),
            singleLine = true,
            keyboardOptions = teclado,
            visualTransformation = if (oculto) PasswordVisualTransformation() else VisualTransformation.None,
            interactionSource = fuente,
            cursorBrush = SolidColor(c.azul),
            decorationBox = { interno ->
                Row(
                    Modifier
                        .clip(Forma.control)
                        .background(c.tarjeta)
                        .border(if (enfocado || error != null) 2.dp else 1.dp, colorBorde, Forma.control)
                        .heightIn(min = 52.dp)
                        .padding(start = 14.dp, end = if (final != null) 4.dp else 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icono != null) Icon(icono, null, Modifier.size(22.dp), tint = c.texto)
                    if (prefijo != null) Text(prefijo, style = estilo, color = c.texto)
                    Box(Modifier.weight(1f), Alignment.CenterStart) {
                        if (valor.isEmpty()) Text(ejemplo, style = estilo, color = c.deshabTexto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        interno()
                    }
                    final?.invoke()
                }
            },
        )
        AnimatedVisibility(error != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Text(error.orEmpty(), style = Letra.ayuda.copy(fontWeight = FontWeight.SemiBold), color = c.error)
        }
        if (ayuda != null && error == null) Text(ayuda, style = Letra.ayuda, color = c.texto)
    }
}

@Composable
fun CampoBusqueda(etiqueta: String, valor: String, alCambiar: (String) -> Unit, ejemplo: String, modifier: Modifier = Modifier) {
    Campo(
        etiqueta, valor, alCambiar, modifier.fillMaxWidth(), ejemplo, icono = Iconos.buscar, mostrarEtiqueta = false,
        final = if (valor.isEmpty()) null else {
            { BotonIcono(Iconos.cerrar, "Borrar la búsqueda", { alCambiar("") }, color = Tema.colores.texto, tamano = 44.dp) }
        },
    )
}

/** Texto de una línea que se achica si no cabe, en vez de partirse o cortarse. */
@Composable
fun TextoUnaLinea(texto: String, modifier: Modifier = Modifier, estilo: TextStyle = Letra.cuerpo, color: Color = Tema.colores.titulo) {
    val tamano = if (Tema.justa) TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = estilo.fontSize, stepSize = 0.5.sp) else null
    Text(texto, modifier, style = estilo, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, autoSize = tamano)
}

@Composable
fun TituloPantalla(texto: String, modifier: Modifier = Modifier) {
    TextoUnaLinea(texto, modifier.semantics { heading() }, if (Tema.baja) Letra.seccion else Letra.pantalla)
}

/** El importe sube al crecer y baja al disminuir, para que se note qué cambió. */
@Composable
fun CifraAnimada(
    centavos: Long,
    estilo: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Tema.colores.titulo,
    /** Achica la letra si no cabe: a un importe nunca le pueden faltar cifras. */
    ajustar: Boolean = false,
) {
    // Ajustar obliga a medir el texto varias veces: solo se hace si de verdad puede faltar espacio.
    val tamano = if (ajustar) TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = estilo.fontSize) else null
    if (Tema.ligero) {
        Text(centavos.comoDinero(), modifier, style = estilo, color = color, maxLines = 1, autoSize = tamano)
        return
    }
    AnimatedContent(
        targetState = centavos,
        modifier = modifier,
        transitionSpec = {
            val s = if (targetState > initialState) 1 else -1
            (slideInVertically(tween(Movimiento.CORTO, easing = Movimiento.salida)) { s * it / 2 } + fadeIn(tween(Movimiento.CORTO))) togetherWith
                (slideOutVertically(tween(Movimiento.CORTO)) { -s * it / 2 } + fadeOut(tween(90))) using SizeTransform(clip = false)
        },
        contentAlignment = Alignment.CenterEnd,
        label = "cifra",
    ) { Text(it.comoDinero(), style = estilo, color = color, maxLines = 1, autoSize = tamano) }
}

@Composable
fun FilaInterruptor(titulo: String, texto: String, activo: Boolean, alCambiar: (Boolean) -> Unit) {
    val c = Tema.colores
    Row(
        Modifier
            .fillMaxWidth().clip(Forma.control).background(c.relleno)
            .toggleable(activo, role = Role.Switch, onValueChange = alCambiar)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Letra.fuerte)
            Text(texto, style = Letra.ayuda, color = c.texto)
        }
        Switch(
            activo, null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.accion, checkedThumbColor = c.sobreAccion,
                uncheckedTrackColor = c.tarjeta, uncheckedThumbColor = c.bordeCampo, uncheckedBorderColor = c.bordeCampo,
            ),
        )
    }
}

@Composable
fun Dibujo(clave: String, modifier: Modifier = Modifier, tamano: Dp = 44.dp) {
    val contexto = LocalContext.current
    Image(imagenDe(dibujo(clave), contexto), null, modifier.size(tamano), filterQuality = FilterQuality.Medium)
}

@Composable
fun Dialogo(
    titulo: String,
    alCerrar: () -> Unit,
    pie: @Composable () -> Unit,
    ancho: Dp = 560.dp,
    /** Queda fija arriba mientras el contenido se desplaza. */
    cabecera: (@Composable () -> Unit)? = null,
    /** Ocupa todo el alto, para que no salte cuando el contenido cambia de tamaño. */
    altoFijo: Boolean = false,
    /** Por qué no se pudo completar la acción del pie. */
    fallo: String? = null,
    desplazamiento: ScrollState = rememberScrollState(),
    contenido: @Composable ColumnScope.() -> Unit,
) {
    val c = Tema.colores
    Dialog(alCerrar, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false)) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        val entrada by animateFloatAsState(if (visible) 1f else 0f, tween(280, easing = Movimiento.salida), label = "dialogo")
        val apretado = Tema.baja || Tema.justa
        val lado = if (apretado) 16.dp else 24.dp
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(if (apretado) 8.dp else 16.dp), Alignment.Center) {
            Column(
                Modifier
                    .graphicsLayer {
                        // Sin cambiar de tamaño ni usar otra capa: así no se vuelve a dibujar cada letra en cada cuadro.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = entrada
                        translationY = (1 - entrada) * 28.dp.toPx()
                    }
                    .widthIn(max = ancho)
                    .fillMaxWidth()
                    .clip(Forma.tarjeta)
                    .background(c.tarjeta),
            ) {
                Row(Modifier.padding(start = lado, end = if (apretado) 8.dp else 12.dp, top = if (apretado) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    TituloPantalla(titulo, Modifier.weight(1f))
                    BotonIcono(Iconos.cerrar, "Cerrar", alCerrar, fondo = c.relleno)
                }
                cabecera?.invoke()
                Column(
                    Modifier.weight(1f, fill = altoFijo).verticalScroll(desplazamiento).padding(horizontal = lado, vertical = if (Tema.baja) 6.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    content = contenido,
                )
                Column(Modifier.padding(start = lado, end = lado, bottom = if (Tema.baja) 10.dp else if (apretado) 16.dp else 22.dp, top = 6.dp), Arrangement.spacedBy(10.dp)) {
                    if (fallo != null) {
                        Row(
                            Modifier
                                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }
                                .fillMaxWidth().clip(Forma.control).background(c.errorClaro).padding(horizontal = 14.dp, vertical = 10.dp),
                            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                        ) {
                            Icon(Iconos.alerta, null, Modifier.size(22.dp), tint = c.error)
                            Text(fallo, color = c.titulo)
                        }
                    }
                    pie()
                }
            }
        }
    }
}

@Composable
fun EstadoVacio(icono: ImageVector, titulo: String, texto: String, modifier: Modifier = Modifier, acciones: @Composable () -> Unit = {}) {
    val c = Tema.colores
    Column(
        modifier.fillMaxWidth().padding(if (Tema.baja) 14.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!Tema.baja) {
            Box(Modifier.size(64.dp).clip(Forma.pildora).background(c.azulClaro), Alignment.Center) {
                Icon(icono, null, Modifier.size(30.dp), tint = c.azul)
            }
        }
        Text(titulo, style = Letra.seccion, textAlign = TextAlign.Center)
        Text(texto, Modifier.widthIn(max = 420.dp), color = c.texto, textAlign = TextAlign.Center)
        acciones()
    }
}

/** El motivo del fallo queda junto al botón para reintentar sin buscarlo. */
@Composable
fun BotonImprimir(texto: String, imprimiendo: Boolean, fallo: String?, alImprimir: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (fallo != null) Text("No se imprimió la comanda. $fallo", style = Letra.ayuda, color = Tema.colores.error)
        Boton(
            when {
                imprimiendo -> "Imprimiendo…"
                fallo != null -> "Reintentar comanda"
                else -> texto
            },
            alImprimir, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO, habilitado = !imprimiendo, icono = Iconos.imprimir,
        )
    }
}
