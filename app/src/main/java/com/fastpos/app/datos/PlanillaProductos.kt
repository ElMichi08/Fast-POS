package com.fastpos.app.datos

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2
import org.xml.sax.helpers.DefaultHandler

data class FilaProducto(
    val codigo: String,
    val nombre: String,
    val descripcion: String,
    val categoria: String,
    val precioCentavos: Long,
    val activo: Boolean,
    val vendidos: Int,
)

/** @param filasInvalidas no tienen nombre, o su precio no se entiende. */
data class Planilla(val filas: List<FilaProducto>, val filasInvalidas: Int)

class PlanillaInvalida(mensaje: String) : Exception(mensaje)

/** Lee la primera hoja de un .xlsx con una fila de títulos. No necesita librerías externas. */
object PlanillaProductos {
    /** Lo que se guarda en memoria, y lo que se recorre del archivo aunque se ignore. */
    private const val MAXIMO_UTIL = 12 * 1024 * 1024
    private const val MAXIMO_TOTAL = 80L * 1024 * 1024
    private const val MAXIMO_FILAS = 20_000
    private const val TEXTOS = "xl/sharedStrings.xml"
    private const val HOJA = "xl/worksheets/sheet"
    private val PRECIO_MAXIMO = BigDecimal("99999.99")
    private val ESPACIOS = Regex("\\s+")

    /** @param numero Excel la guardó como número, así que el punto siempre es decimal. */
    internal class Celda(val texto: String, val numero: Boolean)

    /** Las filas de la primera hoja, con sus celdas por columna. La primera fila son los títulos. */
    internal fun leerTabla(entrada: InputStream): List<Map<Int, Celda>> {
        val partes = abrir(entrada)
        val hoja = partes[HOJA]
            ?: throw PlanillaInvalida("El archivo no es una planilla de Excel (.xlsx).")
        val textos = partes[TEXTOS]?.let(::leerTextos).orEmpty()
        return leerFilas(hoja, textos)
    }

    fun leer(entrada: InputStream): Planilla {
        val filas = leerTabla(entrada)
        val titulos = filas.firstOrNull()?.mapValues { clave(it.value.texto) }
            ?: throw PlanillaInvalida("La planilla está vacía.")

        fun columna(vararg nombres: String) = titulos.entries.firstOrNull { it.value in nombres }?.key
        val cNombre = columna("nombre", "producto")
        val cPrecio = columna("pventa", "precio", "precioventa", "pvp")
        if (cNombre == null || cPrecio == null) throw PlanillaInvalida("Faltan las columnas «Nombre» y «P. venta».")
        val cCodigo = columna("codigo")
        val cDescripcion = columna("descripcion")
        val cCategoria = columna("categorias", "categoria")
        val cEstado = columna("estado")
        val cStock = columna("stock")

        var invalidas = 0
        val productos = filas.drop(1).mapNotNull { fila ->
            fun dato(c: Int?) = c?.let { fila[it]?.texto }?.replace(ESPACIOS, " ")?.trim().orEmpty()
            val nombre = dato(cNombre)
            val precio = fila[cPrecio]?.let(::centavos)
            if (nombre.isEmpty() || precio == null) {
                // Las filas que solo traen formato o una fórmula no son productos.
                if (nombre.isNotEmpty() || dato(cPrecio).isNotEmpty()) invalidas++
                return@mapNotNull null
            }
            val stock = dato(cStock).toBigDecimalOrNull()?.takeIf { it.abs() <= UNIDADES_MAXIMAS && it.scale() in ESCALAS } ?: BigDecimal.ZERO
            val descripcion = legible(dato(cDescripcion))
            FilaProducto(
                codigo = dato(cCodigo).take(25).trim(),
                nombre = legible(nombre),
                descripcion = descripcion.takeUnless { it.equals(nombre, ignoreCase = true) }.orEmpty(),
                categoria = legible(dato(cCategoria)).ifEmpty { "Otros" },
                precioCentavos = precio,
                activo = !clave(dato(cEstado)).startsWith("desactiv") && !clave(dato(cEstado)).startsWith("inactiv"),
                // El sistema anterior resta existencias sin reponerlas: el negativo equivale a lo vendido.
                vendidos = if (stock.signum() < 0) stock.negate().setScale(0, RoundingMode.HALF_UP).toInt() else 0,
            )
        }
        return Planilla(productos, invalidas)
    }

    // Fuera de estos límites, redondear un número como 1E999999999 agotaría la memoria.
    private val ESCALAS = -10..40
    private val UNIDADES_MAXIMAS = BigDecimal(100_000_000)

    /** Null si no es un precio que se pueda cobrar. */
    private fun centavos(celda: Celda): Long? {
        val valor = (if (celda.numero) celda.texto.trim() else sinFormato(celda.texto))?.toBigDecimalOrNull() ?: return null
        if (valor.scale() !in ESCALAS || valor > PRECIO_MAXIMO) return null
        return valor.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong().takeIf { it > 0 }
    }

    /** «$2,50» -> «2.50», «1.234,50» -> «1234.50», «1.234» -> «1234», «0.125» -> «0.125». */
    internal fun sinFormato(texto: String): String? {
        val t = texto.uppercase().replace("USD", "").filterNot { it == '$' || it.isWhitespace() }
        if (t.none { it.isDigit() } || t.any { it !in '0'..'9' && it != '.' && it != ',' }) return null
        return when {
            MILES.matches(t) && !t.startsWith("0") -> t.filter { it.isDigit() }
            DECIMAL.matches(t) -> t.replace(',', '.')
            MILES_Y_DECIMAL.matches(t) -> t.lastIndexOfAny(charArrayOf('.', ',')).let { i -> t.take(i).filter { it.isDigit() } + "." + t.drop(i + 1) }
            else -> null
        }
    }

    private val MILES = Regex("""\d{1,3}([.,])\d{3}(\1\d{3})*""")
    private val DECIMAL = Regex("""\d*[.,]?\d*""")
    private val MILES_Y_DECIMAL = Regex("""\d{1,3}([.,])\d{3}(\1\d{3})*(?!\1)[.,]\d+""")

    /** "PIZZA TAMAÑO L" -> "Pizza tamaño L". Los textos que ya mezclan minúsculas no se tocan. */
    internal fun legible(texto: String): String {
        if (texto.isEmpty() || texto.any { it.isLowerCase() }) return texto
        return texto.split(' ').mapIndexed { i, p ->
            when {
                p in siglas || (i > 0 && p in marcas) -> p
                i == 0 -> p.lowercase().replaceFirstChar(Char::uppercase)
                else -> p.lowercase()
            }
        }.joinToString(" ")
    }

    private val siglas = setOf("BBQ")
    private val marcas = setOf("K", "W", "G")

    /** «Número de documento» -> "numerodedocumento": así se reconocen los títulos aunque cambien tildes o espacios. */
    internal fun clave(t: String) = Normalizer.normalize(t, Normalizer.Form.NFD).lowercase().filter { it in 'a'..'z' }

    /** Solo conserva los textos y una hoja: la primera o, si no existe, la que aparezca antes. */
    private fun abrir(entrada: InputStream): Map<String, ByteArray> {
        val partes = mutableMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(entrada).use { zip ->
            val bloque = ByteArray(16 * 1024)
            generateSequence { zip.nextEntry }.forEach { e ->
                val parte = when {
                    e.name == TEXTOS -> TEXTOS
                    e.name == "${HOJA}1.xml" || (e.name.startsWith(HOJA) && HOJA !in partes) -> HOJA
                    else -> null
                }
                val salida = java.io.ByteArrayOutputStream()
                while (true) {
                    val n = zip.read(bloque)
                    if (n < 0) break
                    total += n
                    if (total > MAXIMO_TOTAL) throw PlanillaInvalida("La planilla es demasiado grande.")
                    if (parte == null) continue
                    if (salida.size() + n > MAXIMO_UTIL) throw PlanillaInvalida("La planilla es demasiado grande.")
                    salida.write(bloque, 0, n)
                }
                if (parte != null) partes[parte] = salida.toByteArray()
            }
        }
        return partes
    }

    private fun analizar(xml: ByteArray, manejador: DefaultHandler) {
        val analizador = SAXParserFactory.newInstance().newSAXParser()
        // Excel nunca escribe un DOCTYPE. En un archivo preparado sirve para agotar la memoria.
        analizador.setProperty("http://xml.org/sax/properties/lexical-handler", object : DefaultHandler2() {
            override fun startDTD(nombre: String?, publico: String?, sistema: String?) = throw SAXException("DOCTYPE no permitido")
        })
        analizador.parse(InputSource(ByteArrayInputStream(xml)), manejador)
    }

    private fun leerTextos(xml: ByteArray): List<String> {
        val textos = mutableListOf<String>()
        analizar(xml, object : DefaultHandler() {
            val actual = StringBuilder()
            var enTexto = false
            override fun startElement(u: String?, l: String?, q: String, a: Attributes?) {
                if (q == "si") actual.setLength(0)
                if (q == "t") enTexto = true
            }
            override fun characters(c: CharArray, i: Int, n: Int) { if (enTexto) actual.append(c, i, n) }
            override fun endElement(u: String?, l: String?, q: String) {
                if (q == "t") enTexto = false
                if (q == "si") textos += actual.toString()
            }
        })
        return textos
    }

    private fun leerFilas(xml: ByteArray, textos: List<String>): List<Map<Int, Celda>> {
        val filas = mutableListOf<Map<Int, Celda>>()
        analizar(xml, object : DefaultHandler() {
            var fila = mutableMapOf<Int, Celda>()
            val valor = StringBuilder()
            var columna = -1
            var tipo: String? = null
            var leyendo = false
            override fun startElement(u: String?, l: String?, q: String, a: Attributes) {
                when (q) {
                    "row" -> { fila = mutableMapOf(); columna = -1 }
                    "c" -> {
                        columna = a.getValue("r")?.let(::indiceColumna) ?: (columna + 1)
                        tipo = a.getValue("t")
                        valor.setLength(0)
                    }
                    "v", "t" -> leyendo = true
                }
            }
            override fun characters(c: CharArray, i: Int, n: Int) { if (leyendo) valor.append(c, i, n) }
            override fun endElement(u: String?, l: String?, q: String) {
                when (q) {
                    "v", "t" -> leyendo = false
                    "c" -> {
                        val texto = if (tipo == "s") valor.toString().toIntOrNull()?.let(textos::getOrNull) else valor.toString()
                        if (!texto.isNullOrBlank()) fila[columna] = Celda(texto, numero = tipo == null || tipo == "n")
                    }
                    "row" -> if (fila.isNotEmpty()) {
                        if (filas.size > MAXIMO_FILAS) throw PlanillaInvalida("La planilla tiene demasiadas filas.")
                        filas += fila
                    }
                }
            }
        })
        return filas
    }

    /** "C12" -> 2 */
    private fun indiceColumna(ref: String): Int =
        ref.takeWhile { it.isLetter() }.fold(0) { n, c -> n * 26 + (c.uppercaseChar() - 'A' + 1) } - 1
}
