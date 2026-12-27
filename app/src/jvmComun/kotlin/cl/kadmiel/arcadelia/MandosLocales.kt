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
    /** La palanca, en el mismo orden que la cruz y [PASO] bits más arriba. Va aparte para que asignar una no apague la otra. */
    const val PALANCA = 0xf shl 22
    const val PASO = 18
    /** Pone y saca la pantalla completa, donde hay ventana. */
    const val PANTALLA = 1 shl 26
    /** Los botones de arriba (L1 y R1). */
    const val L = 1 shl 27
    const val R = 1 shl 28
    const val CRUZ = Boton.ARRIBA or Boton.ABAJO or Boton.IZQUIERDA or Boton.DERECHA
}

/** Lo que se puede asignar a mano, en el orden en que se pregunta. */
enum class Destino(val bit: Int, val nombre: String) {
    ARRIBA(Boton.ARRIBA, "Arriba"),
    ABAJO(Boton.ABAJO, "Abajo"),
    IZQUIERDA(Boton.IZQUIERDA, "Izquierda"),
    DERECHA(Boton.DERECHA, "Derecha"),
    A(Boton.A, "A"),
    B(Boton.B, "B"),
    X(Boton.X, "X"),
    Y(Boton.Y, "Y"),
    L(Boton.L, "L"),
    R(Boton.R, "R"),
    SELECT(Boton.SELECT, "Select"),
    START(Boton.START, "Start"),
    MENU(Fisico.MENU, "Abrir el menú"),
    PANTALLA(Fisico.PANTALLA, "Pantalla completa"),
    ;
    /** No mueven el juego: hacen algo en la app. */
    val deLaApp get() = this == MENU || this == PANTALLA
}

/**
 * Botones elegidos por la persona. `codigos` dice qué entrada del joystick es cada destino, y
 * `anula`, qué significaban antes esas entradas, para que un botón no haga dos cosas.
 * Lo que no está asignado sigue como lo reconoce el sistema.
 */
data class Asignacion(
    val codigos: Map<Destino, Int> = emptyMap(),
    val anula: Int = 0,
    /** La palanca mueve igual que la cruz, aunque la cruz esté asignada a mano. */
    val palanca: Boolean = true,
) {
    fun con(d: Destino, codigo: Int, antes: Int) =
        copy(codigos = codigos.filterValues { it != codigo } + (d to codigo), anula = anula or antes)

    fun escrita() = codigos.entries.joinToString(" ") { "${it.key.name}=${it.value}" } + " anula=$anula" + if (palanca) "" else " palanca=0"

    companion object {
        fun leer(texto: String?): Asignacion {
            val pares = texto.orEmpty().split(' ').mapNotNull { p ->
                p.substringAfter('=', "").toIntOrNull()?.let { p.substringBefore('=') to it }
            }.toMap()
            return Asignacion(Destino.entries.mapNotNull { d -> pares[d.name]?.let { d to it } }.toMap(), pares["anula"] ?: 0, pares["palanca"] != 0)
        }
    }
}

/**
 * Los joysticks conectados a este equipo, con las mismas reglas en todos los sistemas:
 * quien aprieta un botón toma el primer puesto de jugador libre y lo conserva hasta
 * desconectarse. Android y SDL solo informan qué está apretado.
 */
class MandosLocales(
    /** Se está jugando: los botones van al juego y no al menú. */
    private val enJuego: () -> Boolean,
    /** Ese puesto (desde 0) lo tiene un teléfono de la sala. */
    private val ocupado: (Int) -> Boolean,
    /** Los botones extra de la consola que se está jugando. */
    private val extras: () -> Int = { 0 },
) {
    class Mando internal constructor(val id: Int, val nombre: String, val modelo: String, val fallo: String?, internal val aAlEste: Boolean, val juega: Boolean) {
        var asignacion = Asignacion()
            internal set
        var activo = true
            internal set
        /** Interpretados por el sistema, con los bits de [Fisico]. */
        internal var botones = 0
        /** Las entradas apretadas, sin interpretar. */
        var crudo: Set<Int> = emptySet()
            internal set
        /** Seguían apretados al cambiar entre menú y juego: no cuentan hasta soltarlos. */
        internal var retenidos = 0
        internal var crudoRetenido: Set<Int> = emptySet()
    }

    private val mandos = linkedMapOf<Int, Mando>()
    private val puestos = arrayOfNulls<Int>(2)
    private var jugando = false

    fun todos(): List<Mando> = mandos.values.filter { it.juega }
    fun mando(id: Int) = mandos[id]

    fun conectar(
        id: Int, nombre: String, aAlEste: Boolean = false, juega: Boolean = true,
        modelo: String = nombre, fallo: String? = null, asignacion: Asignacion = Asignacion(),
    ) {
        mandos[id] = Mando(id, nombre, modelo, fallo, aAlEste, juega).also { it.asignacion = asignacion }
    }

    /** Vale para todos los joysticks del mismo modelo. */
    fun asignar(modelo: String, a: Asignacion) = mandos.values.filter { it.modelo == modelo }.forEach { it.asignacion = a }

    enum class Cambio { NADA, TOMA_PUESTO, SIN_PUESTO }

    /** Informa lo que tiene apretado ahora. */
    fun apretar(id: Int, botones: Int, crudo: Set<Int> = emptySet()): Cambio {
        val m = mandos[id] ?: return Cambio.NADA
        ponerAlDia()
        val nuevos = botones and m.botones.inv() != 0 || (crudo - m.crudo).isNotEmpty()
        m.botones = botones
        m.crudo = crudo
        m.retenidos = m.retenidos and botones
        m.crudoRetenido = m.crudoRetenido intersect crudo
        if (!nuevos || !m.juega || !m.activo || id in puestos) return Cambio.NADA
        val libre = puestos.indices.firstOrNull { puestos[it] == null && !ocupado(it) } ?: return Cambio.SIN_PUESTO
        puestos[libre] = id
        return Cambio.TOMA_PUESTO
    }

    /** Se desconectó. Devuelve true si estaba jugando. */
    fun olvidar(id: Int): Boolean {
        mandos.remove(id)
        return dejarPuesto(id)
    }

    private fun dejarPuesto(id: Int): Boolean {
        val i = puestos.indexOf(id)
        if (i >= 0) puestos[i] = null
        return i >= 0
    }

    /** Pasa al siguiente: jugador 1, jugador 2, desactivado. Si hay otro joystick en ese puesto, lo cambian. */
    fun rotarPuesto(id: Int) {
        val m = mandos[id] ?: return
        val aqui = puestos.indexOf(id)
        val sigue = (aqui + 1 until puestos.size).firstOrNull { !ocupado(it) }
        if (sigue == null && m.activo) {
            dejarPuesto(id)
            m.activo = false
            return
        }
        m.activo = true
        if (sigue == null) return
        val otro = puestos[sigue]
        if (aqui >= 0) puestos[aqui] = otro
        puestos[sigue] = id
    }

    fun soltarTodo() { mandos.values.forEach { it.botones = 0; it.crudo = emptySet(); it.retenidos = 0; it.crudoRetenido = emptySet() } }

    fun puesto(id: Int) = puestos.indexOf(id)
    fun nombre(id: Int) = mandos[id]?.nombre.orEmpty()
    /** Quién tiene cada puesto, por nombre. */
    fun jugadores(): List<String?> = puestos.map { id -> id?.let { mandos[it]?.nombre } }
    /** Un bit por cada puesto tomado. */
    fun reservados() = puestos.indices.sumOf { i -> if (puestos[i] != null) 1 shl i else 0 }

    fun mascara(puesto: Int): Int {
        ponerAlDia()
        return puestos[puesto]?.let { mandos[it] }?.let { traducir(it, jugando) } ?: 0
    }

    /** Los que no alcanzaron puesto igual pueden moverse por el menú. */
    fun sinPuesto(): Int {
        ponerAlDia()
        return if (jugando) 0 else mandos.values.filter { it.id !in puestos && it.activo }.fold(0) { a, m -> a or traducir(m, false) }
    }

    /** Tiene apretado el botón que abre el menú. */
    fun pideMenu(id: Int) = pide(id, Destino.MENU)
    /** Tiene apretado el botón de pantalla completa. */
    fun pidePantalla(id: Int): Boolean {
        // Si la consola usa R, en el juego ese botón es del juego (salvo que se haya asignado a mano).
        if (enJuego() && extras() and Boton.R != 0 && mandos[id]?.asignacion?.codigos?.get(Destino.PANTALLA) == null) return false
        return pide(id, Destino.PANTALLA)
    }

    private fun pide(id: Int, d: Destino): Boolean {
        val m = mandos[id]?.takeIf { it.activo } ?: return false
        return m.asignacion.codigos[d]?.let { it in m.crudo && it !in m.crudoRetenido }
            ?: (m.botones and m.asignacion.anula.inv() and m.retenidos.inv() and d.bit != 0)
    }

    /** Cómo se vería en el juego lo que aprieta ahora, para probarlo. */
    fun enPrueba(id: Int): Int = mandos[id]?.let { traducir(it, true, retener = false) or if (pideMenu(id)) Fisico.MENU else 0 } ?: 0

    /** Lo que está apretado no cuenta hasta soltarlo: el botón que eligió en el menú no dispara en el juego, ni al revés. */
    fun retener() = mandos.values.forEach { m ->
        m.retenidos = m.botones and (Fisico.CRUZ or Fisico.PALANCA).inv()
        val cruz = m.asignacion.codigos.filterKeys { it.bit and Fisico.CRUZ != 0 }.values
        m.crudoRetenido = m.crudo - cruz.toSet()
    }

    private fun ponerAlDia() {
        val ahora = enJuego()
        if (ahora == jugando) return
        jugando = ahora
        retener()
    }

    private fun traducir(m: Mando, jugando: Boolean, retener: Boolean = true): Int {
        val a = m.asignacion
        val b = m.botones and a.anula.inv() and (if (retener) m.retenidos.inv() else -1)
        fun hay(bits: Int) = b and bits != 0
        var r = b and (Fisico.CRUZ or Boton.START or Boton.SELECT)
        if (a.palanca) r = r or ((b and Fisico.PALANCA) ushr Fisico.PASO)
        if (jugando) {
            val tiene = extras()
            // Por posición, como en la NES: A a la derecha y B abajo.
            if (tiene and Boton.DIAMANTE == 0) {
                if (hay(Fisico.ESTE or Fisico.NORTE)) r = r or Boton.A
                if (hay(Fisico.SUR or Fisico.OESTE)) r = r or Boton.B
            } else {
                if (hay(Fisico.ESTE)) r = r or Boton.A
                if (hay(Fisico.SUR)) r = r or Boton.B
                if (hay(Fisico.NORTE)) r = r or Boton.X
                if (hay(Fisico.OESTE)) r = r or Boton.Y
            }
            if (hay(Fisico.L)) r = r or (tiene and Boton.L)
            if (hay(Fisico.R)) r = r or (tiene and Boton.R)
        } else {
            // En el menú confirma el botón que dice A: abajo, o a la derecha en los de Nintendo.
            val (si, atras) = if (m.aAlEste) Fisico.ESTE to Fisico.SUR else Fisico.SUR to Fisico.ESTE
            if (hay(si or Fisico.CENTRO)) r = r or Boton.A
            if (hay(atras)) r = r or Boton.B
        }
        // Un botón asignado a mano reemplaza al que reconoció el sistema. Las direcciones se suman:
        // la cruz y la palanca sirven a la vez, y lo que se asignó ya no significa lo de antes.
        for (d in a.codigos.keys) if (!d.deLaApp && d.bit and Fisico.CRUZ == 0) r = r and d.bit.inv()
        for ((d, codigo) in a.codigos) {
            if (!d.deLaApp && codigo in m.crudo && !(retener && codigo in m.crudoRetenido)) r = r or d.bit
        }
        return r
    }
}

/**
 * Lo que recibe el juego de cada jugador. En la NES casi todos los juegos miran Start y Select
 * solo en el primer mando: con `compartir`, los del segundo también cuentan como del primero.
 */
fun repartir(uno: Int, dos: Int, compartir: Boolean): Pair<Int, Int> =
    (if (compartir) uno or (dos and (Boton.START or Boton.SELECT)) else uno) to dos
