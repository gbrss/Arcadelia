package cl.kadmiel.arcadelia

import cl.kadmiel.arcadelia.recursos.Res
import cl.kadmiel.arcadelia.recursos.juego_croom
import cl.kadmiel.arcadelia.recursos.juego_thwaite
import org.jetbrains.compose.resources.DrawableResource

/** Botones del mando, con los bits que usa libretro. */
object Boton {
    const val B = 1 shl 0
    const val SELECT = 1 shl 2
    const val START = 1 shl 3
    const val ARRIBA = 1 shl 4
    const val ABAJO = 1 shl 5
    const val IZQUIERDA = 1 shl 6
    const val DERECHA = 1 shl 7
    const val A = 1 shl 8
    const val Y = 1 shl 1
    const val X = 1 shl 9
    const val L = 1 shl 10
    const val R = 1 shl 11
    /** Los que no tienen todas las consolas. */
    const val DE_ARRIBA = L or R
    const val DIAMANTE = X or Y
}

/**
 * Cada consola: su núcleo libretro, los archivos que abre y cómo se ve.
 * `ancho` y `alto` son los píxeles que muestra; `recorte`, las líneas que se quitan arriba y abajo.
 */
enum class Sistema(
    val nombre: String,
    val nucleo: String,
    val extensiones: List<String>,
    val aspecto: Float,
    val ancho: Int,
    val alto: Int,
    /** Botones que tiene además de la cruz, A, B, Select y Start. */
    val extras: Int = 0,
    val recorte: Int = 0,
    /** Su núcleo no viene dentro de la app: la persona lo descarga si acepta su licencia. */
    val complemento: Boolean = false,
    /** El archivo de BIOS que hace falta, que pone la persona. */
    val bios: String? = null,
    /** Cómo se llama esta consola en la base de datos abierta de libretro. */
    val base: String,
) {
    NES("NES", "fceumm", listOf("nes"), 1.22f, 256, 224, recorte = 8, base = "Nintendo - Nintendo Entertainment System"),
    GB("Game Boy", "gambatte", listOf("gb"), 160f / 144, 160, 144, base = "Nintendo - Game Boy"),
    GBC("Game Boy Color", "gambatte", listOf("gbc"), 160f / 144, 160, 144, base = "Nintendo - Game Boy Color"),
    GBA("Game Boy Advance", "mgba", listOf("gba"), 1.5f, 240, 160, extras = Boton.DE_ARRIBA, base = "Nintendo - Game Boy Advance"),
    PCE("PC Engine", "pcefast", listOf("pce"), 4f / 3, 256, 224, base = "NEC - PC Engine - TurboGrafx 16"),
    A2600("Atari 2600", "stella", listOf("a26"), 4f / 3, 160, 210, base = "Atari - 2600"),
    A7800("Atari 7800", "prosystem", listOf("a78"), 4f / 3, 320, 223, base = "Atari - 7800"),
    LYNX("Atari Lynx", "handy", listOf("lnx"), 160f / 102, 160, 102, extras = Boton.DE_ARRIBA, base = "Atari - Lynx"),
    NGP("Neo Geo Pocket", "neopop", listOf("ngp", "ngc"), 160f / 152, 160, 152, base = "SNK - Neo Geo Pocket"),
    WS("WonderSwan", "cygne", listOf("ws", "wsc"), 224f / 144, 224, 144, extras = Boton.DE_ARRIBA, base = "Bandai - WonderSwan"),
    NEOGEO("Neo Geo", "fbneo", listOf("zip"), 4f / 3, 320, 224, extras = Boton.DIAMANTE, complemento = true, bios = "neogeo.zip", base = "SNK - Neo Geo"),
    /** Los juegos en un solo archivo .neo, que abre un núcleo libre que sí viene dentro. */
    NEOGEO_NEO("Neo Geo", "geolith", listOf("neo"), 4f / 3, 320, 224, extras = Boton.DIAMANTE, bios = "neogeo.zip", base = "SNK - Neo Geo"),
    ;
    companion object {
        fun de(archivo: String): Sistema? {
            val e = archivo.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { e in it.extensiones }
        }
        /** Las consolas como las ve la persona: Neo Geo una sola vez, aunque tenga dos núcleos. */
        val consolas get() = entries.distinctBy { it.nombre }
        val TODAS_LAS_EXTENSIONES get() = entries.flatMap { it.extensiones }
    }
}

data class Juego(
    val id: String,
    val nombre: String,
    val autor: String,
    val resumen: String,
    val jugadores: String,
    val licencia: String,
    val imagen: DrawableResource?,
    val sistema: Sistema = Sistema.NES,
    /** El archivo, si es un juego que agregó la persona. */
    val archivo: String? = null,
) {
    val propio get() = archivo != null
}

val JUEGOS = listOf(
    Juego(
        "thwaite", "Thwaite", "Damian Yerrick",
        "Caen misiles sobre el pueblo. Deténlos con fuegos artificiales durante siete noches.",
        "1 o 2 jugadores", "GPL-3.0", Res.drawable.juego_thwaite,
    ),
    Juego(
        "croom", "Concentration Room", "Damian Yerrick",
        "Encuentra las parejas y sal de la cuarentena. Solo, contra la consola o contra un amigo.",
        "1 o 2 jugadores", "GPL-3.0", Res.drawable.juego_croom,
    ),
)
