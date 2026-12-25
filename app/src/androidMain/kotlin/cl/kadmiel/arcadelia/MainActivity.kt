package cl.kadmiel.arcadelia

import android.graphics.Bitmap
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.io.File

class MainActivity : ComponentActivity() {
    private var juego by mutableStateOf<Juego?>(null)
    private var menu by mutableStateOf(false)
    private var elegida by mutableIntStateOf(0)
    private var aviso by mutableStateOf<String?>(null)
    private var conMando by mutableStateOf(false)
    private var vibrar by mutableStateOf(true)
    private var partidasCambiaron by mutableIntStateOf(0)
    private var aspecto by mutableFloatStateOf(1.22f)
    private var tactil = 0
    private val mandos = MandosFisicos { enviarBotones() }

    // La NES dibuja 256 x 240; las 8 líneas de arriba y de abajo quedaban fuera de la pantalla.
    private val mapa = Bitmap.createBitmap(256, 240, Bitmap.Config.ARGB_8888)

    private val carpeta by lazy { File(filesDir, "partidas").apply { mkdirs() } }
    private fun automatica(j: Juego) = File(carpeta, "${j.id}.auto")
    private fun manual(j: Juego) = File(carpeta, "${j.id}.estado")

    private val escuchaMandos = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) { conMando = mandos.hayConectado() }
        override fun onInputDeviceChanged(id: Int) {}
        override fun onInputDeviceRemoved(id: Int) {
            mandos.olvidar(id)
            conMando = mandos.hayConectado()
            if (juego != null && !conMando) abrirMenu()  // se soltó el joystick: pausa
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vibrar = getPreferences(MODE_PRIVATE).getBoolean("vibrar", true)
        conMando = mandos.hayConectado()
        (getSystemService(INPUT_SERVICE) as InputManager).registerInputDeviceListener(escuchaMandos, null)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    juego == null -> finish()
                    menu -> cerrarMenu()
                    else -> abrirMenu()
                }
            }
        })
        setContent {
            val actual = juego
            if (actual == null) {
                Inicio(hayPartida = { partidasCambiaron >= 0 && automatica(it).exists() }, jugar = ::jugar)
            } else {
                LaunchedEffect(aviso) { if (aviso != null) { delay(1800); aviso = null } }
                Partida(
                    actual, aspecto, conMando, menu, opciones(actual), elegida, aviso,
                    abrirMenu = ::abrirMenu,
                    tocar = { conMando = false },
                    alCambiar = ::tocado,
                    imagen = { Pantalla(it) },
                )
            }
        }
    }

    override fun onDestroy() {
        (getSystemService(INPUT_SERVICE) as InputManager).unregisterInputDeviceListener(escuchaMandos)
        if (juego != null) Motor.cerrar()
        super.onDestroy()
    }

    override fun onStop() {
        super.onStop()
        val j = juego ?: return
        abrirMenu()  // al volver queda en pausa
        Motor.guardar(automatica(j).path)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        barras(juego != null)
        if (!hasFocus) { mandos.soltarTodo(); tocado(0) }
    }

    private fun barras(enPartida: Boolean) {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (enPartida) {
            c.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            c.show(WindowInsetsCompat.Type.systemBars())
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun jugar(j: Juego, continuar: Boolean) {
        val rom = File(filesDir, "juegos/${j.id}.nes")
        rom.parentFile?.mkdirs()
        assets.open("juegos/${j.id}.nes").use { e -> rom.outputStream().use { e.copyTo(it) } }
        mapa.eraseColor(android.graphics.Color.BLACK)
        if (!Motor.abrir("libfceumm.so", rom.path, carpeta.path)) {
            android.widget.Toast.makeText(this, "No se pudo abrir el juego", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        if (continuar) Motor.cargar(automatica(j).path)
        juego = j
        menu = false
        tactil = 0
        barras(true)
    }

    private fun salir() {
        val j = juego ?: return
        Motor.guardar(automatica(j).path)
        Motor.cerrar()
        juego = null
        menu = false
        partidasCambiaron++
        barras(false)
    }

    private fun abrirMenu() {
        if (juego == null || menu) return
        menu = true
        elegida = 0
        Motor.pausar(true)
    }

    private fun cerrarMenu() {
        menu = false
        mandos.soltarTodo()
        tocado(0)
        Motor.pausar(false)
    }

    private fun opciones(j: Juego) = listOf(
        OpcionMenu("Seguir jugando") { cerrarMenu() },
        OpcionMenu("Guardar partida") {
            aviso = if (Motor.guardar(manual(j).path)) "Partida guardada" else "No se pudo guardar"
            partidasCambiaron++
            cerrarMenu()
        },
        OpcionMenu("Cargar partida", activa = partidasCambiaron >= 0 && manual(j).exists()) {
            aviso = if (Motor.cargar(manual(j).path)) "Partida cargada" else "No se pudo cargar"
            cerrarMenu()
        },
        OpcionMenu("Reiniciar juego") { Motor.reiniciar(); cerrarMenu() },
        OpcionMenu(if (vibrar) "Vibración: sí" else "Vibración: no") {
            vibrar = !vibrar
            getPreferences(MODE_PRIVATE).edit().putBoolean("vibrar", vibrar).apply()
        },
        OpcionMenu("Salir al inicio") { salir() },
    )

    private fun tocado(mascara: Int) {
        if (vibrar && mascara and tactil.inv() != 0) window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        tactil = mascara
        enviarBotones()
    }

    private fun enviarBotones() {
        if (juego == null || menu) return
        Motor.botones(0, tactil or mandos.mascara(0))
        Motor.botones(1, mandos.mascara(1))
    }

    private fun moverEnMenu(paso: Int) {
        val o = opciones(juego ?: return)
        var i = elegida
        do { i = (i + paso + o.size) % o.size } while (!o[i].activa)
        elegida = i
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val j = juego
        if (j == null || e.keyCode == KeyEvent.KEYCODE_BACK || !mandos.esDeMando(e.source)) return super.dispatchKeyEvent(e)
        conMando = true
        val baja = e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0
        if (e.keyCode == KeyEvent.KEYCODE_BUTTON_MODE || e.keyCode == KeyEvent.KEYCODE_BUTTON_THUMBL) {
            if (baja) { if (menu) cerrarMenu() else abrirMenu() }
            return true
        }
        if (menu) {
            if (baja) when (e.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> moverEnMenu(-1)
                KeyEvent.KEYCODE_DPAD_DOWN -> moverEnMenu(1)
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> opciones(j)[elegida].accion()
                KeyEvent.KEYCODE_BUTTON_B -> cerrarMenu()
            }
            return true
        }
        val usado = mandos.tecla(e)
        // Start y Select juntos abren el menú en joysticks sin botón de inicio.
        if (usado && mandos.mascara(0) and (Boton.START or Boton.SELECT) == Boton.START or Boton.SELECT) abrirMenu()
        return usado || super.dispatchKeyEvent(e)
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (juego != null && !menu && mandos.movimiento(e)) { conMando = true; return true }
        return super.dispatchGenericMotionEvent(e)
    }

    /** El juego: se redibuja en cada refresco de la pantalla en que haya un cuadro nuevo. */
    @Composable
    private fun Pantalla(modifier: Modifier) {
        var cuadro by remember { mutableIntStateOf(0) }
        val imagen = remember { mapa.asImageBitmap() }
        LaunchedEffect(Unit) {
            while (true) withFrameNanos { if (Motor.imagen(mapa)) cuadro++ }
        }
        Canvas(modifier) {
            cuadro  // leerlo aquí hace que solo se redibuje esta capa
            drawImage(
                imagen, IntOffset(0, 8), IntSize(256, 224), IntOffset.Zero,
                IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None,
            )
        }
    }
}
