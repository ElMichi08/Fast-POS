package com.fastpos.app.firma

import android.content.Context
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/** La copia de la firma que usa la app: el .p12 y su contraseña, cifrados juntos. */
class AlmacenFirma(contexto: Context) {
    private val almacen = AlmacenCifrado(contexto, "firma")

    /** Comprueba la firma y, solo si sirve, reemplaza la anterior. */
    fun guardar(p12: ByteArray, contrasena: String): FirmaElectronica {
        val firma = FirmaElectronica.leer(p12, contrasena)
        if (firma.datos.venceEn < System.currentTimeMillis()) throw FirmaInvalida("Esa firma ya venció. Pide una nueva a la entidad que la emitió.")
        val claro = ByteArrayOutputStream()
        DataOutputStream(claro).use { it.writeUTF(contrasena); it.writeInt(p12.size); it.write(p12) }
        almacen.guardar(claro.toByteArray())
        return firma
    }

    /** Null si todavía no se carga ninguna. */
    fun leer(): FirmaElectronica? {
        val claro = almacen.leer() ?: return null
        return DataInputStream(ByteArrayInputStream(claro)).use { entrada ->
            val contrasena = entrada.readUTF()
            val p12 = ByteArray(entrada.readInt()).also(entrada::readFully)
            FirmaElectronica.leer(p12, contrasena)
        }
    }

    fun borrar() = almacen.borrar()
}
