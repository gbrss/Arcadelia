package cl.kadmiel.arcadelia.red

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * El cambio de versión en Windows y Linux.
 *
 * Un programa abierto no puede reemplazarse a sí mismo, así que lo hace la versión nueva:
 * se descomprime aparte, se abre desde ahí para confirmar que funciona en este equipo,
 * espera a que la anterior se cierre y ocupa su lugar. Si algo falla, deja la que estaba.
 */
object Relevo {
    /** Archivos de la carpeta de actualización con los que se hablan las dos versiones. */
    const val ENCARGO = "relevo.properties"
    const val LISTO = "listo"
    const val FALLO = "fallo.txt"

    private val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")

    /** La carpeta "Arcadelia" donde está instalada, a partir de sus recursos (app/resources o lib/app/resources). */
    fun raiz(recursos: File): File? {
        val app = recursos.absoluteFile.parentFile ?: return null
        val r = (if (windows) app.parentFile else app.parentFile?.parentFile) ?: return null
        return r.takeIf { lanzador(it).isFile }
    }

    fun lanzador(raiz: File) = File(raiz, if (windows) "Arcadelia.exe" else "bin/Arcadelia")

    fun sePuedeEscribir(raiz: File): Boolean = try {
        Files.delete(Files.createTempFile(raiz.toPath(), ".prueba", null)); true
    } catch (e: IOException) { false }

    /** Descomprime el paquete en `destino` y devuelve la carpeta de la versión nueva. */
    fun desempacar(paquete: File, destino: File): File {
        if (!Versiones.borrar(destino)) throw FalloVersion("No se pudo preparar la carpeta de actualización")
        destino.mkdirs()
        if (destino.usableSpace in 1 until paquete.length() * 3) throw FalloVersion("No queda espacio para actualizar")
        if (paquete.name.endsWith(".zip")) unzip(paquete, destino)
        else {
            // "tar" conserva permisos y enlaces, y está en todo Linux.
            val t = ProcessBuilder("tar", "xzf", paquete.path, "-C", destino.path).redirectErrorStream(true).start()
            t.inputStream.use { it.readBytes() }
            if (t.waitFor() != 0) throw FalloVersion("No se pudo descomprimir la versión nueva")
        }
        val nueva = File(destino, "Arcadelia")
        if (!lanzador(nueva).isFile) throw FalloVersion("La versión nueva está incompleta")
        return nueva
    }

    private fun unzip(paquete: File, destino: File) {
        val base = destino.canonicalPath + File.separator
        ZipInputStream(paquete.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val f = File(destino, e.name.replace('\\', '/'))
                if (!f.canonicalPath.startsWith(base)) throw FalloVersion("La versión nueva no es válida")
                if (e.isDirectory) f.mkdirs()
                else { f.parentFile.mkdirs(); f.outputStream().use { z.copyTo(it) } }
            }
        }
    }

    /**
     * Pone `nueva` en el lugar de `raiz`. Primero copia todo al lado, que es lo lento, y
     * después solo cambia nombres. No toca otros archivos que haya en esa carpeta.
     */
    fun reemplazar(nueva: File, raiz: File, insistir: Long = 30_000, mover: (Path, Path) -> Unit = ::renombrar) {
        val llegada = File(raiz, ".nueva")
        val salida = File(raiz, ".anterior")
        if (!Versiones.borrar(llegada) || !Versiones.borrar(salida)) throw FalloVersion("La carpeta de Arcadelia está en uso")
        try {
            copiar(nueva.toPath(), llegada.toPath())
        } catch (e: IOException) {
            Versiones.borrar(llegada, 1)
            throw FalloVersion("No se pudo copiar la versión nueva", e)
        }
        salida.mkdirs()
        val fin = System.currentTimeMillis() + insistir
        fun insistente(de: File, a: File) {
            while (true) {
                try { mover(de.toPath(), a.toPath()); return }
                catch (e: IOException) { if (System.currentTimeMillis() > fin) throw e; Thread.sleep(300) }
            }
        }
        val nombres = llegada.list().orEmpty().sorted()
        val fuera = mutableListOf<String>()
        val dentro = mutableListOf<String>()
        try {
            for (n in nombres) if (File(raiz, n).exists()) { insistente(File(raiz, n), File(salida, n)); fuera += n }
            for (n in nombres) { insistente(File(llegada, n), File(raiz, n)); dentro += n }
        } catch (e: IOException) {
            // Vuelta atrás: todo como estaba.
            dentro.forEach { Versiones.borrar(File(raiz, it), 4) }
            fuera.forEach { n -> repeat(20) { if (File(salida, n).exists()) runCatching { renombrar(File(salida, n).toPath(), File(raiz, n).toPath()) }.onFailure { Thread.sleep(250) } } }
            Versiones.borrar(llegada, 1)
            if (salida.list().isNullOrEmpty()) salida.delete()
            throw FalloVersion("Otro programa está usando la carpeta de Arcadelia. Ciérralo e inténtalo otra vez", e)
        }
        Versiones.borrar(llegada, 1)
    }

    /** La versión anterior queda guardada hasta que la nueva abre: recién ahí se borra. */
    fun limpiar(raiz: File) {
        for (n in listOf(".anterior", ".nueva")) File(raiz, n).let { if (it.exists()) Versiones.borrar(it) }
    }

    /** Abre un ejecutable de Arcadelia como si lo hubiera abierto la persona. */
    fun abrir(lanzador: File, vararg argumentos: String): Process =
        ProcessBuilder(listOf(lanzador.path) + argumentos).apply {
            // Lo que el lanzador le deja a su propio proceso confunde a otro lanzador.
            environment().keys.removeAll { it.startsWith("_JPACKAGE") || it == "LD_LIBRARY_PATH" }
            directory(File(System.getProperty("user.home")))
            redirectOutput(ProcessBuilder.Redirect.DISCARD)
            redirectError(ProcessBuilder.Redirect.DISCARD)
        }.start()

    /** Espera a que la versión nueva avise que abrió bien. Si no lo hace, la cierra. */
    fun esperarListo(proceso: Process, listo: File, segundos: Long): Boolean {
        val fin = System.nanoTime() + TimeUnit.SECONDS.toNanos(segundos)
        while (System.nanoTime() < fin) {
            if (listo.exists()) return true
            if (!proceso.isAlive && !listo.exists()) return false
            Thread.sleep(100)
        }
        proceso.descendants().forEach { it.destroyForcibly() }
        proceso.destroyForcibly()
        return false
    }

    private fun renombrar(de: Path, a: Path) { Files.move(de, a, StandardCopyOption.ATOMIC_MOVE) }

    private fun copiar(de: Path, a: Path) {
        Files.walkFileTree(de, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(d: Path, at: BasicFileAttributes): FileVisitResult {
                Files.createDirectories(a.resolve(de.relativize(d))); return FileVisitResult.CONTINUE
            }
            override fun visitFile(f: Path, at: BasicFileAttributes): FileVisitResult {
                Files.copy(f, a.resolve(de.relativize(f)), StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS)
                return FileVisitResult.CONTINUE
            }
        })
    }
}
