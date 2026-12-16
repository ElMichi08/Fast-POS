package com.fastpos.app.dominio

import java.math.BigDecimal
import java.math.RoundingMode

/** El dinero se maneja siempre en centavos enteros para no perder precisión. */
fun Long.comoDinero(): String {
    val signo = if (this < 0) "-" else ""
    val abs = kotlin.math.abs(this)
    val enteros = (abs / 100).toString().reversed().chunked(3).joinToString(".").reversed()
    return "$signo$$enteros,${(abs % 100).toString().padStart(2, '0')}"
}

/** Texto para un campo editable: 350 -> "3,50". */
fun Long.comoTextoEditable(): String = "${this / 100},${(this % 100).toString().padStart(2, '0')}"

/** Acepta coma o punto decimal. Devuelve null si el texto no es un importe válido. */
fun String.aCentavos(): Long? {
    val limpio = trim().replace(',', '.')
    if (!limpio.matches(Regex("""\d{1,7}(\.\d{0,2})?|\.\d{1,2}"""))) return null
    return BigDecimal(if (limpio.endsWith('.')) limpio.dropLast(1) else limpio)
        .movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).toLong()
}

/** 1500 puntos base -> "15 %". */
fun Int.comoPorcentaje(): String =
    if (this % 100 == 0) "${this / 100} %"
    else "${BigDecimal(this).movePointLeft(2).stripTrailingZeros().toPlainString().replace('.', ',')} %"
