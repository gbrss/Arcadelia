package cl.kadmiel.arcadelia

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.io.File

/** El motor del juego (C++). Cada sistema carga su propia biblioteca. */
interface Motor {
    fun abrir(juego: String, carpeta: String): Boolean
    fun cerrar()
    fun botones(puerto: Int, mascara: Int)
    fun pausar(pausa: Boolean)
    fun reiniciar()
    fun guardar(archivo: String): Boolean
    fun cargar(archivo: String): Boolean
}

/** Lo que cambia entre Android, Android TV, Windows y Linux. */
interface Plataforma {
    val motor: Motor
    /** Dónde se guardan las partidas. */
    val carpeta: File
    /** TV o computador: la sala se abre sola y no hay botones táctiles. */
    val esPantalla: Boolean
    /** Puede usarse como control de otra pantalla (teléfonos y tabletas). */
    val puedeSerControl: Boolean
    val nombreEquipo: String

    /** Deja el juego en un archivo y devuelve su ruta. */
    fun archivoDelJuego(id: String): String
    fun preferencia(clave: String): String?
    fun recordar(clave: String, valor: String)
    fun enPrincipal(accion: () -> Unit)
    fun vibrar()
    /** Pantalla completa y sin apagarse mientras se juega o se usa como control. */
    fun inmersivo(activo: Boolean)
    /** Permiso para escuchar búsquedas en la red mientras la sala está abierta. */
    fun redVisible(activa: Boolean) {}
    fun pantallaCompleta(): Unit = Unit

    @Composable
    fun Imagen(modifier: Modifier)
}
