package com.fastpos.app.factura

import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class Ambiente(val texto: String, val codigo: String, val servidor: String) {
    /** Sin validez tributaria. */
    PRUEBAS("Pruebas", "1", "https://celcer.sri.gob.ec/comprobantes-electronicos-ws/"),
    PRODUCCION("Producción", "2", "https://cel.sri.gob.ec/comprobantes-electronicos-ws/"),
}

/** Los 49 dígitos que identifican una factura ante el SRI. También son su número de autorización. */
fun claveAcceso(
    fecha: LocalDate, ruc: String, ambiente: Ambiente, establecimiento: String, puntoEmision: String, secuencial: String, codigoNumerico: String,
): String {
    val base = fecha.format(FECHA) + TIPO_FACTURA + ruc + ambiente.codigo + establecimiento + puntoEmision + secuencial + codigoNumerico + EMISION_NORMAL
    require(base.length == 48 && base.all { it in '0'..'9' }) { "Datos incompletos para la clave de acceso" }
    return base + digitoVerificador(base)
}

/** Módulo 11: de derecha a izquierda, por 2, 3, 4, 5, 6, 7 y otra vez desde 2. */
private fun digitoVerificador(base: String): Int {
    val suma = base.reversed().withIndex().sumOf { (i, c) -> c.digitToInt() * (2 + i % 6) }
    return when (val digito = 11 - suma % 11) {
        11 -> 0
        10 -> 1
        else -> digito
    }
}

private val FECHA = DateTimeFormatter.ofPattern("ddMMyyyy")
internal const val TIPO_FACTURA = "01"
internal const val EMISION_NORMAL = "1"
