package com.fastpos.app.datos

import com.fastpos.app.dominio.normalizar

/**
 * De lo más específico a lo más general: gana la primera regla que coincide.
 * Cada texto debe empezar una palabra; si termina en espacio, debe ser la palabra completa.
 */
private val reglas: List<Pair<String, List<String>>> = listOf(
    "llevar" to listOf("llevar", "domicilio", "tarrina"),
    "batido" to listOf("batido", "milkshake"),
    "coco" to listOf("jugo de coco", "jarra de coco"),
    "naranja" to listOf("jugo de naranja ", "jarra de naranja "),
    "limon" to listOf("limonada", "jarra limonada"),
    "jugo" to listOf("jugo de", "jarra", "jugos"),
    "cerveza" to listOf("cerveza", "pilsener"),
    "te" to listOf("aromatica", "te ", "fuze tea", "agua aromatica"),
    "bebida" to listOf("gaseosa", "coca cola", "agua ", "guitig", "bebida"),
    "desayuno" to listOf("desayuno normal", "desayuno mixto", "combo"),
    "bolon" to listOf("bolon", "majado", "tigrillo"),
    "sopa" to listOf("encebollado", "sopa", "caldo", "bandera", "maremoto", "levanta muerto"),
    "cazuela" to listOf("cazuela"),
    "tallarin" to listOf("tallarin", "spaghetti", "fideo"),
    "ceviche" to listOf("ceviche"),
    "hamburguesa" to listOf("hamburguesa"),
    "hot_dog" to listOf("hot dog", "salchicha"),
    "pizza" to listOf("pizza"),
    "sanduche" to listOf("sanduche", "sandwich"),
    "taco" to listOf("taco ", "tacos"),
    "burrito" to listOf("burrito"),
    "ensalada" to listOf("ensalada"),
    "papas" to listOf("papi", "porcion de papas", "salchipapa", "papas fritas"),
    "concha" to listOf("concha", "ostion", "ostra"),
    "langosta" to listOf("langosta"),
    "cangrejo" to listOf("cangrejo"),
    "calamar" to listOf("calamar", "pulpo"),
    "paella" to listOf("arroz con", "arroz mixto", "arroz marinero"),
    "camaron" to listOf("camaron", "langostino", "marisco", "picadita"),
    "pescado" to listOf("pescad", "pargo", "albacora", "corvina", "tilapia"),
    "pollo" to listOf("pollo", "alitas"),
    "costilla" to listOf("costilla", "chuleta"),
    "carne" to listOf("carne", "chancho", "higado", "lengua", "guata", "lomo", "longaniza", "asado"),
    "papas" to listOf("papas"),
    "huevo_duro" to listOf("huevos duros", "huevo duro"),
    "huevo" to listOf("huevo"),
    "arroz" to listOf("arroz"),
    "yuca" to listOf("yuca", "camote"),
    "banano" to listOf("patacon", "chifle", "maduro", "banano"),
    "plato_hondo" to listOf("menestra"),
    "panqueques" to listOf("panqueque", "waffle"),
    "pan" to listOf("pan ", "panes"),
    "queso" to listOf("queso"),
    "choclo" to listOf("choclo"),
    "aguacate" to listOf("aguacate"),
    "helado" to listOf("helado"),
    "pastel" to listOf("pastel", "torta", "cake"),
    "flan" to listOf("flan"),
    "galleta" to listOf("galleta"),
    "dona" to listOf("dona ", "donas"),
    "cafe" to listOf("cafe", "capuchino", "chocolate"),
    "leche" to listOf("leche"),
    "cubiertos" to listOf("almuerzo", "menu "),
    "desayuno" to listOf("desayuno"),
)

/** Elige un dibujo por el nombre y, si no dice nada, por la categoría. El dueño puede cambiarlo. */
fun dibujoSugerido(categoria: String, nombre: String): String {
    fun segun(texto: String): String? {
        val t = " " + normalizar(texto).replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        return reglas.firstOrNull { (_, palabras) -> palabras.any { " $it" in t } }?.first
    }
    return segun(nombre) ?: segun(categoria) ?: "plato"
}
