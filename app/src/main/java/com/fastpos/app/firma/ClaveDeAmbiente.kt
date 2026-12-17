package com.fastpos.app.firma

import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** La contraseña que pide la app para cambiar de ambiente. Se guarda solo su huella: no hay forma de leerla después. */
class ClaveDeAmbiente(private val preferencias: SharedPreferences) {
    val existe: Boolean get() = preferencias.contains(LLAVE)

    fun crear(clave: String) {
        val sal = ByteArray(16).also(SecureRandom()::nextBytes)
        val texto = listOf(sal, huella(clave, sal)).joinToString(":") { Base64.getEncoder().encodeToString(it) }
        check(preferencias.edit().putString(LLAVE, texto).commit()) { "No se pudo guardar la contraseña" }
    }

    fun esCorrecta(clave: String): Boolean {
        val (sal, huella) = preferencias.getString(LLAVE, null)?.split(':')?.map { Base64.getDecoder().decode(it) } ?: return false
        return MessageDigest.isEqual(huella, huella(clave, sal))
    }

    /** Lenta a propósito: hace inútil probar contraseñas una tras otra. */
    private fun huella(clave: String, sal: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(clave.toCharArray(), sal, 100_000, 256)).encoded

    companion object {
        const val MINIMO = 6
        private const val LLAVE = "claveAmbiente"
    }
}
