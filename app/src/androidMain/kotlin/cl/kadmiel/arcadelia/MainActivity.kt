package cl.kadmiel.arcadelia

import android.app.UiModeManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.hardware.input.InputManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import cl.kadmiel.arcadelia.red.FalloVersion
import cl.kadmiel.arcadelia.red.conexionSegura
import java.io.File
import androidx.compose.ui.graphics.ImageBitmap
import java.io.InputStream
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.OpenableColumns

class MainActivity : ComponentActivity(), Plataforma {
    private lateinit var consola: Consola
    private val mandos = MandosFisicos { m -> consola.apretado(m.id, m.botones, m.crudo, m.nombre, m.modelo, m.juega) }

    private var alElegir: ((List<Pair<String, () -> InputStream>>) -> Unit)? = null
    private val selector = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { elegidos ->
        val recibir = alElegir ?: return@registerForActivityResult
        alElegir = null
        if (elegidos.isNotEmpty()) recibir(elegidos.map { u -> nombreDe(u) to { contentResolver.openInputStream(u)!! } })
    }
    private var candado: WifiManager.MulticastLock? = null

    override val motor: Motor get() = MotorNativo
    override val carpeta by lazy { File(filesDir, "partidas").apply { mkdirs() } }
    override val esPantalla by lazy {
        (getSystemService(UI_MODE_SERVICE) as UiModeManager).currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
    override val puedeSerControl get() = !esPantalla
    override val nombreEquipo: String by lazy {
        Settings.Global.getString(contentResolver, "device_name")?.takeIf { it.isNotBlank() } ?: Build.MODEL
    }

    private val escuchaMandos = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) { consola.conMando = mandos.hayConectado() }
        override fun onInputDeviceChanged(id: Int) {}
        override fun onInputDeviceRemoved(id: Int) {
            mandos.olvidar(id)
            consola.conMando = mandos.hayConectado()
            consola.desconectado(id)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consola = Consola(this)
        consola.conMando = mandos.hayConectado()
        (getSystemService(INPUT_SERVICE) as InputManager).registerInputDeviceListener(escuchaMandos, null)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (!consola.atras()) finish() }
        })
        setContent { Aplicacion(consola, this) }
        abrirEnlace(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        abrirEnlace(intent)
    }

    /** El botón "Abrir en la app" de la página de control: arcadelia://sala?h=…&p=…&c=… */
    private fun abrirEnlace(i: Intent?) {
        val u = i?.data ?: return
        if (u.scheme != "arcadelia" || u.host != "sala" || consola.juego != null) return
        val h = u.getQueryParameter("h") ?: return
        val p = u.getQueryParameter("p")?.toIntOrNull() ?: return
        val c = u.getQueryParameter("c")?.takeIf { it.matches(Regex("\\d{4}")) } ?: return
        // Solo direcciones de la red local: el enlace puede venir de cualquier parte.
        if (!h.matches(Regex("(10|192\\.168|172\\.(1[6-9]|2\\d|3[01])|100\\.(6[4-9]|[7-9]\\d|1[01]\\d|12[0-7]))(\\.\\d{1,3}){2,3}"))) return
        consola.conectar(h, p, c)
    }

    override fun onDestroy() {
        (getSystemService(INPUT_SERVICE) as InputManager).unregisterInputDeviceListener(escuchaMandos)
        consola.terminar()
        redVisible(false)
        super.onDestroy()
    }

    override fun onStop() {
        super.onStop()
        consola.alOcultar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        inmersivo(consola.juego != null || consola.control?.estado is cl.kadmiel.arcadelia.red.Control.Estado.Dentro)
        if (!hasFocus) { mandos.soltarTodo(); consola.soltarJoysticks(); consola.tocado(0) }
    }

    override fun inmersivo(activo: Boolean) {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (activo) c.hide(WindowInsetsCompat.Type.systemBars()) else c.show(WindowInsetsCompat.Type.systemBars())
        // Una TV que muestra el QR tampoco debe apagarse.
        if (activo || esPantalla) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun archivoDelJuego(id: String): String {
        val rom = File(filesDir, "juegos/$id.nes")
        rom.parentFile?.mkdirs()
        assets.open("juegos/$id.nes").use { e -> rom.outputStream().use { e.copyTo(it) } }
        return rom.path
    }

    // En la memoria compartida de la app, para poder copiar juegos con un explorador de archivos o por USB.
    override val carpetaJuegos by lazy { (getExternalFilesDir("juegos") ?: File(filesDir, "mis-juegos")).apply { mkdirs() } }

    override fun elegirJuegos(recibir: (List<Pair<String, () -> InputStream>>) -> Unit): Boolean {
        alElegir = recibir
        // Android no conoce el tipo de las ROMs: se muestran todos los archivos.
        return try { selector.launch(arrayOf("*/*")); true } catch (e: ActivityNotFoundException) { false }
    }

    private fun nombreDe(u: Uri): String =
        contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: u.lastPathSegment.orEmpty()

    override fun preferencia(clave: String): String? = getSharedPreferences("arcadelia", MODE_PRIVATE).getString(clave, null)
    override fun recordar(clave: String, valor: String) {
        getSharedPreferences("arcadelia", MODE_PRIVATE).edit().putString(clave, valor).apply()
    }
    override fun enPrincipal(accion: () -> Unit) = runOnUiThread(accion)
    override fun vibrar() { window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }

    override fun nombreEntrada(codigo: Int) = mandos.nombreEntrada(codigo)
    override fun diagnostico() = "Arcadelia $version\nAndroid ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}\n" + mandos.diagnostico()
    override fun copiar(texto: String) =
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Arcadelia", texto))

    // ---- Versión nueva ----

    override val version: String by lazy { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
    override val fuente: String by lazy {
        packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA).metaData?.getString("fuente").orEmpty()
    }
    override val sistema get() = "Android"
    override val carpetaComplementos by lazy { File(filesDir, "complementos").apply { mkdirs() } }
    override val claveComplemento get() =
        "Android-" + (if (android.os.Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS).first()
    override val nivel get() = Build.VERSION.SDK_INT
    override val ayudaInstalar get() =
        if (nivel >= 26) "Descarga lista. Confirma la instalación cuando Android lo pida; la primera vez hay que permitir instalar desde Arcadelia."
        else "Descarga lista. Confirma la instalación. Si Android la bloquea, activa «Orígenes desconocidos» en Seguridad, vuelve aquí y toca Instalar."
    override fun conexion() =
        if (nivel < 29) conexionSegura(assets.open("certificados.pem").bufferedReader().use { it.readText() }) else null
    override val carpetaVersion by lazy { File(cacheDir, "version") }

    /** Abre el instalador de Android, que comprueba la firma y pide confirmar. */
    override fun instalar(paquete: File) {
        val uri = if (nivel >= 24) FileProvider.getUriForFile(this, "$packageName.archivos", paquete) else {
            // El instalador de Android 6 solo abre archivos sueltos, y tiene que poder leerlos.
            paquete.parentFile?.setExecutable(true, false)
            paquete.setReadable(true, false)
            Uri.fromFile(paquete)
        }
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(i) }
        catch (e: ActivityNotFoundException) { throw FalloVersion("Este equipo no permite instalar apps desde Arcadelia", e) }
    }

    override fun redVisible(activa: Boolean) {
        if (activa && candado == null) {
            val wifi = applicationContext.getSystemService(WIFI_SERVICE) as? WifiManager ?: return
            candado = wifi.createMulticastLock("arcadelia").apply { setReferenceCounted(false); acquire() }
        } else if (!activa) {
            candado?.release()
            candado = null
        }
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK || !mandos.esDeMando(e.source)) return super.dispatchKeyEvent(e)
        if (!esPantalla) consola.conMando = true
        return mandos.tecla(e) || super.dispatchKeyEvent(e)
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (mandos.movimiento(e)) { consola.conMando = true; return true }
        return super.dispatchGenericMotionEvent(e)
    }

    /** El juego: se redibuja en cada refresco de la pantalla en que haya un cuadro nuevo. */
    @Composable
    override fun Imagen(modifier: Modifier, graficos: Graficos) {
        var cuadro by remember { mutableIntStateOf(0) }
        val factor = graficos.calidad.factor
        val lienzo = remember(factor) { Lienzo() }
        LaunchedEffect(factor) {
            while (true) withFrameNanos { if (lienzo.poner(MotorNativo.cuadro(factor))) cuadro++ }
        }
        Canvas(modifier) {
            cuadro  // leerlo aquí hace que solo se redibuje esta capa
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
    private var mapa: Bitmap? = null
    var imagen: ImageBitmap? = null
        private set

    fun poner(medida: Int): Boolean {
        if (medida == 0) return false
        val ancho = medida ushr 16
        val alto = medida and 0xffff
        if (mapa?.width != ancho || mapa?.height != alto) {
            mapa = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
            imagen = mapa!!.asImageBitmap()
        }
        return MotorNativo.copiar(mapa!!)
    }
}
