package cl.kadmiel.arcadelia

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.io.File
import java.net.InetAddress
import java.util.Properties
import javax.swing.SwingUtilities

/** El motor en C++ compilado para Windows o Linux. */
object MotorNativo : Motor {
    private val carpeta: File = File(
        System.getProperty("compose.application.resources.dir") ?: System.getenv("ARCADELIA_NATIVO") ?: "nativo/common",
    ).absoluteFile
    private val extension = if (System.getProperty("os.name").startsWith("Windows")) "dll" else "so"

    init { System.load(File(carpeta, "libarcadelia.$extension").path) }

    private external fun abrir(nucleo: String, juego: String, carpeta: String): Boolean
    override fun abrir(juego: String, carpeta: String) = abrir(File(this.carpeta, "libfceumm.$extension").path, juego, carpeta)
    external override fun cerrar()
    external override fun botones(puerto: Int, mascara: Int)
    external override fun pausar(pausa: Boolean)
    external override fun reiniciar()
    external override fun guardar(archivo: String): Boolean
    external override fun cargar(archivo: String): Boolean
    external fun imagen(destino: ByteArray): Boolean
}

class Computador : Plataforma {
    var completa by mutableStateOf(false)

    private val base = File(
        System.getenv("APPDATA")?.let { File(it, "Arcadelia").path }
            ?: File(System.getProperty("user.home"), ".arcadelia").path,
    ).apply { mkdirs() }
    private val archivo = File(base, "preferencias")
    private val preferencias = Properties().apply { if (archivo.exists()) archivo.inputStream().use(::load) }

    override val motor: Motor get() = MotorNativo
    override val carpeta = File(base, "partidas").apply { mkdirs() }
    override val esPantalla = true
    override val puedeSerControl = false
    override val nombreEquipo: String = runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("PC")

    override fun archivoDelJuego(id: String): String {
        val destino = File(base, "juegos/$id.nes")
        destino.parentFile.mkdirs()
        javaClass.getResourceAsStream("/juegos/$id.nes")!!.use { e -> destino.outputStream().use { e.copyTo(it) } }
        return destino.path
    }

    override fun preferencia(clave: String): String? = preferencias.getProperty(clave)
    override fun recordar(clave: String, valor: String) {
        preferencias.setProperty(clave, valor)
        archivo.outputStream().use { preferencias.store(it, null) }
    }
    override fun enPrincipal(accion: () -> Unit) = SwingUtilities.invokeLater(accion)
    override fun vibrar() {}
    override fun inmersivo(activo: Boolean) {}
    override fun pantallaCompleta() { completa = !completa }

    @Composable
    override fun Imagen(modifier: Modifier) {
        var cuadro by remember { mutableIntStateOf(0) }
        val pixeles = remember { ByteArray(256 * 240 * 4) }
        val mapa = remember {
            Bitmap().apply { allocPixels(ImageInfo(256, 240, ColorType.RGBA_8888, ColorAlphaType.OPAQUE)) }
        }
        val imagen = remember { mapa.asComposeImageBitmap() }
        LaunchedEffect(Unit) {
            while (true) withFrameNanos {
                if (MotorNativo.imagen(pixeles)) { mapa.installPixels(pixeles); cuadro++ }
            }
        }
        Canvas(modifier) {
            cuadro
            drawImage(
                imagen, IntOffset(0, 8), IntSize(256, 224), IntOffset.Zero,
                IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None,
            )
        }
    }
}

/** Teclado: flechas, X = A, Z = B, Enter = Start, Mayúscula = Select. */
private fun boton(k: Key) = when (k) {
    Key.DirectionUp -> Boton.ARRIBA
    Key.DirectionDown -> Boton.ABAJO
    Key.DirectionLeft -> Boton.IZQUIERDA
    Key.DirectionRight -> Boton.DERECHA
    Key.X -> Boton.A
    Key.Z -> Boton.B
    Key.Enter -> Boton.START
    Key.ShiftLeft, Key.ShiftRight -> Boton.SELECT
    else -> 0
}

fun main() {
    val computador = Computador()
    val consola = Consola(computador)
    var teclado = 0
    application {
        val estado = rememberWindowState(width = 1180.dp, height = 760.dp)
        LaunchedEffect(computador.completa) {
            estado.placement = if (computador.completa) WindowPlacement.Fullscreen else WindowPlacement.Floating
        }
        Window(
            onCloseRequest = { consola.terminar(); exitApplication() },
            title = "Arcadelia",
            state = estado,
            onPreviewKeyEvent = { e ->
                val baja = e.type == KeyEventType.KeyDown
                val b = boton(e.key)
                when {
                    b != 0 -> {
                        teclado = if (baja) teclado or b else teclado and b.inv()
                        consola.mandos(teclado, 0, 0)
                        true
                    }
                    e.key == Key.Escape -> { if (baja) consola.atras(); true }
                    e.key == Key.F11 -> { if (baja) computador.pantallaCompleta(); true }
                    else -> false
                }
            },
        ) { Aplicacion(consola, computador) }
    }
}
