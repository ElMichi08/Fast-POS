package com.fastpos.app.dominio

private const val MAXIMO = 9_999_999L // $99.999,99

/**
 * Monto escrito como en una caja registradora: las cifras entran por los centavos (2, 0, 00 = $20,00).
 * @param sugerido el monto lo puso el sistema, así que la primera cifra lo reemplaza.
 */
data class MontoTecleado(val centavos: Long, val sugerido: Boolean = true) {
    /** [cifras] es "0".."9" o "00". Una cifra que pasa del máximo se ignora. */
    fun digitar(cifras: String): MontoTecleado {
        val nuevo = ((if (sugerido) "" else centavos.toString()) + cifras).toLong()
        return if (nuevo > MAXIMO) this else MontoTecleado(nuevo, sugerido = false)
    }

    fun borrar() = MontoTecleado(if (sugerido) 0 else centavos / 10, sugerido = false)
}

/** Billetes redondos que cubren el total: lo que el cliente suele entregar. */
fun sugerirBilletes(total: Long): List<Long> =
    listOf(100L, 500L, 1000L, 2000L, 5000L).map { (total + it - 1) / it * it }.filter { it > total }.distinct().sorted().take(3)
