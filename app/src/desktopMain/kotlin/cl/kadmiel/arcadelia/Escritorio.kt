package cl.kadmiel.arcadelia

import androidx.compose.foundation.Canvas
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.WindowPosition
import java.awt.GraphicsConfiguration
import java.awt.MouseInfo
import kotlinx.coroutines.delay
import java.awt.Rectangle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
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
import cl.kadmiel.arcadelia.red.FalloVersion
import cl.kadmiel.arcadelia.red.Relevo
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.io.File
import androidx.compose.ui.graphics.ImageBitmap
import java.io.InputStream
import java.awt.Frame
import java.awt.FileDialog
import java.net.InetAddress
import java.util.Properties
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

/** El motor en C++ compilado para Windows o Linux. */
object MotorNativo : Motor {
    private val carpeta: File = File(
        System.getProperty("compose.application.resources.dir") ?: System.getenv("ARCADELIA_NATIVO") ?: "nativo/common",
    ).absoluteFile
    private val extension = if (System.getProperty("os.name").startsWith("Windows")) "dll" else "so"

    init { System.load(File(carpeta, "libarcadelia.$extension").path) }

    private external fun abrir(nucleo: String, juego: String, carpeta: String, recorte: Int): Boolean
    override fun abrir(juego: String, carpeta: String, sistema: Sistema, complemento: String?) =
        abrir(complemento ?: File(this.carpeta, "lib${sistema.nucleo}.$extension").path, juego, carpeta, sistema.recorte)
    external override fun sirve(nucleo: String): Boolean
    external override fun cerrar()
    external override fun botones(puerto: Int, mascara: Int)
    external override fun pausar(pausa: Boolean)
    external override fun reiniciar()
    external override fun guardar(archivo: String): Boolean
    external override fun cargar(archivo: String): Boolean
    external fun cuadro(factor: Int): Int
    external fun copiar(destino: ByteArray): Boolean
}

/** Las partidas y preferencias, fuera de la carpeta del programa. */
internal val base = File(
    System.getenv("APPDATA")?.let { File(it, "Arcadelia").path }
        ?: File(System.getProperty("user.home"), ".arcadelia").path,
).apply { mkdirs() }

class Computador : Plataforma {
    private val archivo = File(base, "preferencias")
    private val preferencias = Properties().apply { if (archivo.exists()) archivo.inputStream().use(::load) }

    /** Arranca en pantalla completa, y recuerda si la persona prefirió la ventana. */
    var completa by mutableStateOf(preferencias.getProperty("completa") != "no")
        private set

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

    override val carpetaJuegos get() = File(base, "mis-juegos").apply { mkdirs() }

    override fun elegirJuegos(recibir: (List<Pair<String, () -> InputStream>>) -> Unit): Boolean {
        val ventana = FileDialog(null as Frame?, "Agregar juegos", FileDialog.LOAD)
        ventana.isMultipleMode = true
        ventana.isVisible = true  // espera a que se cierre
        val elegidos = ventana.files.map { f -> f.name to { f.inputStream() as InputStream } }
        if (elegidos.isNotEmpty()) recibir(elegidos)
        return true
    }

    override fun preferencia(clave: String): String? = preferencias.getProperty(clave)
    override fun recordar(clave: String, valor: String) {
        preferencias.setProperty(clave, valor)
        archivo.outputStream().use { preferencias.store(it, null) }
    }
    override fun enPrincipal(accion: () -> Unit) = SwingUtilities.invokeLater(accion)
    override fun vibrar() {}
    override fun inmersivo(activo: Boolean) {}
    override fun pantallaCompleta() {
        completa = !completa
        recordar("completa", if (completa) "si" else "no")
    }
    override val enPantallaCompleta get() = completa
    override val tieneVentana = true
    override fun nombreEntrada(codigo: Int) = nombreEntradaPC(codigo)
    var joysticks: () -> String = { "" }
    override fun diagnostico() = "Arcadelia $version\n${System.getProperty("os.name")} ${System.getProperty("os.version")}\n" +
        joysticks().ifEmpty { "Sin joysticks\n" }
    override fun copiar(texto: String) = Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(texto), null)

    // ---- Versión nueva ----

    override val version: String = System.getProperty("arcadelia.version").orEmpty()
    override val fuente: String = System.getProperty("arcadelia.fuente").orEmpty()
    override val sistema = (if (System.getProperty("os.name").startsWith("Windows")) "Windows" else "Linux") +
        (if (Instalacion.tipo.isEmpty()) "" else "-" + Instalacion.tipo)
    override val carpetaVersion = File(base, "version")
    override val carpetaComplementos = File(base, "complementos").apply { mkdirs() }
    // "Linux-deb" o "Windows-exe" instalan distinto, pero el complemento es el mismo.
    override val claveComplemento get() = sistema.substringBefore('-')
    override val ayudaInstalar get() = "Descarga lista. Arcadelia se cerrará unos segundos y volverá a abrirse." +
        (if (Instalacion.tipo == "deb") " El sistema te pedirá tu clave." else "")
    private val raiz: File? = System.getProperty("compose.application.resources.dir")?.let { Relevo.raiz(File(it)) }

    override fun resultadoAnterior(): String? {
        raiz?.let(Relevo::limpiar)
        return File(carpetaVersion, Relevo.FALLO).takeIf { it.exists() }?.readText()
    }

    override fun comprobarQueSePuede() {
        if (Instalacion.tipo.isNotEmpty()) return  // lo hace el instalador
        if (raiz == null || !Relevo.sePuedeEscribir(raiz)) {
            throw FalloVersion("Arcadelia no puede escribir en su carpeta. Muévela a otra, como Documentos, e inténtalo otra vez")
        }
    }

    /** Abre la versión nueva para que tome el lugar de esta. Ver [Relevo]. */
    override fun instalar(paquete: File) {
        if (Instalacion.tipo.isNotEmpty()) {
            Instalacion.instalar(paquete, carpetaVersion, File(carpetaVersion, Relevo.FALLO))
            return cerrarPorActualizacion()
        }
        val aqui = raiz ?: throw FalloVersion("No se encontró la carpeta de Arcadelia")
        val nueva = Relevo.desempacar(paquete, File(carpetaVersion, "nueva"))
        val listo = File(carpetaVersion, Relevo.LISTO).apply { delete() }
        Properties().apply {
            setProperty("raiz", aqui.path)
            setProperty("proceso", ProcessHandle.current().pid().toString())
        }.let { e -> File(carpetaVersion, Relevo.ENCARGO).writer().use { e.store(it, null) } }
        if (!Relevo.esperarListo(Relevo.abrir(Relevo.lanzador(nueva), "--relevo"), listo, 90)) {
            throw FalloVersion("La versión nueva no se pudo abrir en este equipo. Sigues con la actual")
        }
        cerrarPorActualizacion()
    }

    private fun cerrarPorActualizacion() {
        enPrincipal { alCerrar(); exitProcess(0) }
        Thread.sleep(10_000)  // la app se está cerrando
    }

    /** Lo que hay que hacer antes de cerrarse. */
    var alCerrar: () -> Unit = {}

    @Composable
    override fun Imagen(modifier: Modifier, graficos: Graficos) {
        var cuadro by remember { mutableIntStateOf(0) }
        val factor = graficos.calidad.factor
        val lienzo = remember(factor) { Lienzo() }
        LaunchedEffect(factor) {
            while (true) withFrameNanos { if (lienzo.poner(MotorNativo.cuadro(factor))) cuadro++ }
        }
        Canvas(modifier) {
            cuadro
            val imagen = lienzo.imagen ?: return@Canvas
            dibujarCuadro(
                imagen, graficos, IntOffset.Zero, IntSize(imagen.width, imagen.height),
                lineas = imagen.height / factor, columnas = imagen.width / factor,
            )
        }
    }
}

/** La imagen del juego, del tamaño que entregue cada consola. */
private class Lienzo {
    private var pixeles = ByteArray(0)
    private var mapa: Bitmap? = null
    var imagen: ImageBitmap? = null
        private set

    fun poner(medida: Int): Boolean {
        if (medida == 0) return false
        val ancho = medida ushr 16
        val alto = medida and 0xffff
        if (mapa?.width != ancho || mapa?.height != alto) {
            pixeles = ByteArray(ancho * alto * 4)
            mapa = Bitmap().apply { allocPixels(ImageInfo(ancho, alto, ColorType.RGBA_8888, ColorAlphaType.OPAQUE)) }
            imagen = mapa!!.asComposeImageBitmap()
        }
        if (!MotorNativo.copiar(pixeles)) return false
        mapa!!.installPixels(pixeles)
        return true
    }
}

/** El ícono en varios tamaños: el sistema usa el más cercano y los píxeles quedan nítidos. */
internal fun iconos(): List<java.awt.Image> = listOf(16, 24, 32, 48, 64, 128, 256).mapNotNull { n ->
    Computador::class.java.getResource("/iconos/$n.png")?.let { javax.imageio.ImageIO.read(it) }
}

/** Teclado: flechas, X = A, Z = B, Enter = Start, Mayúscula = Select. */
private fun boton(k: Key) = when (k) {
    Key.DirectionUp -> Boton.ARRIBA
    Key.DirectionDown -> Boton.ABAJO
    Key.DirectionLeft -> Boton.IZQUIERDA
    Key.DirectionRight -> Boton.DERECHA
    Key.X -> Boton.A
    Key.Z -> Boton.B
    Key.S -> Boton.X
    Key.A -> Boton.Y
    Key.Q -> Boton.L
    Key.W -> Boton.R
    Key.Enter -> Boton.START
    Key.ShiftLeft, Key.ShiftRight -> Boton.SELECT
    else -> 0
}

fun main(argumentos: Array<String>) {
    if (argumentos.firstOrNull() == "--relevo") return relevo()
    val computador = Computador()
    val consola = Consola(computador)
    computador.alCerrar = consola::terminar
    val mandos = MandosPC(consola).apply { iniciar() }
    computador.joysticks = { mandos.diagnostico }
    var teclado = 0
    // La primera vez hay que contar cómo se sale de la pantalla completa.
    if (computador.preferencia("completa") == null) {
        consola.aviso = "Para salir de pantalla completa: F11, el botón R del joystick o el ratón en una esquina de arriba"
    }
    application {
        val pantalla = remember { Toolkit.getDefaultToolkit().screenSize }
        val normal = remember { DpSize(minOf(1180, pantalla.width * 9 / 10).dp, minOf(760, pantalla.height * 9 / 10).dp) }
        val estado = rememberWindowState(
            placement = if (computador.completa) WindowPlacement.Fullscreen else WindowPlacement.Floating,
            position = WindowPosition(Alignment.Center), size = normal,
        )
        LaunchedEffect(computador.completa) {
            if (computador.completa) estado.placement = WindowPlacement.Fullscreen
            else if (estado.placement == WindowPlacement.Fullscreen) estado.placement = WindowPlacement.Floating
        }
        fun cerrar() { consola.terminar(); exitApplication() }
        Window(
            onCloseRequest = ::cerrar,
            title = "Arcadelia",
            state = estado,
            // La barra de título la dibuja Arcadelia; los bordes siguen sirviendo para agrandar.
            undecorated = true,
            onPreviewKeyEvent = { e ->
                val baja = e.type == KeyEventType.KeyDown
                val b = boton(e.key)
                when {
                    b != 0 -> {
                        teclado = if (baja) teclado or b else teclado and b.inv()
                        consola.teclado(teclado)
                        true
                    }
                    e.key == Key.Escape -> { if (baja) consola.atras(); true }
                    e.key == Key.F11 -> { if (baja) computador.pantallaCompleta(); true }
                    else -> false
                }
            },
        ) {
            LaunchedEffect(Unit) {
                window.iconImages = iconos()
                window.minimumSize = java.awt.Dimension(640, 480)
                window.addWindowFocusListener(object : WindowFocusListener {
                    override fun windowGainedFocus(e: WindowEvent) { mandos.alFrente = true }
                    override fun windowLostFocus(e: WindowEvent) {
                        mandos.alFrente = false
                        teclado = 0
                        consola.teclado(0)
                    }
                })
                mandos.alFrente = window.isFocused
                // Al volver de una actualización se abre sola: que quede lista para el joystick.
                window.toFront()
            }
            // Fuera de pantalla completa queda una ventana mediana y centrada. Se pone cuando el
            // sistema ya terminó de restaurarla: si no, a veces quedaba del tamaño de la pantalla.
            LaunchedEffect(computador.completa) {
                if (computador.completa) return@LaunchedEffect
                delay(250)
                window.bounds = ventanaCentrada(window.graphicsConfiguration)
            }
            val maximizada = estado.placement == WindowPlacement.Maximized
            fun maximizar() {
                if (computador.completa) return
                // Sin barra del sistema, al maximizar taparía la barra de tareas.
                if (!maximizada) window.maximizedBounds = areaLibre(window.graphicsConfiguration)
                estado.placement = if (maximizada) WindowPlacement.Floating else WindowPlacement.Maximized
            }
            val barra: @Composable () -> Unit = {
                BarraTitulo(computador.completa, maximizada, { estado.isMinimized = true }, computador::pantallaCompleta, ::maximizar, ::cerrar)
            }
            var arriba by remember { mutableStateOf(false) }
            var esquina by remember { mutableStateOf(false) }
            var derecha by remember { mutableStateOf(true) }
            // La posición del ratón se consulta en vez de esperar los avisos de movimiento, que en
            // pantalla completa no siempre llegan (en Windows no llegaban).
            LaunchedEffect(computador.completa) {
                arriba = false
                esquina = false
                var antes: java.awt.Point? = null
                while (computador.completa) {
                    delay(80)
                    val p = MouseInfo.getPointerInfo()?.location ?: continue
                    SwingUtilities.convertPointFromScreen(p, window.contentPane)
                    if (p == antes) continue
                    antes = p
                    // Las medidas de AWT ya vienen sin la escala de la pantalla: son como dp.
                    val dentro = window.isFocused && window.contentPane.contains(p)
                    if (arriba && (!dentro || p.y > ALTO_BARRA.value)) arriba = false
                    if (arriba) continue
                    esquina = dentro && p.y < 130 && (p.x < 280 || p.x > window.contentPane.width - 280)
                    if (esquina) derecha = p.x > window.contentPane.width / 2
                    else if (dentro && p.y < 6) arriba = true
                }
            }
            Column(Modifier.fillMaxSize()) {
                if (!computador.completa) WindowDraggableArea { barra() }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Aplicacion(consola, computador)
                    androidx.compose.animation.AnimatedVisibility(
                        computador.completa && arriba, enter = slideInVertically { -it }, exit = slideOutVertically { -it },
                    ) { barra() }
                    // Debajo de los botones de la app, para no tapar Opciones ni el menú del juego.
                    androidx.compose.animation.AnimatedVisibility(
                        computador.completa && esquina,
                        Modifier.align(if (derecha) Alignment.TopEnd else Alignment.TopStart).padding(top = 72.dp, start = 14.dp, end = 14.dp),
                        enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut(),
                    ) { BotonSalirCompleta(Modifier, computador::pantallaCompleta) }
                }
            }
        }
    }
}

/** Unos tres cuartos del espacio libre de esta pantalla, al centro. */
private fun ventanaCentrada(g: GraphicsConfiguration): Rectangle {
    val libre = areaLibre(g)
    val ancho = (libre.width * 0.72).toInt().coerceIn(640, 1100)
    val alto = (libre.height * 0.76).toInt().coerceIn(480, 720)
    return Rectangle(
        g.bounds.x + libre.x + (libre.width - ancho) / 2, g.bounds.y + libre.y + (libre.height - alto) / 2, ancho, alto,
    )
}

/** La pantalla donde está la ventana, sin la barra de tareas. */
private fun areaLibre(g: GraphicsConfiguration): Rectangle {
    val total = g.bounds
    val m = Toolkit.getDefaultToolkit().getScreenInsets(g)
    return Rectangle(m.left, m.top, total.width - m.left - m.right, total.height - m.top - m.bottom)
}
