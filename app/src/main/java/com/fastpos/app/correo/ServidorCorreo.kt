package com.fastpos.app.correo

import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.UUID
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** El mensaje se muestra tal cual al usuario. */
class CorreoRechazado(mensaje: String) : Exception(mensaje)

class Adjunto(val nombre: String, val tipo: String, val bytes: ByteArray)
class Mensaje(val remitente: String, val para: String, val asunto: String, val texto: String, val adjuntos: List<Adjunto>)

/**
 * Envía correos por SMTP, siempre cifrado desde el primer byte (puerto 465).
 * Lanza [IOException] si no hay internet y [CorreoRechazado] si el servidor dice que no.
 */
class ServidorCorreo(private val cuenta: CuentaCorreo) {

    /** Entra con la cuenta y sale sin enviar nada. */
    fun comprobar() = Sesion().use { it.entrar() }

    fun enviar(mensaje: Mensaje) = Sesion().use { s ->
        s.entrar()
        s.pedir("MAIL FROM:<${cuenta.correo}>", 250)
        s.pedir("RCPT TO:<${mensaje.para}>", 250, 251) { "El servidor no aceptó la dirección ${mensaje.para}." }
        s.pedir("DATA", 354)
        s.pedir(armar(mensaje) + "\r\n.", 250)
    }

    private inner class Sesion : Closeable {
        private val socket = (SSLSocketFactory.getDefault().createSocket() as SSLSocket).apply {
            // Sin esto, Android acepta el certificado válido de cualquier otro servidor.
            sslParameters = sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
            soTimeout = 30_000
        }
        private lateinit var entrada: BufferedReader

        fun entrar() {
            socket.connect(InetSocketAddress(cuenta.servidor, PUERTO), 15_000)
            entrada = socket.inputStream.bufferedReader()
            leer(listOf(220)) { "El servidor de correo no está disponible." }
            pedir("EHLO [127.0.0.1]", 250)
            val credencial = Base64.getEncoder().encodeToString("\u0000${cuenta.correo}\u0000${cuenta.contrasena}".toByteArray())
            pedir("AUTH PLAIN $credencial", 235) { "El correo o la contraseña no son correctos." }
        }

        fun pedir(orden: String, vararg esperados: Int, motivo: (String) -> String = { "El servidor de correo rechazó el envío: $it" }) {
            socket.outputStream.run {
                write((orden + "\r\n").toByteArray())
                flush()
            }
            leer(esperados.asList(), motivo)
        }

        /** Una respuesta puede traer varios renglones: todos menos el último llevan un guion después del código. */
        private fun leer(esperados: List<Int>, motivo: (String) -> String) {
            var renglon: String
            do renglon = entrada.readLine() ?: throw IOException("El servidor cerró la conexión") while (renglon.getOrNull(3) == '-')
            val codigo = renglon.take(3).toIntOrNull() ?: throw IOException("Respuesta desconocida: $renglon")
            if (codigo in esperados) return
            // Los 4xx son problemas pasajeros del servidor: más tarde puede funcionar.
            if (codigo in 400..499) throw IOException(renglon)
            throw CorreoRechazado(motivo(renglon))
        }

        override fun close() = socket.close()
    }

    /** Todo el contenido va en Base64: así ningún renglón es muy largo ni puede confundirse con una orden. */
    private fun armar(m: Mensaje): String {
        val corte = "fastpos-${UUID.randomUUID()}"
        val partes = listOf(parte("text/plain; charset=utf-8", m.texto.toByteArray())) +
            m.adjuntos.map { parte(it.tipo, it.bytes, "Content-Disposition: attachment; filename=\"${it.nombre}\"") }
        return listOf(
            "From: ${m.remitente.comoEncabezado()} <${cuenta.correo}>",
            "To: <${m.para}>",
            "Subject: ${m.asunto.comoEncabezado()}",
            "Date: ${ZonedDateTime.now().format(DateTimeFormatter.RFC_1123_DATE_TIME)}",
            "Message-ID: <${UUID.randomUUID()}@${cuenta.correo.substringAfterLast('@')}>",
            "MIME-Version: 1.0",
            "Content-Type: multipart/mixed; boundary=\"$corte\"",
            "",
        ).joinToString("\r\n") + partes.joinToString("") { "\r\n--$corte\r\n$it" } + "\r\n--$corte--"
    }

    private fun parte(tipo: String, bytes: ByteArray, vararg encabezados: String): String =
        (listOf("Content-Type: $tipo", "Content-Transfer-Encoding: base64") + encabezados + "" + Base64.getMimeEncoder().encodeToString(bytes)).joinToString("\r\n")

    /** Los encabezados solo admiten letras sin tilde: se codifican por trozos, como pide el estándar. */
    private fun String.comoEncabezado(): String =
        chunked(15).joinToString("\r\n ") { "=?UTF-8?B?${Base64.getEncoder().encodeToString(it.toByteArray())}?=" }

    private companion object {
        const val PUERTO = 465
    }
}
