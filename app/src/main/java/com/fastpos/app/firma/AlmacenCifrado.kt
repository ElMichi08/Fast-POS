package com.fastpos.app.firma

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Un archivo secreto de la app. La clave del cifrado la guarda Android y no se puede sacar del equipo,
 * así que copiar el archivo no sirve de nada.
 */
class AlmacenCifrado(contexto: Context, private val nombre: String) {
    /** Fuera de las copias de seguridad de Android. */
    private val archivo = AtomicFile(File(contexto.noBackupFilesDir, "$nombre.bin"))

    /** Borra [claro] de la memoria al terminar. */
    fun guardar(claro: ByteArray) {
        val cifrador = Cipher.getInstance(CIFRADO).apply { init(Cipher.ENCRYPT_MODE, llave() ?: crearLlave()) }
        val cifrado = cifrador.doFinal(claro)
        claro.fill(0)
        val salida = archivo.startWrite()
        try {
            salida.write(cifrador.iv.size)
            salida.write(cifrador.iv)
            salida.write(cifrado)
            archivo.finishWrite(salida)
        } catch (e: Exception) {
            archivo.failWrite(salida)
            throw e
        }
    }

    /** Null si todavía no se guarda nada. Falla si este equipo ya no tiene la clave. */
    fun leer(): ByteArray? {
        if (!archivo.baseFile.exists()) return null
        val bytes = archivo.readFully()
        val datos = 1 + bytes[0]
        val cifrador = Cipher.getInstance(CIFRADO).apply {
            init(Cipher.DECRYPT_MODE, checkNotNull(llave()) { "Este equipo ya no tiene la clave de $nombre" }, GCMParameterSpec(128, bytes, 1, bytes[0].toInt()))
        }
        return cifrador.doFinal(bytes, datos, bytes.size - datos)
    }

    fun borrar() {
        archivo.delete()
        llaves().deleteEntry(nombre)
    }

    private fun llaves() = KeyStore.getInstance(PROVEEDOR).apply { load(null) }
    private fun llave() = llaves().getKey(nombre, null) as? SecretKey

    private fun crearLlave(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVEEDOR).run {
        init(
            KeyGenParameterSpec.Builder(nombre, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        generateKey()
    }

    private companion object {
        const val PROVEEDOR = "AndroidKeyStore"
        const val CIFRADO = "AES/GCM/NoPadding"
    }
}
