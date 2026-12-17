package com.fastpos.app.impresion

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.hardware.usb.UsbManager
import android.os.Build
import android.util.Log
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** El mensaje se muestra tal cual al usuario. */
class ImpresoraNoDisponible(mensaje: String) : Exception(mensaje)

/**
 * La impresora integrada de los equipos iMin. El fabricante la presenta como un Bluetooth ya
 * vinculado, así que recibe ESC/POS sin usar su librería.
 */
class Impresora(private val contexto: Context) {

    /** @return false si la impresora no informó su estado: no se sabe si tenía papel. */
    suspend fun imprimir(ticket: ByteArray): Boolean = withContext(Dispatchers.IO) {
        val socket = abrir()
        // Conectar y escribir no se pueden cancelar: cerrar la conexión es lo único que los suelta.
        val limite = launch {
            delay(TIEMPO_MAXIMO)
            socket.close()
        }
        try {
            socket.connect()
            val tapa = consultar(socket, ESTADO_TAPA)
            val papel = consultar(socket, ESTADO_PAPEL)
            Log.i("FastPos", "Estado de la impresora: tapa=$tapa papel=$papel")
            if (tapa != null && tapa and TAPA_ABIERTA != 0) throw ImpresoraNoDisponible("La tapa de la impresora está abierta.")
            if (papel != null && papel and SIN_PAPEL != 0) throw ImpresoraNoDisponible("La impresora no tiene papel.")
            socket.outputStream.write(ticket)
            socket.outputStream.flush()
            // Si se cierra enseguida, se pierde lo que aún no llegó a la impresora.
            delay(ESPERA_AL_CERRAR)
            papel != null
        } catch (e: IOException) {
            Log.e("FastPos", "Falló la impresión", e)
            throw ImpresoraNoDisponible("La impresora no responde. Revisa el papel y la tapa, e intenta otra vez.")
        } finally {
            limite.cancel()
            socket.close()
        }
    }

    // En Android 12 o superior falta pedir permiso al usuario; el equipo objetivo usa Android 11.
    @SuppressLint("MissingPermission")
    private fun abrir(): BluetoothSocket = try {
        val bluetooth = contexto.getSystemService(BluetoothManager::class.java)?.adapter
            ?: throw ImpresoraNoDisponible("Este equipo no tiene una impresora integrada.")
        if (!bluetooth.isEnabled) throw ImpresoraNoDisponible("Activa el Bluetooth: la impresora lo usa.")
        val equipo: BluetoothDevice = bluetooth.bondedDevices.firstOrNull { d -> NOMBRES.any { d.name.orEmpty().startsWith(it) } }
            ?: throw ImpresoraNoDisponible("Este equipo no tiene una impresora integrada.")
        if (estaDesconectada()) {
            throw ImpresoraNoDisponible("El equipo no detecta su impresora. Apaga la depuración por USB y reinícialo.")
        }
        equipo.createInsecureRfcommSocketToServiceRecord(PUERTO_SERIE)
    } catch (_: SecurityException) {
        throw ImpresoraNoDisponible("Falta el permiso de Bluetooth para imprimir.")
    }

    /**
     * En el Falcon 1 la impresora va por un USB interno. Si ese USB se apaga, el Bluetooth del
     * fabricante igual acepta el ticket y lo reintenta sin fin: hay que revisarlo antes.
     */
    private fun estaDesconectada(): Boolean {
        if (Build.MODEL != FALCON_1) return false
        val conectados = contexto.getSystemService(UsbManager::class.java)?.deviceList?.values.orEmpty()
        return conectados.none { it.vendorId == USB_FABRICANTE && it.productId == USB_PRODUCTO }
    }

    /** Null si no responde o si lo recibido no es un estado válido. */
    private suspend fun consultar(socket: BluetoothSocket, cual: Int): Int? {
        val entrada = socket.inputStream
        while (entrada.available() > 0) entrada.read()
        socket.outputStream.write(byteArrayOf(0x10, 0x04, cual.toByte()))
        socket.outputStream.flush()
        repeat(INTENTOS) {
            delay(ENTRE_INTENTOS)
            if (entrada.available() > 0) {
                val respuesta = entrada.read()
                Log.i("FastPos", "La impresora respondió $respuesta a la consulta $cual")
                // ESC/POS fija estos bits en toda respuesta de estado.
                return respuesta.takeIf { it and 0x93 == 0x12 }
            }
        }
        return null
    }

    private companion object {
        val NOMBRES = listOf("InnerPrinter", "BluetoothPrinter")
        val PUERTO_SERIE: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val FALCON_1 = "I22T01"
        const val USB_FABRICANTE = 0x0519
        const val USB_PRODUCTO = 0x2013
        const val TIEMPO_MAXIMO = 15_000L
        const val ESPERA_AL_CERRAR = 1_000L
        const val INTENTOS = 10
        const val ENTRE_INTENTOS = 50L
        const val ESTADO_TAPA = 2
        const val ESTADO_PAPEL = 4
        const val TAPA_ABIERTA = 0x04
        const val SIN_PAPEL = 0x60
    }
}
