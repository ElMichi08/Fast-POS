package com.fastpos.app.factura

import com.fastpos.app.firma.FirmaElectronica
import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Base64
import javax.security.auth.x500.X500Principal

private const val DS = "http://www.w3.org/2000/09/xmldsig#"
private const val ETSI = "http://uri.etsi.org/01903/v1.3.2#"
private const val SHA256 = "http://www.w3.org/2001/04/xmlenc#sha256"
private const val RSA_SHA256 = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"
private const val C14N = "http://www.w3.org/TR/2001/REC-xml-c14n-20010315"

/** Cada parte firmada hereda estas declaraciones de ds:Signature, y su resumen debe incluirlas. */
private const val HEREDADO = " xmlns:ds=\"$DS\" xmlns:etsi=\"$ETSI\""

/**
 * Firma XAdES-BES dentro del comprobante, como pide el anexo 14 de la ficha técnica del SRI.
 * Las librerías de Java para esto no funcionan en Android. Aquí todo se escribe directamente en forma canónica:
 * cada resumen se calcula sobre el mismo texto que queda en el documento.
 *
 * @param comprobante en forma canónica y con id="comprobante" en la raíz.
 */
fun FirmaElectronica.firmar(comprobante: String, momento: OffsetDateTime): String {
    val publica = certificado.publicKey as RSAPublicKey
    val n = SecureRandom().run { List(8) { 100_000 + nextInt(900_000) } }
    val firma = "Signature${n[0]}"
    val propiedades = "$firma-SignedProperties${n[1]}"
    val llave = "Certificate${n[2]}"
    val referencia = "Reference-ID-${n[3]}"
    val der = certificado.encoded

    fun llaveXml(espacios: String) =
        """<ds:KeyInfo$espacios Id="$llave"><ds:X509Data><ds:X509Certificate>${der.base64()}</ds:X509Certificate></ds:X509Data>""" +
            "<ds:KeyValue><ds:RSAKeyValue><ds:Modulus>${publica.modulus.sinSigno().base64()}</ds:Modulus>" +
            "<ds:Exponent>${publica.publicExponent.sinSigno().base64()}</ds:Exponent></ds:RSAKeyValue></ds:KeyValue></ds:KeyInfo>"

    // Aquí los atributos poco comunes quedan como número y valor, que es lo que el SRI compara.
    val entidad = certificado.issuerX500Principal.getName(X500Principal.RFC2253).escaparXml()
    val hora = momento.truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    fun propiedadesXml(espacios: String) =
        """<etsi:SignedProperties$espacios Id="$propiedades"><etsi:SignedSignatureProperties><etsi:SigningTime>$hora</etsi:SigningTime>""" +
            "<etsi:SigningCertificate><etsi:Cert><etsi:CertDigest>${resumen(der)}</etsi:CertDigest><etsi:IssuerSerial>" +
            "<ds:X509IssuerName>$entidad</ds:X509IssuerName><ds:X509SerialNumber>${certificado.serialNumber}</ds:X509SerialNumber>" +
            "</etsi:IssuerSerial></etsi:Cert></etsi:SigningCertificate></etsi:SignedSignatureProperties><etsi:SignedDataObjectProperties>" +
            """<etsi:DataObjectFormat ObjectReference="#$referencia"><etsi:Description>contenido comprobante</etsi:Description>""" +
            "<etsi:MimeType>text/xml</etsi:MimeType></etsi:DataObjectFormat></etsi:SignedDataObjectProperties></etsi:SignedProperties>"

    fun firmadoXml(espacios: String) =
        """<ds:SignedInfo$espacios Id="Signature-SignedInfo${n[4]}"><ds:CanonicalizationMethod Algorithm="$C14N"></ds:CanonicalizationMethod>""" +
            """<ds:SignatureMethod Algorithm="$RSA_SHA256"></ds:SignatureMethod>""" +
            """<ds:Reference Id="SignedPropertiesID${n[5]}" Type="http://uri.etsi.org/01903#SignedProperties" URI="#$propiedades">""" +
            "${resumen(propiedadesXml(HEREDADO).toByteArray())}</ds:Reference>" +
            """<ds:Reference URI="#$llave">${resumen(llaveXml(HEREDADO).toByteArray())}</ds:Reference>""" +
            """<ds:Reference Id="$referencia" URI="#comprobante"><ds:Transforms>""" +
            """<ds:Transform Algorithm="${DS}enveloped-signature"></ds:Transform></ds:Transforms>""" +
            "${resumen(comprobante.toByteArray())}</ds:Reference></ds:SignedInfo>"

    val valor = Signature.getInstance("SHA256withRSA").run {
        initSign(clave)
        update(firmadoXml(HEREDADO).toByteArray())
        sign()
    }
    val cierre = comprobante.lastIndexOf("</")
    return """<?xml version="1.0" encoding="UTF-8"?>""" + "\n" + comprobante.take(cierre) +
        """<ds:Signature$HEREDADO Id="$firma">""" + firmadoXml("") +
        """<ds:SignatureValue Id="SignatureValue${n[6]}">${valor.base64()}</ds:SignatureValue>""" + llaveXml("") +
        """<ds:Object Id="$firma-Object${n[7]}"><etsi:QualifyingProperties Target="#$firma">""" + propiedadesXml("") +
        "</etsi:QualifyingProperties></ds:Object></ds:Signature>" + comprobante.drop(cierre)
}

private fun resumen(bytes: ByteArray): String =
    """<ds:DigestMethod Algorithm="$SHA256"></ds:DigestMethod><ds:DigestValue>""" +
        MessageDigest.getInstance("SHA-256").digest(bytes).base64() + "</ds:DigestValue>"

private fun ByteArray.base64(): String = Base64.getEncoder().encodeToString(this)

private fun BigInteger.sinSigno(): ByteArray =
    toByteArray().let { if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
