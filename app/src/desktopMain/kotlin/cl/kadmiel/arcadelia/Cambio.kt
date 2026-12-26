package cl.kadmiel.arcadelia

import cl.kadmiel.arcadelia.red.FalloVersion
import cl.kadmiel.arcadelia.red.Relevo
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.Font
import java.io.File
import java.util.Properties
import java.util.concurrent.TimeUnit
import javax.swing.BorderFactory
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JProgressBar
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

/**
 * La versión nueva, abierta desde la carpeta de actualización, ocupa el lugar de la anterior.
 * Si algo falla, vuelve a abrir la que estaba, que muestra el motivo.
 */
internal fun relevo() {
    val carpeta = File(base, "version")
    val encargo = Properties().apply { File(carpeta, Relevo.ENCARGO).reader().use(::load) }
    val raiz = File(encargo.getProperty("raiz"))
    val anterior = ProcessHandle.of(encargo.getProperty("proceso").toLong())

    // Que el motor cargue es la prueba de que esta versión sirve en este equipo.
    MotorNativo.pausar(true)
    val ventana = runCatching { ventanaDeCambio() }.getOrNull()
    File(carpeta, Relevo.LISTO).writeText("listo")
    anterior.ifPresent { runCatching { it.onExit().get(30, TimeUnit.SECONDS) } }

    try {
        Relevo.reemplazar(File(carpeta, "nueva/Arcadelia"), raiz)
    } catch (e: Exception) {
        File(carpeta, Relevo.FALLO).writeText((e as? FalloVersion)?.message ?: "No se pudo actualizar. Sigues con la versión de antes")
    }
    Relevo.abrir(Relevo.lanzador(raiz))
    Thread.sleep(1500)  // la ventana queda hasta que asoma la otra
    ventana?.dispose()
    exitProcess(0)
}

private fun ventanaDeCambio(): JFrame {
    lateinit var v: JFrame
    SwingUtilities.invokeAndWait {
        v = JFrame("Arcadelia").apply {
            isUndecorated = true
            iconImages = iconos()
            defaultCloseOperation = JFrame.DO_NOTHING_ON_CLOSE
            contentPane = JPanel(BorderLayout(0, 18)).apply {
                background = Color(0x0D1B3A)
                border = BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Color(0xFFB35C), 2), BorderFactory.createEmptyBorder(28, 36, 28, 36),
                )
                add(JLabel("Actualizando Arcadelia…", SwingConstants.CENTER).apply {
                    foreground = Color(0xFFF7E6)
                    font = Font(Font.SANS_SERIF, Font.BOLD, 20)
                }, BorderLayout.CENTER)
                add(JProgressBar().apply {
                    isIndeterminate = true
                    isBorderPainted = false
                    background = Color(0x17285A)
                    foreground = Color(0xFF6B61)
                    preferredSize = Dimension(320, 8)
                }, BorderLayout.SOUTH)
            }
            pack()
            setLocationRelativeTo(null)
            isVisible = true
        }
    }
    return v
}
