package cl.kadmiel.arcadelia.red

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

data class Jugador(val numero: Int, val nombre: String, val latencia: Int?, val web: Boolean)

/**
 * La sala: vive en el equipo que muestra el juego. Recibe a los teléfonos, les da
 * un puesto y guarda qué botones tiene apretados cada uno.
 *
 * `alCambiar` y `alPedirMenu` se llaman desde hilos de red.
 */
class Sala(
    private val nombre: String,
    private val alCambiar: () -> Unit,
    private val alPedirMenu: (jugador: Int) -> Unit = {},
    private val puertoSala: Int = Protocolo.PUERTO_SALA,
    private val puertoBusqueda: Int = Protocolo.PUERTO_BUSQUEDA,
) {
    private class Puesto(val socket: Socket, val ficha: String, val nombre: String, val web: Boolean, val clave: Int) {
        @Volatile var botones = 0
        @Volatile var botonesEn = 0L
        @Volatile var serie = 0
        @Volatile var latencia: Int? = null
        @Volatile var rapido = false  // ya llegaron botones por UDP
    }

    /** Puestos ocupados por joysticks del propio equipo, un bit por cada uno: los teléfonos toman los otros. */
    @Volatile var reservados = 0

    /** Los botones extra de la consola en juego: los teléfonos los muestran solo cuando hacen falta. */
    @Volatile var extras = 0

    private val azar = SecureRandom()
    val codigo: String = "%04d".format(azar.nextInt(10000))
    var puerto = 0
        private set

    private val puestos = arrayOfNulls<Puesto>(Protocolo.JUGADORES)
    private val abiertas = Collections.newSetFromMap(ConcurrentHashMap<Socket, Boolean>())
    private val errores = ConcurrentHashMap<InetAddress, Pair<Int, Long>>()
    private var servidor: ServerSocket? = null
    private var rapido: DatagramSocket? = null
    private var busqueda: DatagramSocket? = null
    private var vigia: Thread? = null
    @Volatile private var activa = false

    /** Abre la sala. Devuelve false si el equipo no deja escuchar en la red. */
    fun abrir(): Boolean = runCatching {
        val s = runCatching { escuchar(puertoSala) }.getOrElse { escuchar(0) }
        servidor = s
        puerto = s.localPort
        // El canal rápido usa el mismo número de puerto que el de la sala.
        rapido = DatagramSocket(puerto)
        busqueda = runCatching {
            DatagramSocket(null).apply { reuseAddress = true; bind(InetSocketAddress(puertoBusqueda)) }
        }.getOrNull()  // sin búsqueda automática aún se puede entrar con el QR
        activa = true
        thread(isDaemon = true, name = "sala") { atender(s) }
        thread(isDaemon = true, name = "sala-rapida") { recibir(rapido!!) }
        busqueda?.let { thread(isDaemon = true, name = "sala-busqueda") { responder(it) } }
        vigia = thread(isDaemon = true, name = "sala-vigia") { vigilar() }
        true
    }.getOrElse { cerrar(); false }

    private fun escuchar(p: Int) = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(p)) }

    fun cerrar() {
        activa = false
        vigia?.interrupt()
        runCatching { servidor?.close() }
        rapido?.close()
        busqueda?.close()
        abiertas.forEach { runCatching { it.close() } }
        synchronized(puestos) { puestos.fill(null) }
    }

    fun botones(puesto: Int): Int = synchronized(puestos) { puestos.getOrNull(puesto)?.botones ?: 0 }

    fun jugadores(): List<Jugador> = synchronized(puestos) {
        puestos.mapIndexedNotNull { i, p -> p?.let { Jugador(i + 1, it.nombre, it.latencia, it.web) } }
    }

    private fun atender(s: ServerSocket) {
        while (activa) {
            val c = runCatching { s.accept() }.getOrNull() ?: break
            if (!Protocolo.esLocal(c.inetAddress) || abiertas.size >= 12) { c.close(); continue }
            abiertas.add(c)
            thread(isDaemon = true, name = "control") {
                runCatching { conversar(c) }
                runCatching { c.close() }
                abiertas.remove(c)
                soltar(c)
            }
        }
    }

    private fun conversar(c: Socket) {
        c.tcpNoDelay = true
        c.soTimeout = 6000  // los controles mandan algo cada segundo
        val entrada = DataInputStream(BufferedInputStream(c.getInputStream()))
        val salida = c.getOutputStream()
        val primera = linea(entrada) ?: return
        if (primera.startsWith("GET ")) {
            val cabeceras = HashMap<String, String>()
            for (i in 0 until 60) {
                val l = linea(entrada) ?: return
                if (l.isEmpty()) break
                val p = l.indexOf(':')
                if (p > 0) cabeceras[l.substring(0, p).lowercase()] = l.substring(p + 1).trim()
            }
            val clave = cabeceras["sec-websocket-key"]
            if (clave == null) { pagina(primera, salida); return }
            salida.write(
                ("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                    "Sec-WebSocket-Accept: ${WebSocket.aceptar(clave)}\r\n\r\n").toByteArray(),
            )
            salida.flush()
            val enviar = { t: String -> WebSocket.escribir(salida, t.toByteArray()) }
            while (activa) {
                if (!orden(c, WebSocket.leer(entrada, salida) ?: return, true, enviar)) return
            }
        } else {
            val enviar = { t: String -> synchronized(salida) { salida.write("$t\n".toByteArray()); salida.flush() } }
            var l: String? = primera
            while (activa && l != null) {
                if (!orden(c, l, false, enviar)) return
                l = linea(entrada)
            }
        }
    }

    /** Una línea de hasta 1024 bytes; null si se cerró o es demasiado larga. */
    private fun linea(e: DataInputStream): String? {
        val b = java.io.ByteArrayOutputStream()
        while (b.size() <= 1024) {
            val c = e.read()
            if (c < 0) return null
            if (c == '\n'.code) return b.toString("UTF-8").trimEnd('\r')
            b.write(c)
        }
        return null
    }

    private fun pagina(pedido: String, salida: OutputStream) {
        val ruta = pedido.split(' ').getOrElse(1) { "/" }.substringBefore('?')
        val cuerpo = if (ruta == "/") javaClass.getResourceAsStream("/control.html")?.use { it.readBytes() } else null
        val estado = if (cuerpo == null) "404 Not Found" else "200 OK"
        salida.write(
            ("HTTP/1.1 $estado\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${cuerpo?.size ?: 0}\r\n" +
                "Cache-Control: no-store\r\nConnection: close\r\n\r\n").toByteArray(),
        )
        cuerpo?.let(salida::write)
        salida.flush()
    }

    private fun orden(c: Socket, texto: String, web: Boolean, enviar: (String) -> Unit): Boolean {
        val partes = texto.split(' ', limit = 4)
        val puesto = synchronized(puestos) { puestos.firstOrNull { it?.socket === c } }
        if (partes[0] == "H") {
            if (puesto != null || partes.size < 3) return false
            val de = c.inetAddress
            val ahora = System.currentTimeMillis()
            val fallos = errores[de]?.takeIf { ahora - it.second < 60_000 }?.first ?: 0
            // Cinco códigos errados y hay que esperar un minuto.
            if (fallos >= 5) { enviar("NO espera"); return false }
            if (partes[1] != codigo) {
                errores[de] = fallos + 1 to ahora
                enviar("NO codigo")
                return false
            }
            val ficha = partes[2].take(40)
            val apodo = partes.getOrElse(3) { "" }.filter { !it.isISOControl() }.trim().take(18)
            val nuevo: Puesto
            val numero: Int
            synchronized(puestos) {
                // El mismo teléfono que vuelve recupera su puesto.
                var i = puestos.indexOfFirst { it?.ficha == ficha }
                if (i >= 0) runCatching { puestos[i]!!.socket.close() } else {
                    i = puestos.indices.firstOrNull { reservados and (1 shl it) == 0 && puestos[it] == null }
                        ?: puestos.indexOfFirst { it == null }
                }
                if (i < 0) { enviar("NO llena"); return false }
                nuevo = Puesto(c, ficha, apodo.ifEmpty { "Jugador ${i + 1}" }, web, azar.nextInt())
                puestos[i] = nuevo
                numero = i + 1
            }
            enviar("OK $numero ${nuevo.clave}")
            enviar("S $extras")
            alCambiar()
            return true
        }
        if (puesto == null) return false
        val n = partes.getOrNull(1)?.toIntOrNull()
        when (partes[0]) {
            "B" -> if (n != null) apretar(puesto, n)
            "M" -> alPedirMenu(synchronized(puestos) { puestos.indexOf(puesto) } + 1)
            "P" -> if (n != null) { enviar("R $n"); enviar("S $extras") }
            "L" -> if (n != null && n in 0..9999 && puesto.latencia != n) { puesto.latencia = n; alCambiar() }
        }
        return true
    }

    private fun apretar(p: Puesto, botones: Int) {
        p.botonesEn = System.currentTimeMillis()
        val nuevos = botones and 0xfff  // solo los botones que existen
        if (p.botones != nuevos) { p.botones = nuevos; alCambiar() }
    }

    private fun soltar(c: Socket) {
        var habia = false
        synchronized(puestos) {
            for (i in puestos.indices) if (puestos[i]?.socket === c) { puestos[i] = null; habia = true }
        }
        if (habia && activa) alCambiar()
    }

    private fun recibir(s: DatagramSocket) {
        val datos = ByteArray(64)
        while (activa) {
            val d = DatagramPacket(datos, datos.size)
            if (runCatching { s.receive(d) }.isFailure) break
            val p = Protocolo.leer(datos, d.length) ?: continue
            val puesto = synchronized(puestos) { puestos.firstOrNull { it?.clave == p.clave } } ?: continue
            when (p.tipo) {
                Protocolo.TIPO_PING -> runCatching { s.send(DatagramPacket(datos, d.length, d.socketAddress)) }
                Protocolo.TIPO_BOTONES -> {
                    // Un paquete atrasado no puede deshacer uno más nuevo.
                    if (puesto.rapido && p.serie - puesto.serie <= 0) continue
                    puesto.serie = p.serie
                    puesto.rapido = true
                    apretar(puesto, p.botones)
                }
            }
        }
    }

    /** Si un teléfono deja de hablar con un botón apretado, se suelta solo. */
    private fun vigilar() {
        while (activa) {
            try { Thread.sleep(100) } catch (e: InterruptedException) { return }
            val ahora = System.currentTimeMillis()
            val colgados = synchronized(puestos) { puestos.filterNotNull().filter { it.botones != 0 && ahora - it.botonesEn > 700 } }
            colgados.forEach { it.botones = 0 }
            if (colgados.isNotEmpty()) alCambiar()
        }
    }

    private fun responder(s: DatagramSocket) {
        val datos = ByteArray(32)
        while (activa) {
            val d = DatagramPacket(datos, datos.size)
            if (runCatching { s.receive(d) }.isFailure) break
            if (String(datos, 0, d.length) != Protocolo.PREGUNTA || !Protocolo.esLocal(d.address)) continue
            val r = "${Protocolo.RESPUESTA}\t${nombre.take(30).replace('\t', ' ')}\t$puerto".toByteArray()
            runCatching { s.send(DatagramPacket(r, r.size, d.socketAddress)) }
        }
    }
}
