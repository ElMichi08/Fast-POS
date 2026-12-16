package com.fastpos.app.ui.componentes

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.fastpos.app.R
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Dibujos para los productos. La mayoría son de Fluent Emoji (Microsoft, licencia MIT: assets/licencias);
 * plato, desayuno, bolón, sopa, ceviche, botella, para llevar y otro son propios.
 */
class DibujoMenu(val clave: String, val nombre: String, @param:DrawableRes val recurso: Int)

val gruposDeDibujos: List<Pair<String, List<DibujoMenu>>> = listOf(
    "Platos" to listOf(
        DibujoMenu("plato", "Plato", R.drawable.d_plato),
        DibujoMenu("cubiertos", "Almuerzo", R.drawable.d_cubiertos),
        DibujoMenu("desayuno", "Desayuno", R.drawable.d_desayuno),
        DibujoMenu("bolon", "Bolón", R.drawable.d_bolon),
        DibujoMenu("sopa", "Sopa", R.drawable.d_sopa),
        DibujoMenu("tazon", "Tazón", R.drawable.d_tazon),
        DibujoMenu("cazuela", "Cazuela", R.drawable.d_cazuela),
        DibujoMenu("plato_hondo", "Plato hondo", R.drawable.d_plato_hondo),
        DibujoMenu("arroz", "Arroz", R.drawable.d_arroz),
        DibujoMenu("arroz_salsa", "Arroz con salsa", R.drawable.d_arroz_salsa),
        DibujoMenu("paella", "Arroz marinero", R.drawable.d_paella),
        DibujoMenu("tallarin", "Tallarín", R.drawable.d_tallarin),
        DibujoMenu("ensalada", "Ensalada", R.drawable.d_ensalada),
        DibujoMenu("bandeja", "Bandeja", R.drawable.d_bandeja),
    ),
    "Mariscos" to listOf(
        DibujoMenu("ceviche", "Ceviche", R.drawable.d_ceviche),
        DibujoMenu("camaron", "Camarón", R.drawable.d_camaron),
        DibujoMenu("pescado", "Pescado", R.drawable.d_pescado),
        DibujoMenu("pez", "Pez", R.drawable.d_pez),
        DibujoMenu("cangrejo", "Cangrejo", R.drawable.d_cangrejo),
        DibujoMenu("langosta", "Langosta", R.drawable.d_langosta),
        DibujoMenu("calamar", "Calamar", R.drawable.d_calamar),
        DibujoMenu("concha", "Concha", R.drawable.d_concha),
    ),
    "Carnes y huevos" to listOf(
        DibujoMenu("pollo", "Pollo", R.drawable.d_pollo),
        DibujoMenu("carne", "Carne", R.drawable.d_carne),
        DibujoMenu("costilla", "Costilla", R.drawable.d_costilla),
        DibujoMenu("tocino", "Tocino", R.drawable.d_tocino),
        DibujoMenu("huevo", "Huevo frito", R.drawable.d_huevo),
        DibujoMenu("huevo_duro", "Huevo", R.drawable.d_huevo_duro),
    ),
    "Comida rápida" to listOf(
        DibujoMenu("hamburguesa", "Hamburguesa", R.drawable.d_hamburguesa),
        DibujoMenu("hot_dog", "Hot dog", R.drawable.d_hot_dog),
        DibujoMenu("papas", "Papas", R.drawable.d_papas),
        DibujoMenu("pizza", "Pizza", R.drawable.d_pizza),
        DibujoMenu("sanduche", "Sánduche", R.drawable.d_sanduche),
        DibujoMenu("taco", "Taco", R.drawable.d_taco),
        DibujoMenu("burrito", "Burrito", R.drawable.d_burrito),
    ),
    "Porciones" to listOf(
        DibujoMenu("pan", "Pan", R.drawable.d_pan),
        DibujoMenu("queso", "Queso", R.drawable.d_queso),
        DibujoMenu("papa", "Papa", R.drawable.d_papa),
        DibujoMenu("yuca", "Yuca o camote", R.drawable.d_yuca),
        DibujoMenu("choclo", "Choclo", R.drawable.d_choclo),
        DibujoMenu("aguacate", "Aguacate", R.drawable.d_aguacate),
        DibujoMenu("panqueques", "Panqueques", R.drawable.d_panqueques),
    ),
    "Bebidas" to listOf(
        DibujoMenu("bebida", "Botella", R.drawable.d_bebida),
        DibujoMenu("jugo", "Vaso", R.drawable.d_jugo),
        DibujoMenu("batido", "Batido", R.drawable.d_batido),
        DibujoMenu("coctel", "Cóctel", R.drawable.d_coctel),
        DibujoMenu("cerveza", "Cerveza", R.drawable.d_cerveza),
        DibujoMenu("cafe", "Café", R.drawable.d_cafe),
        DibujoMenu("te", "Té", R.drawable.d_te),
        DibujoMenu("leche", "Leche", R.drawable.d_leche),
    ),
    "Frutas" to listOf(
        DibujoMenu("banano", "Banano", R.drawable.d_banano),
        DibujoMenu("coco", "Coco", R.drawable.d_coco),
        DibujoMenu("pina", "Piña", R.drawable.d_pina),
        DibujoMenu("frutilla", "Frutilla", R.drawable.d_frutilla),
        DibujoMenu("limon", "Limón", R.drawable.d_limon),
        DibujoMenu("naranja", "Naranja", R.drawable.d_naranja),
    ),
    "Postres" to listOf(
        DibujoMenu("helado", "Helado", R.drawable.d_helado),
        DibujoMenu("cono", "Cono", R.drawable.d_cono),
        DibujoMenu("pastel", "Pastel", R.drawable.d_pastel),
        DibujoMenu("flan", "Flan", R.drawable.d_flan),
        DibujoMenu("galleta", "Galleta", R.drawable.d_galleta),
        DibujoMenu("dona", "Dona", R.drawable.d_dona),
    ),
    "Otros" to listOf(
        DibujoMenu("llevar", "Para llevar", R.drawable.d_llevar),
        DibujoMenu("caja", "Caja", R.drawable.d_caja),
        DibujoMenu("generico", "Otro", R.drawable.d_generico),
    ),
)

private val porClave = gruposDeDibujos.flatMap { it.second }.associateBy { it.clave }

/** Una clave desconocida, por ejemplo de una versión futura, se muestra con el dibujo genérico. */
fun dibujo(clave: String): DibujoMenu = porClave[clave] ?: porClave.getValue("generico")

private const val LADO = 48
private val imagenes = ConcurrentHashMap<Int, ImageBitmap>()

/**
 * Cada dibujo se convierte en imagen una sola vez. Como vector, cada tarjeta volvería a armar todas sus figuras al aparecer.
 */
fun imagenDe(dibujo: DibujoMenu, contexto: Context): ImageBitmap = imagenes.getOrPut(dibujo.recurso) {
    val lado = (LADO * contexto.resources.displayMetrics.density).roundToInt()
    ContextCompat.getDrawable(contexto, dibujo.recurso)!!.toBitmap(lado, lado).asImageBitmap().also { it.prepareToDraw() }
}

/** Se llama al abrir, fuera del hilo de la pantalla, para que la primera lista ya los encuentre listos. */
fun prepararDibujos(contexto: Context) = porClave.values.forEach { imagenDe(it, contexto) }
