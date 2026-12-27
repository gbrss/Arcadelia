package cl.kadmiel.arcadelia

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.io.File
import java.io.InputStream
import javax.net.ssl.SSLSocketFactory

/** El motor del juego (C++). Cada sistema carga su propia biblioteca. */
interface Motor {
    /** `complemento` es el núcleo descargado, para las consolas que no vienen dentro de la app. */
    fun abrir(juego: String, carpeta: String, sistema: Sistema, complemento: String? = null): Boolean
    /** Si ese núcleo descargado se puede cargar en este equipo. */
    fun sirve(nucleo: String): Boolean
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
    /** Donde quedan los complementos descargados. */
    val carpetaComplementos: File get() = File(carpeta.parentFile, "complementos")
    /** Cómo se llama lo que le toca descargar a este equipo, después de "NeoGeo-". */
    val claveComplemento: String get() = sistema
    /** Donde quedan los juegos que agrega la persona. */
    val carpetaJuegos: File
    /**
     * Abre el selector de archivos del sistema y entrega cada elegido en el hilo principal.
     * Devuelve false si el equipo no tiene selector.
     */
    fun elegirJuegos(recibir: (List<Pair<String, () -> InputStream>>) -> Unit): Boolean
    fun preferencia(clave: String): String?
    fun recordar(clave: String, valor: String)
    fun enPrincipal(accion: () -> Unit)
    fun vibrar()
    /** Pantalla completa y sin apagarse mientras se juega o se usa como control. */
    fun inmersivo(activo: Boolean)
    /** Permiso para escuchar búsquedas en la red mientras la sala está abierta. */
    fun redVisible(activa: Boolean) {}
    fun pantallaCompleta(): Unit = Unit
    /** Null donde no se puede elegir (Android siempre la usa entera). */
    val enPantallaCompleta: Boolean? get() = null
    /** Corre en una ventana, junto a otros programas. */
    val tieneVentana: Boolean get() = false
    /** Cómo se llama una entrada del joystick, según el código que entrega este sistema. */
    fun nombreEntrada(codigo: Int): String
    /** Datos del equipo y de los joysticks, para pedir ayuda. */
    fun diagnostico(): String
    fun copiar(texto: String)

    // ---- Versión nueva ----
    /** La versión instalada; vacía si no viene de un paquete publicado. */
    val version: String
    /** De dónde se descargan las versiones nuevas. */
    val fuente: String
    /** "Android", "Windows" o "Linux": cuál de los archivos publicados le toca. */
    val sistema: String
    /** El nivel de Android, para no ofrecer una versión que no se puede instalar. */
    val nivel: Int get() = Int.MAX_VALUE
    /** Certificados propios si los del sistema son demasiado antiguos. */
    fun conexion(): SSLSocketFactory? = null
    val carpetaVersion: File
    /** Qué va a pasar al instalar, para la tarjeta. */
    val ayudaInstalar: String
    /** Se llama al abrir: si la última actualización falló, devuelve el motivo. */
    fun resultadoAnterior(): String? = null
    /** Falla con un mensaje claro si aquí no se puede actualizar. Se llama antes de descargar. */
    fun comprobarQueSePuede() {}
    /** Pone la versión ya descargada y comprobada. No se llama en el hilo principal. */
    fun instalar(paquete: File)

    @Composable
    fun Imagen(modifier: Modifier, graficos: Graficos)
}
