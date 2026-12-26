package cl.kadmiel.arcadelia.red

import java.io.DataInputStream
import java.io.OutputStream
import java.security.MessageDigest
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Lo justo de WebSocket (RFC 6455) para mensajes de texto cortos. */
internal object WebSocket {
    @OptIn(ExperimentalEncodingApi::class)  // la de Java no existe antes de Android 8
    fun aceptar(clave: String): String = Base64.encode(
        MessageDigest.getInstance("SHA-1").digest((clave + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()),
    )

    /** El siguiente mensaje de texto, o null si hay que cerrar. */
    fun leer(entrada: DataInputStream, salida: OutputStream): String? {
        while (true) {
            val a = entrada.read()
            if (a < 0) return null
            val b = entrada.readUnsignedByte()
            var largo = b and 0x7f
            if (largo == 126) largo = entrada.readUnsignedShort()
            // El navegador siempre enmascara y aquí los mensajes son diminutos y enteros.
            if (b and 0x80 == 0 || a and 0x80 == 0 || largo > 512) return null
            val mascara = ByteArray(4).also(entrada::readFully)
            val datos = ByteArray(largo).also(entrada::readFully)
            for (i in datos.indices) datos[i] = (datos[i].toInt() xor mascara[i % 4].toInt()).toByte()
            when (a and 0x0f) {
                1 -> return String(datos, Charsets.UTF_8)
                8 -> return null
                9 -> escribir(salida, datos, 10)
            }
        }
    }

    fun escribir(salida: OutputStream, datos: ByteArray, tipo: Int = 1) {
        require(datos.size < 126)
        synchronized(salida) {
            salida.write(byteArrayOf((0x80 or tipo).toByte(), datos.size.toByte()) + datos)
            salida.flush()
        }
    }
}
