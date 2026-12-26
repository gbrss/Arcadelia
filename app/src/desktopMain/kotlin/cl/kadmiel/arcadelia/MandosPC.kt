package cl.kadmiel.arcadelia

import javax.swing.SwingUtilities
import kotlin.concurrent.thread

/** Los joysticks leídos con SDL, en la misma biblioteca del motor. */
private object MandosNativo {
    init { MotorNativo }  // la carga
    external fun abrir(): Boolean
    /** Espera unos milisegundos y deja [id, botones, estilo, crudo bajo, crudo alto] de cada uno. Devuelve cuántos hay. */
    external fun leer(destino: IntArray): Int
    /** Cambia cuando se conecta, se desconecta o falla alguno. */
    external fun serie(): Int
    /** dato: 0 nombre, 1 modelo, 2 fallo, 3 diagnóstico de todos, 4 recorrido de los ejes. */
    external fun texto(cual: Int, dato: Int): ByteArray
}

/** Sigue a los joysticks USB y Bluetooth, y le cuenta a la consola cada cambio. */
class MandosPC(private val consola: Consola) {
    /** Solo se escucha con la ventana al frente: el joystick puede ser de otro programa. */
    @Volatile var alFrente = false
    @Volatile private var detalle = ""
    @Volatile private var ejes = ""
    val diagnostico get() = detalle + ejes

    fun iniciar() {
        // Se lee cada 4 ms en su propio hilo, para que el botón llegue en el cuadro siguiente.
        thread(isDaemon = true, name = "joysticks", priority = Thread.MAX_PRIORITY) {
            if (runCatching { MandosNativo.abrir() }.getOrDefault(false)) seguir()
            else println("Joysticks: no se pudieron abrir")
        }
    }

    private class Leido(val botones: Int, val crudo: Long, val fallo: Boolean)

    private fun texto(cual: Int, dato: Int) = String(MandosNativo.texto(cual, dato), Charsets.UTF_8)

    private fun seguir() {
        val datos = IntArray(5 * 16)
        var antes = emptyMap<Int, Leido>()
        var serie = -1
        var vuelta = 0
        while (true) {
            val n = MandosNativo.leer(datos)
            MandosNativo.serie().let {
                if (it == serie) return@let
                serie = it
                val nuevo = texto(0, 3)
                if (nuevo != detalle) print(nuevo)
                detalle = nuevo
            }
            if (consola.ajustes.abierto && vuelta++ % 50 == 0) ejes = texto(0, 4)
            val escucha = alFrente || consola.ajustes.enSegundoPlano
            val ahora = LinkedHashMap<Int, Leido>()
            for (i in 0 until n) {
                val d = i * 5
                val id = datos[d]
                val crudo = (datos[d + 4].toLong() shl 32) or (datos[d + 3].toLong() and 0xffffffffL)
                val fallo = datos[d + 2] and 2 != 0
                val previo = antes[id]
                if (previo == null || previo.fallo != fallo) {
                    val nombre = limpio(texto(i, 0))
                    val modelo = texto(i, 1)
                    val motivo = if (fallo) texto(i, 2) else null
                    val nintendo = datos[d + 2] and 1 != 0
                    enPrincipal { consola.conectado(id, nombre, nintendo, modelo, motivo) }
                }
                ahora[id] = if (escucha) Leido(datos[d + 1], crudo, fallo) else Leido(0, 0, fallo)
                if (!escucha) {
                    // Se usa el joystick, pero Arcadelia está detrás: que se sepa por qué no responde.
                    if (crudo != 0L && detras[id] == 0L) enPrincipal { consola.aviso = "Haz clic en Arcadelia para usar el joystick" }
                    detras[id] = crudo
                }
            }
            for (id in antes.keys - ahora.keys) { detras.remove(id); enPrincipal { consola.desconectado(id) } }
            for ((id, l) in ahora) {
                val previo = antes[id]
                if (l.botones == (previo?.botones ?: 0) && l.crudo == (previo?.crudo ?: 0L)) continue
                val crudo = (0 until 56).filterTo(HashSet()) { l.crudo shr it and 1L != 0L }
                enPrincipal { consola.apretado(id, l.botones, crudo) }
            }
            antes = ahora
        }
    }

    private val detras = HashMap<Int, Long>()

    private fun limpio(nombre: String) = nombre.filter { !it.isISOControl() }.trim().take(32).ifEmpty { "Joystick" }
    private fun enPrincipal(accion: () -> Unit) = SwingUtilities.invokeLater(accion)
}

/** Los códigos de `Mando.crudo` en mandos.h. Los botones se cuentan desde 1, como en Windows. */
internal fun nombreEntradaPC(codigo: Int) = when {
    codigo < 32 -> "Botón ${codigo + 1}"
    // En casi todos, los dos primeros ejes son la palanca.
    codigo < 36 -> "Palanca " + listOf("izquierda", "derecha", "arriba", "abajo")[codigo - 32]
    codigo < 48 -> "Eje ${(codigo - 32) / 2 + 1} " + if (codigo % 2 == 0) "-" else "+"
    else -> "Cruz " + listOf("arriba", "derecha", "abajo", "izquierda")[(codigo - 48) % 4]
}
