package com.fastpos.app.factura

/** A nombre de quién sale la factura. La cédula tiene 10 números; el RUC, 13. */
data class Comprador(val identificacion: String = "", val nombre: String = "", val correo: String = "") {
    val correoValido: Boolean get() = correoBienEscrito(correo.trim())
    val completo: Boolean get() = identificacionValida(identificacion) && nombre.isNotBlank() && correoValido
}

private val CORREO = Regex("""[^\s@<>]+@[^\s@<>]+\.[^\s@<>]{2,}""")
fun correoBienEscrito(correo: String): Boolean = CORREO.matches(correo)

const val LARGO_CEDULA = 10
const val LARGO_RUC = 13

fun identificacionValida(numero: String): Boolean = if (numero.length == LARGO_CEDULA) cedulaValida(numero) else rucValido(numero)

/**
 * La misma persona con su otro número: el RUC de una persona natural es su cédula con 001 al final.
 * Null si no tiene pareja, como el RUC de una sociedad.
 */
fun identificacionPareja(numero: String): String? = when {
    numero.length == LARGO_CEDULA -> numero + "001"
    numero.length == LARGO_RUC && numero.endsWith("001") && cedulaValida(numero.take(LARGO_CEDULA)) -> numero.take(LARGO_CEDULA)
    else -> null
}

/**
 * Si se cambió el número, lo que la app llenó sola con el anterior ya no vale: era de otra persona.
 * Lo que el cajero escribió o corrigió a mano se respeta.
 * @param llenadoSolo lo último que la app completó por su cuenta en este cobro.
 */
fun sinDatosAjenos(escrito: Comprador, numeroAnterior: String?, llenadoSolo: Comprador?): Comprador =
    if (llenadoSolo != null && escrito.identificacion != numeroAnterior &&
        escrito.nombre == llenadoSolo.nombre && escrito.correo == llenadoSolo.correo
    ) {
        escrito.copy(nombre = "", correo = "")
    } else {
        escrito
    }

/**
 * Lleva un número escrito a mano o leído de Excel a como lo guarda la app.
 * Excel guarda la cédula como número y le quita el cero de las provincias 01 a 09: se le devuelve.
 */
fun normalizarIdentificacion(texto: String): String {
    val numero = texto.filter { it in '0'..'9' }
    return if (numero.length == LARGO_CEDULA - 1 || numero.length == LARGO_RUC - 1) "0$numero" else numero
}

/**
 * Solo se comprueba el dígito de las personas naturales, porque su RUC es la cédula con 001 al final.
 * Para sociedades el SRI ya emitió números que no cumplen la fórmula.
 */
fun rucValido(ruc: String): Boolean =
    ruc.length == LARGO_RUC && ruc.endsWith("001") && provinciaValida(ruc) && (ruc[2] > '5' || cedulaValida(ruc.take(LARGO_CEDULA)))

private fun cedulaValida(cedula: String): Boolean {
    if (!provinciaValida(cedula) || cedula[2] > '5') return false
    val suma = cedula.take(9).withIndex().sumOf { (i, c) ->
        val n = c.digitToInt() * (if (i % 2 == 0) 2 else 1)
        if (n > 9) n - 9 else n
    }
    return (10 - suma % 10) % 10 == cedula[9].digitToInt()
}

/** Los dos primeros números: una provincia, o 30 para quien se registró en el exterior. */
private fun provinciaValida(numero: String): Boolean =
    numero.all { it in '0'..'9' } && numero.take(2).toInt().let { it in 1..24 || it == 30 }
