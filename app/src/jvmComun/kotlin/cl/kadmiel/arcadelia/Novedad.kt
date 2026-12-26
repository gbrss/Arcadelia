package cl.kadmiel.arcadelia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cl.kadmiel.arcadelia.red.FalloVersion
import cl.kadmiel.arcadelia.red.Publicada
import cl.kadmiel.arcadelia.red.Versiones
import cl.kadmiel.arcadelia.red.compararVersiones
import java.io.File
import java.util.concurrent.Executors

/**
 * La actualización de la app, de principio a fin: busca, descarga, comprueba e instala.
 * El estado se lee y se cambia en el hilo principal; el trabajo va en uno aparte.
 */
class Novedad(
    private val p: Plataforma,
    private val alAparecer: () -> Unit,
    private val avisar: (String) -> Unit,
    /** La persona la buscó: hay que ponerle delante el botón para instalarla. */
    private val mostrar: () -> Unit,
    /** En el inicio: ni jugando ni como control de otra pantalla. */
    private val libre: () -> Boolean,
) {
    enum class Paso { ESPERA, BAJANDO, LISTA, INSTALANDO }

    var nueva by mutableStateOf<Publicada?>(null)
        private set
    var paso by mutableStateOf(Paso.ESPERA)
        private set
    var avance by mutableStateOf(0f)
        private set
    var fallo by mutableStateOf<String?>(null)
        private set
    var buscando by mutableStateOf(false)
        private set

    /** Falso al ejecutar desde el código fuente: ahí no hay nada que actualizar. */
    val disponible = p.version.isNotEmpty() && p.fuente.isNotEmpty()

    private val versiones = Versiones(p.fuente, p.sistema, p.carpetaVersion, p.nivel, p::conexion)
    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "version").apply { isDaemon = true } }
    private var paquete: File? = null
    private var revisada = 0L

    fun iniciar() {
        if (!disponible) return
        val antes = p.preferencia("version")
        if (antes != p.version) p.recordar("version", p.version)
        if (antes != null && compararVersiones(antes, p.version) < 0) avisar("Arcadelia se actualizó a ${p.version}")
        hilo.execute {
            val motivo = p.resultadoAnterior()
            versiones.limpiar(p.version)
            if (motivo != null) p.enPrincipal { avisar(motivo) }
        }
        buscar()
    }

    /** Vuelve a mirar cada varias horas, por si la app queda abierta (una TV, por ejemplo). */
    fun revisar() { if (System.currentTimeMillis() - revisada > 6 * 3600_000L) buscar() }

    fun buscar(pedido: Boolean = false) {
        if (!disponible || buscando || paso != Paso.ESPERA) return
        buscando = true
        revisada = System.currentTimeMillis()
        hilo.execute {
            val r = runCatching { versiones.buscar(p.version) }
            println("Versión ${p.version}: " + r.fold({ if (it == null) "al día" else "hay una nueva, ${it.version}" }, { "${it.message}" + (it.cause?.let { c -> " [$c]" } ?: "") }))
            System.out.flush()
            p.enPrincipal {
                buscando = false
                r.onSuccess { n ->
                    if (n != null && nueva == null) alAparecer()
                    if (n != null) { nueva = n; fallo = null }
                    if (pedido && n == null) avisar("Tienes la última versión") else if (pedido) mostrar()
                }.onFailure { if (pedido) avisar(it.message ?: "No se pudo buscar") }
            }
        }
    }

    /** El botón de buscar: si ya se encontró una, lleva a ella. */
    fun buscarOMostrar() { if (nueva != null) mostrar() else buscar(pedido = true) }

    /** El botón de la tarjeta: descarga o, si ya está descargada, instala. */
    fun seguir() {
        val n = nueva ?: return
        when (paso) {
            Paso.ESPERA -> bajar(n)
            Paso.LISTA -> instalar()
            else -> {}
        }
    }

    private fun bajar(n: Publicada) {
        paso = Paso.BAJANDO
        avance = 0f
        fallo = null
        hilo.execute {
            var mostrado = -1
            val r = runCatching {
                p.comprobarQueSePuede()
                versiones.bajar(n) { a ->
                    val cien = (a * 100).toInt()
                    if (cien != mostrado) { mostrado = cien; p.enPrincipal { avance = a } }
                }
            }
            p.enPrincipal {
                r.onSuccess {
                    paquete = it
                    paso = Paso.LISTA
                    // En Android el sistema pide confirmar, así que se puede seguir de inmediato.
                    if (p.sistema == "Android" && libre()) instalar()
                }.onFailure { fallar(it) }
            }
        }
    }

    private fun instalar() {
        val f = paquete ?: return
        paso = Paso.INSTALANDO
        fallo = null
        hilo.execute {
            val r = runCatching { p.instalar(f) }
            p.enPrincipal {
                // Si se cancela en el instalador, el botón sigue ahí para otro intento.
                paso = Paso.LISTA
                r.onFailure { fallar(it, Paso.LISTA) }
            }
        }
    }

    private fun fallar(e: Throwable, queda: Paso = Paso.ESPERA) {
        e.printStackTrace()
        paso = queda
        fallo = (e as? FalloVersion)?.message ?: "Algo falló al actualizar. Inténtalo otra vez"
    }
}
