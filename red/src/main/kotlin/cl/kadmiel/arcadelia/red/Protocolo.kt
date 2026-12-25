package cl.kadmiel.arcadelia.red

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.nio.ByteBuffer

/**
 * Cómo hablan la sala (la pantalla) y los controles (los teléfonos).
 *
 * Canal fiable (TCP o WebSocket), una orden por línea:
 *   control → sala   H <código> <ficha> <nombre>   B <botones>   M   P <n>   L <ms>
 *   sala → control   OK <jugador> <clave>   NO <motivo>   R <n>
 *
 * Canal rápido (UDP, solo la app): "AR", tipo, clave, número de serie y botones.
 * Los botones se repiten cada pocos milisegundos, así un paquete perdido no se nota.
 */
object Protocolo {
    const val PUERTO_BUSQUEDA = 47800
    const val PUERTO_SALA = 47801
    const val PREGUNTA = "ARCA?1"
    const val RESPUESTA = "ARCA!1"
    const val JUGADORES = 2
    const val TAM_PAQUETE = 13
    const val TIPO_BOTONES: Byte = 1
    const val TIPO_PING: Byte = 2

    fun paquete(tipo: Byte, clave: Int, serie: Int, botones: Int): ByteArray =
        ByteBuffer.allocate(TAM_PAQUETE).put('A'.code.toByte()).put('R'.code.toByte())
            .put(tipo).putInt(clave).putInt(serie).putShort(botones.toShort()).array()

    class Paquete(val tipo: Byte, val clave: Int, val serie: Int, val botones: Int)

    fun leer(datos: ByteArray, largo: Int): Paquete? {
        if (largo != TAM_PAQUETE || datos[0] != 'A'.code.toByte() || datos[1] != 'R'.code.toByte()) return null
        val b = ByteBuffer.wrap(datos, 2, largo - 2)
        return Paquete(b.get(), b.int, b.int, b.short.toInt() and 0xffff)
    }

    /** Solo se atiende a equipos de la misma red. */
    fun esLocal(d: InetAddress): Boolean {
        if (d.isLoopbackAddress || d.isLinkLocalAddress || d.isSiteLocalAddress) return true
        val b = d.address
        // IPv6 local (fc00::/7) y el rango que usan las redes privadas tipo Tailscale (100.64/10).
        return (b.size == 16 && (b[0].toInt() and 0xfe) == 0xfc) ||
            (b.size == 4 && b[0].toInt() == 100 && (b[1].toInt() and 0xc0) == 64)
    }

    /** Direcciones IPv4 de este equipo, primero la de la red de la casa. */
    fun direcciones(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { i -> i.inetAddresses.asSequence().filterIsInstance<Inet4Address>().map { i.name.lowercase() to it } }
            .filter { (_, d) -> esLocal(d) && !d.isLoopbackAddress && !d.isLinkLocalAddress }
            .sortedBy { (nombre, d) ->
                val virtual = listOf("docker", "veth", "virbr", "vbox", "vmnet", "br-", "tun", "rmnet").any { nombre.startsWith(it) }
                when {
                    virtual -> 3
                    nombre.startsWith("wlan") || nombre.startsWith("wl") || nombre.startsWith("wi") -> 0
                    d.hostAddress.startsWith("192.168.") -> 1
                    else -> 2
                }
            }
            .map { (_, d) -> d.hostAddress }
            .distinct().toList()
    }.getOrDefault(emptyList())
}
