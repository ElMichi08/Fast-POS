package com.fastpos.app.correo

import android.content.Context
import com.fastpos.app.firma.AlmacenCifrado
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/** Desde dónde salen las facturas. */
class CuentaCorreo(val correo: String, val contrasena: String, val servidor: String)

/** Los servidores de los correos más usados. Null si hay que preguntarlo. */
fun servidorDe(correo: String): String? = when (correo.substringAfterLast('@', "").trim().lowercase()) {
    "gmail.com", "googlemail.com" -> "smtp.gmail.com"
    "yahoo.com", "yahoo.es" -> "smtp.mail.yahoo.com"
    else -> null
}

/** La cuenta y su contraseña, cifradas en este equipo. */
class AlmacenCorreo(contexto: Context) {
    private val almacen = AlmacenCifrado(contexto, "correo")

    fun guardar(cuenta: CuentaCorreo) {
        val claro = ByteArrayOutputStream()
        DataOutputStream(claro).use { it.writeUTF(cuenta.correo); it.writeUTF(cuenta.contrasena); it.writeUTF(cuenta.servidor) }
        almacen.guardar(claro.toByteArray())
    }

    fun leer(): CuentaCorreo? = almacen.leer()?.let { claro ->
        DataInputStream(ByteArrayInputStream(claro)).use { CuentaCorreo(it.readUTF(), it.readUTF(), it.readUTF()) }
    }

    fun borrar() = almacen.borrar()
}
