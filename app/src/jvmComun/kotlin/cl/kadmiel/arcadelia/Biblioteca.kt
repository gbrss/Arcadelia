package cl.kadmiel.arcadelia

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Los juegos que agrega la persona: archivos sueltos en una carpeta de Arcadelia. */
object Biblioteca {
    /** El cartucho más grande de estas consolas mide 32 MB. */
    private const val TOPE = 64L shl 20

    fun listar(carpeta: File): List<File> = carpeta.listFiles().orEmpty()
        .filter { it.isFile && Sistema.de(it.name) != null }
        .sortedBy { titulo(it.name).lowercase() }

    /** El nombre del archivo sin extensión ni las etiquetas de región o versión. */
    fun titulo(archivo: String): String {
        val base = archivo.substringBeforeLast('.')
        return base.replace(Regex("""\s*[(\[][^)\]]*[)\]]"""), "").replace('_', ' ').trim().ifEmpty { base }
    }

    /**
     * Copia un juego a la carpeta; de un .zip saca los juegos que traiga.
     * Devuelve los archivos que quedaron, ninguno si no había nada que se pueda abrir.
     */
    fun agregar(carpeta: File, nombre: String, contenido: InputStream): List<File> {
        carpeta.mkdirs()
        if (!nombre.endsWith(".zip", ignoreCase = true)) {
            return if (Sistema.de(nombre) == null) emptyList() else listOf(copiar(carpeta, nombre, contenido))
        }
        val puestos = mutableListOf<File>()
        ZipInputStream(contenido).use { zip ->
            while (puestos.size < 200) {
                val e = zip.nextEntry ?: break
                if (!e.isDirectory && Sistema.de(e.name) != null) puestos.add(copiar(carpeta, e.name, zip))
            }
        }
        return puestos
    }

    private fun copiar(carpeta: File, nombre: String, contenido: InputStream): File {
        // Solo el nombre: nada de rutas, ni caracteres que Windows no acepta.
        val limpio = nombre.substringAfterLast('/').substringAfterLast('\\')
            .map { if (it.isISOControl() || it in "<>:\"|?*") '_' else it }.joinToString("").trimStart('.')
        val extension = limpio.substringAfterLast('.')
        val destino = File(carpeta, limpio.substringBeforeLast('.').take(80).trim().ifEmpty { "juego" } + "." + extension.lowercase())
        val parcial = File(carpeta, destino.name + ".parcial")
        try {
            parcial.outputStream().use { salida ->
                val trozo = ByteArray(1 shl 16)
                var total = 0L
                while (true) {
                    val n = contenido.read(trozo)
                    if (n < 0) break
                    total += n
                    if (total > TOPE) throw IOException("El archivo es demasiado grande")
                    salida.write(trozo, 0, n)
                }
            }
            destino.delete()
            if (!parcial.renameTo(destino)) throw IOException("No se pudo guardar el juego")
        } finally {
            parcial.delete()
        }
        return destino
    }

    fun juego(archivo: File): Juego {
        val s = Sistema.de(archivo.name)!!
        return Juego(
            "propio-${archivo.name}", titulo(archivo.name), "", "", "", "",
            imagen = null, sistema = s, archivo = archivo.path,
        )
    }
}
