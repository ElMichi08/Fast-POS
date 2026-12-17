package com.fastpos.app.factura

/** Cómo recibe el cliente su factura. El SRI obliga a enviarla por correo (ficha técnica, numeral 4.7); el papel es un extra. */
enum class Entrega(val texto: String, val enPapel: Boolean, val porCorreo: Boolean) {
    /** Solo en facturas antiguas, de cuando el correo era opcional. */
    IMPRESA("Solo papel", true, false),
    CORREO("Solo correo", false, true),
    AMBAS("Correo y papel", true, true),
    ;

    companion object {
        val OPCIONES = listOf(AMBAS, CORREO)
    }
}
