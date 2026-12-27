package cl.kadmiel.arcadelia.red

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

data class SalaEncontrada(val nombre: String, val direccion: String, val puerto: Int)

/** Busca salas abiertas en la red. Bloquea durante `ms`: llamar fuera del hilo principal. */
fun buscarSalas(ms: Int = 1200, puerto: Int = Protocolo.PUERTO_BUSQUEDA): List<SalaEncontrada> = runCatching {
    DatagramSocket().use { s ->
        s.broadcast = true
        val pregunta = Protocolo.PREGUNTA.toByteArray()
        val destinos = mutableSetOf<InetAddress>(InetAddress.getByName("255.255.255.255"))
        NetworkInterface.getNetworkInterfaces().asSequence().filter { it.isUp && !it.isLoopback }
            .forEach { i -> i.interfaceAddresses.mapNotNullTo(destinos) { it.broadcast } }
        destinos.forEach { d -> runCatching { s.send(DatagramPacket(pregunta, pregunta.size, d, puerto)) } }
        val salas = LinkedHashMap<String, SalaEncontrada>()
        val fin = System.currentTimeMillis() + ms
        val datos = ByteArray(128)
        while (true) {
            val queda = (fin - System.currentTimeMillis()).toInt()
            if (queda <= 0) break
            s.soTimeout = queda
            val d = DatagramPacket(datos, datos.size)
            if (runCatching { s.receive(d) }.isFailure) break
            val p = String(datos, 0, d.length).split('\t')
            val puertoSala = p.getOrNull(2)?.toIntOrNull() ?: continue
            if (p[0] != Protocolo.RESPUESTA) continue
            val direccion = d.address.hostAddress ?: continue
            salas["$direccion:$puertoSala"] = SalaEncontrada(p[1], direccion, puertoSala)
        }
        salas.values.toList()
    }
}.getOrDefault(emptyList())

/**
 * El teléfono usado como control. `botones` y `menu` se pueden llamar desde el hilo
 * principal: todo lo que toca la red va en hilos propios.
 */
class Control(
    private val direccion: String,
    private val puerto: Int,
    private val codigo: String,
    private val ficha: String,
    private val nombre: String,
    private val alCambiar: (Estado) -> Unit,
) {
    sealed class Estado {
        object Conectando : Estado()
        /** `extras`: los botones que además tiene la consola en juego. */
        data class Dentro(val jugador: Int, val latencia: Int?, val extras: Int = 0) : Estado()
        data class Fuera(val motivo: String) : Estado()
    }

    private sealed class Aviso {
        class Botones(val mascara: Int) : Aviso()
        object Menu : Aviso()
        object Fin : Aviso()
    }

    private val cola = LinkedBlockingQueue<Aviso>()
    @Volatile private var activo = true
    @Volatile private var porUdp = false
    @Volatile private var ecoEn = 0L
    @Volatile private var latencia: Int? = null
    @Volatile private var extras = 0
    @Volatile private var socket: Socket? = null

    init { thread(isDaemon = true, name = "control") { correr() } }

    fun botones(mascara: Int) { cola.offer(Aviso.Botones(mascara)) }
    fun menu() { cola.offer(Aviso.Menu) }

    fun cerrar() {
        activo = false
        cola.offer(Aviso.Fin)
        thread { runCatching { socket?.close() } }
    }

    private fun correr() {
        alCambiar(Estado.Conectando)
        var motivo = "No se pudo conectar. Revisa que ambos equipos estén en la misma red."
        var udp: DatagramSocket? = null
        var emisor: Thread? = null
        try {
            val s = Socket()
            socket = s
            s.connect(InetSocketAddress(direccion, puerto), 4000)
            s.tcpNoDelay = true
            s.soTimeout = 6000
            val entrada = s.getInputStream().bufferedReader()
            val salida = s.getOutputStream()
            fun enviar(t: String) = synchronized(salida) { salida.write("$t\n".toByteArray()); salida.flush() }
            enviar("H $codigo $ficha ${nombre.replace('\n', ' ')}")
            val r = entrada.readLine()?.split(' ') ?: return
            if (r[0] != "OK") {
                motivo = when (r.getOrNull(1)) {
                    "codigo" -> "El código no coincide con el de la pantalla."
                    "llena" -> "La sala ya tiene dos jugadores."
                    "espera" -> "Demasiados intentos. Espera un minuto."
                    else -> motivo
                }
                return
            }
            motivo = "Se cortó la conexión con la sala."
            val jugador = r[1].toInt()
            val clave = r[2].toInt()
            val rapido = DatagramSocket().apply { connect(InetSocketAddress(direccion, puerto)) }
            udp = rapido
            alCambiar(Estado.Dentro(jugador, null))
            val reloj = { (System.nanoTime() / 1_000_000).toInt() }

            // Respuestas del canal rápido: confirman que sirve y miden la demora.
            thread(isDaemon = true, name = "control-eco") {
                val datos = ByteArray(64)
                while (activo && !rapido.isClosed) {
                    val d = DatagramPacket(datos, datos.size)
                    if (runCatching { rapido.receive(d) }.isFailure) {
                        if (rapido.isClosed) break else { Thread.sleep(200); continue }
                    }
                    val p = Protocolo.leer(datos, d.length) ?: continue
                    if (p.tipo != Protocolo.TIPO_PING || p.clave != clave) continue
                    porUdp = true
                    ecoEn = reloj().toLong()
                    latencia = (reloj() - p.serie).coerceIn(0, 9999)
                    alCambiar(Estado.Dentro(jugador, latencia, extras))
                    runCatching { enviar("L $latencia") }
                }
            }

            emisor = thread(isDaemon = true, name = "control-envio") {
                var mascara = 0
                var serie = 0
                var ping = 0L
                try {
                    while (activo) {
                        val a = cola.poll(15, TimeUnit.MILLISECONDS)
                        if (a is Aviso.Fin) break
                        if (a is Aviso.Menu) enviar("M")
                        var cambio = false
                        if (a is Aviso.Botones && a.mascara != mascara) { mascara = a.mascara; cambio = true }
                        val ahora = System.nanoTime() / 1_000_000
                        // Sin respuesta en tres segundos, el canal rápido se da por perdido.
                        if (porUdp && reloj() - ecoEn > 3000) porUdp = false
                        if (porUdp) {
                            val d = Protocolo.paquete(Protocolo.TIPO_BOTONES, clave, ++serie, mascara)
                            runCatching { rapido.send(DatagramPacket(d, d.size)) }
                        }
                        // Si la red no deja pasar UDP, todo va por el canal fiable.
                        if (!porUdp && (cambio || mascara != 0)) enviar("B $mascara")
                        if (ahora - ping >= 1000) {
                            ping = ahora
                            val d = Protocolo.paquete(Protocolo.TIPO_PING, clave, reloj(), 0)
                            runCatching { rapido.send(DatagramPacket(d, d.size)) }
                            enviar("P ${reloj()}")
                        }
                    }
                } catch (e: Exception) {
                    runCatching { s.close() }
                }
            }

            while (activo) {
                val l = entrada.readLine() ?: break
                if (l.startsWith("S ")) {
                    val nuevos = l.removePrefix("S ").toIntOrNull() ?: continue
                    if (nuevos != extras) { extras = nuevos; alCambiar(Estado.Dentro(jugador, latencia, extras)) }
                }
                val n = l.removePrefix("R ").toIntOrNull()
                if (l.startsWith("R ") && n != null && !porUdp) {
                    latencia = (reloj() - n).coerceIn(0, 9999)
                    alCambiar(Estado.Dentro(jugador, latencia, extras))
                    enviar("L $latencia")
                }
            }
        } catch (e: Exception) {
            // El motivo ya está escrito según en qué punto se cortó.
        } finally {
            emisor?.interrupt()
            udp?.close()
            runCatching { socket?.close() }
            if (activo) alCambiar(Estado.Fuera(motivo))
            activo = false
        }
    }
}
