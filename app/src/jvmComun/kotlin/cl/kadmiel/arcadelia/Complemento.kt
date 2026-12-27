package cl.kadmiel.arcadelia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cl.kadmiel.arcadelia.red.FalloVersion
import cl.kadmiel.arcadelia.red.Versiones
import java.io.File
import java.util.concurrent.Executors

/**
 * El núcleo de Neo Geo (FinalBurn Neo). Su licencia prohíbe venderlo, así que no es software
 * libre y no viene dentro de la app: se publica aparte y se descarga cuando la persona lo pide.
 * El estado se lee y se cambia en el hilo principal.
 */
class Complemento(private val p: Plataforma, private val avisar: (String) -> Unit) {
    val archivo = File(p.carpetaComplementos, "fbneo." + if (p.sistema.startsWith("Windows")) "dll" else "so")

    var instalado by mutableStateOf(archivo.isFile)
        private set
    var bajando by mutableStateOf(false)
        private set
    var avance by mutableStateOf(0f)
        private set
    var bytes by mutableStateOf(0L)
        private set
    var fallo by mutableStateOf<String?>(null)
        private set
    var verLicencia by mutableStateOf(false)

    /** Falso al ejecutar desde el código fuente: ahí no hay de dónde descargarlo. */
    val disponible = p.version.isNotEmpty() && p.fuente.isNotEmpty()

    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "complemento").apply { isDaemon = true } }

    fun descargar() {
        if (!disponible || bajando || instalado) return
        bajando = true
        avance = 0f
        fallo = null
        hilo.execute {
            val r = runCatching {
                val versiones = Versiones(p.fuente, p.sistema, File(p.carpetaComplementos, "descarga"), p.nivel, p::conexion)
                val publicado = versiones.complemento("NeoGeo-" + p.claveComplemento)
                p.enPrincipal { bytes = publicado.bytes }
                var mostrado = -1
                val bajado = versiones.bajar(publicado) { a ->
                    val cien = (a * 100).toInt()
                    if (cien != mostrado) { mostrado = cien; p.enPrincipal { avance = a } }
                }
                archivo.delete()
                if (!bajado.renameTo(archivo)) throw FalloVersion("No se pudo guardar el complemento")
                if (!p.motor.sirve(archivo.path)) {
                    archivo.delete()
                    throw FalloVersion("Este equipo no puede cargar el complemento")
                }
            }
            p.enPrincipal {
                bajando = false
                r.onSuccess { instalado = true; avisar("Complemento instalado") }
                    .onFailure {
                        it.printStackTrace()
                        fallo = (it as? FalloVersion)?.message ?: "No se pudo descargar. Inténtalo otra vez"
                    }
            }
        }
    }
}
