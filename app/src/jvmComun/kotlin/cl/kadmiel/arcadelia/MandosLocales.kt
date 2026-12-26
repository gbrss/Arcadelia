package cl.kadmiel.arcadelia

/** Los botones de un joystick por su posición. La cruz, Start y Select usan los bits de [Boton]. */
object Fisico {
    const val SUR = 1 shl 16
    const val ESTE = 1 shl 17
    const val OESTE = 1 shl 18
    const val NORTE = 1 shl 19
    /** El botón central de un control remoto: elige, y en el juego no hace nada. */
    const val CENTRO = 1 shl 20
    /** El botón del logo o la palanca izquierda apretada: abre y cierra el menú. */
    const val MENU = 1 shl 21
    const val CRUZ = Boton.ARRIBA or Boton.ABAJO or Boton.IZQUIERDA or Boton.DERECHA
}

/**
 * Los joysticks conectados a este equipo, con las mismas reglas en todos los sistemas:
 * quien aprieta un botón toma el primer puesto de jugador libre y lo conserva hasta
 * desconectarse. Android y SDL solo informan qué botones están apretados.
 */
class MandosLocales(
    /** Se está jugando: los botones van al juego y no al menú. */
    private val enJuego: () -> Boolean,
    /** Ese puesto (desde 0) lo tiene un teléfono de la sala. */
    private val ocupado: (Int) -> Boolean,
) {
    private class Mando(val nombre: String, val aAlEste: Boolean, val juega: Boolean) {
        var botones = 0
        /** Seguían apretados al cambiar entre menú y juego: no cuentan hasta soltarlos. */
        var retenidos = 0
    }

    private val mandos = linkedMapOf<Int, Mando>()
    private val puestos = arrayOfNulls<Int>(2)
    private var jugando = false

    fun conocido(id: Int) = id in mandos

    /** `juega` es falso para un control remoto: sirve para elegir, pero no ocupa un puesto. */
    fun conectar(id: Int, nombre: String, aAlEste: Boolean = false, juega: Boolean = true) {
        mandos[id] = Mando(nombre, aAlEste, juega)
    }

    enum class Cambio { NADA, TOMA_PUESTO, SIN_PUESTO }

    /** Informa lo que tiene apretado ahora. */
    fun apretar(id: Int, botones: Int): Cambio {
        val m = mandos[id] ?: return Cambio.NADA
        ponerAlDia()
        val nuevos = botones and m.botones.inv()
        m.botones = botones
        m.retenidos = m.retenidos and botones
        if (nuevos == 0 || !m.juega || id in puestos) return Cambio.NADA
        val libre = puestos.indices.firstOrNull { puestos[it] == null && !ocupado(it) } ?: return Cambio.SIN_PUESTO
        puestos[libre] = id
        return Cambio.TOMA_PUESTO
    }

    /** Se desconectó. Devuelve true si estaba jugando. */
    fun olvidar(id: Int): Boolean {
        mandos.remove(id)
        val i = puestos.indexOf(id)
        if (i >= 0) puestos[i] = null
        return i >= 0
    }

    fun soltarTodo() { mandos.values.forEach { it.botones = 0; it.retenidos = 0 } }

    fun puesto(id: Int) = puestos.indexOf(id)
    fun nombre(id: Int) = mandos[id]?.nombre.orEmpty()
    /** Quién tiene cada puesto, por nombre. */
    fun jugadores(): List<String?> = puestos.map { id -> id?.let { mandos[it]?.nombre } }
    /** Un bit por cada puesto tomado. */
    fun reservados() = puestos.indices.sumOf { i -> if (puestos[i] != null) 1 shl i else 0 }

    fun mascara(puesto: Int): Int {
        ponerAlDia()
        return puestos[puesto]?.let { mandos[it] }?.let(::traducir) ?: 0
    }

    /** Los que no alcanzaron puesto igual pueden moverse por el menú. */
    fun sinPuesto(): Int {
        ponerAlDia()
        return if (jugando) 0 else mandos.filterKeys { it !in puestos }.values.fold(0) { a, m -> a or traducir(m) }
    }

    /** El botón que eligió en el menú no puede disparar en el juego, ni al revés. */
    private fun ponerAlDia() {
        val ahora = enJuego()
        if (ahora == jugando) return
        jugando = ahora
        mandos.values.forEach { it.retenidos = it.botones and Fisico.CRUZ.inv() }
    }

    private fun traducir(m: Mando): Int {
        val b = m.botones and m.retenidos.inv()
        fun hay(bits: Int) = b and bits != 0
        var r = b and (Fisico.CRUZ or Boton.START or Boton.SELECT)
        if (jugando) {
            // Por posición, como en la NES: A a la derecha y B abajo.
            if (hay(Fisico.ESTE or Fisico.NORTE)) r = r or Boton.A
            if (hay(Fisico.SUR or Fisico.OESTE)) r = r or Boton.B
        } else {
            // En el menú confirma el botón que dice A: abajo, o a la derecha en los de Nintendo.
            val (a, atras) = if (m.aAlEste) Fisico.ESTE to Fisico.SUR else Fisico.SUR to Fisico.ESTE
            if (hay(a or Fisico.CENTRO)) r = r or Boton.A
            if (hay(atras)) r = r or Boton.B
        }
        return r
    }
}
