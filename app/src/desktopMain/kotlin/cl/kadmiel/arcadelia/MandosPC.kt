package cl.kadmiel.arcadelia

import javax.swing.SwingUtilities
import kotlin.concurrent.thread

/** Los joysticks leídos con SDL, en la misma biblioteca del motor. */
private object MandosNativo {
    init { MotorNativo }  // la carga
    external fun abrir(): Boolean
    /** Espera unos milisegundos y deja [id, botones, estilo] de cada uno. Devuelve cuántos hay. */
    external fun leer(destino: IntArray): Int
    external fun nombre(cual: Int): ByteArray
}

/** Sigue a los joysticks USB y Bluetooth, y le cuenta a la consola cada cambio. */
class MandosPC(private val consola: Consola) {
    /** Solo se escucha con la ventana al frente: el joystick puede ser de otro programa. */
    @Volatile var alFrente = false

    fun iniciar() {
        // Se lee cada 4 ms en su propio hilo, para que el botón llegue en el cuadro siguiente.
        thread(isDaemon = true, name = "joysticks", priority = Thread.MAX_PRIORITY) {
            if (runCatching { MandosNativo.abrir() }.getOrDefault(false)) seguir()
            else println("Joysticks: no se pudieron abrir")
        }
    }

    private fun seguir() {
        val datos = IntArray(3 * 16)
        var antes = emptyMap<Int, Int>()
        while (true) {
            val n = MandosNativo.leer(datos)
            val ahora = LinkedHashMap<Int, Int>()
            for (i in 0 until n) {
                val id = datos[i * 3]
                ahora[id] = if (alFrente) datos[i * 3 + 1] else 0
                if (id !in antes) {
                    val nombre = limpio(String(MandosNativo.nombre(i), Charsets.UTF_8))
                    val nintendo = datos[i * 3 + 2] == 1
                    enPrincipal { consola.conectado(id, nombre, nintendo) }
                }
            }
            for (id in antes.keys - ahora.keys) enPrincipal { consola.desconectado(id) }
            for ((id, botones) in ahora) if (botones != (antes[id] ?: 0)) enPrincipal { consola.apretado(id, botones) }
            antes = ahora
        }
    }

    private fun limpio(nombre: String) = nombre.filter { !it.isISOControl() }.trim().take(32).ifEmpty { "Joystick" }
    private fun enPrincipal(accion: () -> Unit) = SwingUtilities.invokeLater(accion)
}
