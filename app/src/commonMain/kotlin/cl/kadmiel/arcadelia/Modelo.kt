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
}

data class Juego(
    val id: String,
    val nombre: String,
    val autor: String,
    val resumen: String,
    val jugadores: String,
    val licencia: String,
    val imagen: DrawableResource,
)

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
