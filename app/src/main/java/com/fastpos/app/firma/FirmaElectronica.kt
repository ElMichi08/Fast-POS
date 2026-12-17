package com.fastpos.app.firma

import java.io.ByteArrayInputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import javax.security.auth.x500.X500Principal

/** Lo que se puede mostrar de una firma. No incluye la clave privada ni la contraseña. */
data class DatosFirma(val titular: String, val identificacion: String?, val entidad: String, val venceEn: Long)

/** La clave con la que se firman las facturas. Solo vive en memoria mientras se usa. */
class FirmaElectronica(val clave: PrivateKey, val certificado: X509Certificate) {
    val datos: DatosFirma by lazy {
        val titular = certificado.subjectX500Principal.campos()
        val entidad = certificado.issuerX500Principal.campos()
        DatosFirma(
            titular = titular["CN"] ?: "Sin nombre",
            identificacion = titular[SERIE]?.let { CEDULA_O_RUC.find(it)?.value },
            entidad = entidad["O"] ?: entidad["CN"] ?: "Sin nombre",
            venceEn = certificado.notAfter.time,
        )
    }

    companion object {
        private const val SERIE = "SERIALNUMBER"
        private val CEDULA_O_RUC = Regex("""(?<!\d)\d{10}(\d{3})?(?!\d)""")

        /** Ningún .p12 se acerca a este tamaño: evita cargar en memoria un archivo elegido por error. */
        const val TAMANO_MAXIMO = 1024 * 1024

        /** @throws FirmaInvalida con un motivo que el usuario puede corregir. */
        fun leer(archivo: ByteArray, contrasena: String): FirmaElectronica {
            // Todo .p12 es una secuencia ASN.1, que empieza con este byte.
            if (archivo.firstOrNull() != 0x30.toByte()) throw FirmaInvalida("Ese archivo no es una firma electrónica (.p12).")
            val letras = contrasena.toCharArray()
            try {
                val almacen = KeyStore.getInstance("PKCS12")
                almacen.load(ByteArrayInputStream(archivo), letras)
                val firmas = almacen.aliases().toList().filter(almacen::isKeyEntry).mapNotNull { alias ->
                    val clave = almacen.getKey(alias, letras) as? PrivateKey
                    val certificado = almacen.getCertificate(alias) as? X509Certificate
                    if (clave == null || certificado == null) null else FirmaElectronica(clave, certificado)
                }
                // Algunas entidades incluyen otra clave que solo sirve para cifrar.
                return firmas.firstOrNull { it.certificado.sirveParaFirmar() }
                    ?: throw FirmaInvalida("El archivo no contiene una clave para firmar.")
            } catch (e: FirmaInvalida) {
                throw e
            } catch (_: Exception) {
                // Android no distingue entre una contraseña equivocada y un archivo incompleto.
                throw FirmaInvalida("La contraseña no es correcta o el archivo está dañado.")
            } finally {
                letras.fill('\u0000')
            }
        }

        private fun X509Certificate.sirveParaFirmar() = keyUsage?.let { it[0] || it[1] } ?: true

        /** «CN=ANA PÉREZ, O=Empresa\, S.A.» -> {CN: ANA PÉREZ, O: Empresa, S.A.} */
        private fun X500Principal.campos(): Map<String, String> =
            getName(X500Principal.RFC2253, mapOf("2.5.4.5" to SERIE))
                .split(Regex("""(?<!\\)[,+]"""))
                .mapNotNull { parte ->
                    val i = parte.indexOf('=')
                    if (i < 0) null else parte.take(i).trim().uppercase() to parte.drop(i + 1).replace(Regex("""\\(.)"""), "$1").trim()
                }
                .filter { (_, valor) -> valor.isNotEmpty() && !valor.startsWith("#") }
                .toMap()
    }
}

class FirmaInvalida(mensaje: String) : Exception(mensaje)
