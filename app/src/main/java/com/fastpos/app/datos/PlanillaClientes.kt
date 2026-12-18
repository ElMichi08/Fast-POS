package com.fastpos.app.datos

import com.fastpos.app.factura.Comprador
import com.fastpos.app.factura.correoBienEscrito
import com.fastpos.app.factura.identificacionValida
import com.fastpos.app.factura.normalizarIdentificacion
import java.io.InputStream
import java.math.BigDecimal
import java.util.Locale

/**
 * @param clientes listos para guardar, sin números repetidos.
 * @param invalidas sin nombre o con una cédula o RUC que no es válido. Incluye consumidor final y pasaportes.
 * @param correosQuitados el cliente entra, pero sin su correo, porque no se entiende.
 */
data class PlanillaDeClientes(val clientes: List<Comprador>, val invalidas: Int, val correosQuitados: Int)

/**
 * Lee los clientes del sistema anterior: el archivo normalizado o el reporte tal como sale de ese sistema.
 * Solo toma lo que la factura usa: cédula o RUC, nombre y correo.
 */
object PlanillaClientes {
    private val ESPACIOS = Regex("\\s+")
    private val NUMERO = setOf("identificacion", "numerodedocumento", "numerodocumento", "cedulaoruc", "cedularuc", "cedula", "ruc", "documento")
    private val NOMBRE = setOf("nombre", "nombrerazonsocial", "razonsocial", "nombres", "cliente", "nombreyapellido")
    private val CORREO = setOf("correo", "correoelectronico", "email", "mail")

    fun leer(entrada: InputStream): PlanillaDeClientes {
        val filas = PlanillaProductos.leerTabla(entrada)
        val titulos = filas.firstOrNull()?.mapValues { PlanillaProductos.clave(it.value.texto) }
            ?: throw PlanillaInvalida("La planilla está vacía.")
        fun columna(nombres: Set<String>) = titulos.entries.firstOrNull { it.value in nombres }?.key
        val cNumero = columna(NUMERO)
        val cNombre = columna(NOMBRE)
        if (cNumero == null || cNombre == null) throw PlanillaInvalida("Faltan las columnas «Identificación» y «Nombre».")
        val cCorreo = columna(CORREO)

        val clientes = LinkedHashMap<String, Comprador>()
        var invalidas = 0
        var correosQuitados = 0
        filas.drop(1).forEach { fila ->
            val numero = fila[cNumero]?.let(::numero).orEmpty()
            val nombre = fila[cNombre]?.texto.orEmpty().replace(ESPACIOS, " ").trim().uppercase(Locale.ROOT).take(300)
            if (numero.isEmpty() && nombre.isEmpty()) return@forEach
            if (!identificacionValida(numero) || nombre.isEmpty()) { invalidas++; return@forEach }
            val escrito = cCorreo?.let { fila[it]?.texto }.orEmpty().filterNot(Char::isWhitespace).lowercase(Locale.ROOT).take(100)
            val correo = escrito.takeIf(::correoBienEscrito).orEmpty()
            if (escrito.isNotEmpty() && correo.isEmpty()) correosQuitados++
            // Si se repite, vale la primera vez que aparece.
            clientes.putIfAbsent(numero, Comprador(numero, nombre, correo))
        }
        return PlanillaDeClientes(clientes.values.toList(), invalidas, correosQuitados)
    }

    /** Excel puede guardarla como número, incluso como 1.712345678E9: se lee sin decimales y con su cero inicial. */
    private fun numero(celda: PlanillaProductos.Celda): String {
        val texto = if (celda.numero) {
            celda.texto.trim().toBigDecimalOrNull()?.takeIf { it.signum() >= 0 && it.stripTrailingZeros().scale() <= 0 }
                ?.setScale(0)?.let(BigDecimal::toPlainString) ?: celda.texto
        } else {
            celda.texto
        }
        return normalizarIdentificacion(texto)
    }
}
