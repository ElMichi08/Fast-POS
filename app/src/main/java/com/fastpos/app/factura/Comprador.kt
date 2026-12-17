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
