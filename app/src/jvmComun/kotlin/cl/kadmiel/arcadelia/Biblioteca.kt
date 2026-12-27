package cl.kadmiel.arcadelia

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipFile

/** Los juegos que agrega la persona: archivos sueltos en una carpeta de Arcadelia. */
object Biblioteca {
    /** El cartucho más grande de estas consolas mide 32 MB. */
    private const val TOPE = 64L shl 20
    /** Los juegos de Neo Geo van enteros en su .zip, y algunos pesan bastante más. */
    private const val TOPE_ZIP = 300L shl 20

    private val BIOS = Sistema.NEOGEO.bios!!
    /** Lo que trae dentro la BIOS de Neo Geo, con los nombres que usa FinalBurn Neo. */
    private val PARTES_BIOS = setOf("000-lo.lo", "sfix.sfix", "sm1.sm1", "sp-s2.sp1", "sp-s.sp1")
    /** Las ROM de un juego de Neo Geo: programa (p1), gráficos (c1), sonido (m1)… */
    private val PARTE_NEOGEO = Regex("""(?i)[-_.]([pcmsv])1[a-z]?(\.[a-z0-9]+)?$""")

    fun listar(carpeta: File): List<File> = carpeta.listFiles().orEmpty()
        .filter { it.isFile && sirve(it) }
        .sortedBy { titulo(it.name).lowercase() }

    private fun sirve(f: File): Boolean {
        val s = Sistema.de(f.name) ?: return false
        return s != Sistema.NEOGEO || (f.name != BIOS && esNeoGeo(nombres(f)))
    }

    /** La BIOS de Neo Geo, si la persona ya la puso. */
    fun bios(carpeta: File): File? = File(carpeta, BIOS).takeIf { it.isFile }

    /** Lo que trae un .zip; nada si está dañado. */
    private fun nombres(f: File): List<String> = try {
        ZipFile(f).use { z -> z.entries().asSequence().filter { !it.isDirectory }.map { it.name }.toList() }
    } catch (e: IOException) { emptyList() }

    private fun esNeoGeo(nombres: List<String>): Boolean {
        val partes = nombres.mapNotNull { PARTE_NEOGEO.find(it)?.groupValues?.get(1)?.lowercase() }.toSet()
        return "c" in partes && partes.size >= 3
    }

    /** El nombre del archivo sin extensión ni las etiquetas de región o versión. */
    fun titulo(archivo: String): String {
        val base = archivo.substringBeforeLast('.')
        return base.replace(Regex("""\s*[(\[][^)\]]*[)\]]"""), "").replace('_', ' ').trim().ifEmpty { base }
    }

    /**
     * Copia un juego a la carpeta. De un .zip saca los juegos que traiga; los de Neo Geo y su
     * BIOS quedan enteros, porque así los lee el núcleo.
     * Devuelve los archivos que quedaron, ninguno si no había nada que se pueda abrir.
     */
    fun agregar(carpeta: File, nombre: String, contenido: InputStream): List<File> {
        carpeta.mkdirs()
        if (nombre.endsWith(".zip", ignoreCase = true)) return agregarZip(carpeta, nombre, contenido)
        return if (Sistema.de(nombre) == null) emptyList() else listOf(copiar(carpeta, limpio(nombre), contenido, TOPE))
    }

    private fun agregarZip(carpeta: File, nombre: String, contenido: InputStream): List<File> {
        // Se deja aparte hasta saber qué es.
        val temporal = copiar(carpeta, "recibido.zip.parcial", contenido, TOPE_ZIP)
        try {
            val dentro = nombres(temporal)
            val cartuchos = dentro.filter { Sistema.de(it).let { s -> s != null && s != Sistema.NEOGEO } }
            val esBios = dentro.any { it.substringAfterLast('/').lowercase() in PARTES_BIOS } && !esNeoGeo(dentro)
            return when {
                cartuchos.isNotEmpty() -> ZipFile(temporal).use { zip ->
                    cartuchos.take(200).map { n -> zip.getInputStream(zip.getEntry(n)).use { copiar(carpeta, limpio(n), it, TOPE) } }
                }
                esBios -> listOf(poner(temporal, File(carpeta, BIOS)))
                // El núcleo reconoce el juego por el nombre: sin el « (1)» que agregan las descargas.
                esNeoGeo(dentro) -> limpio(nombre).substringBeforeLast('.').replace(Regex("""\s*\(\d+\)$"""), "")
                    .lowercase().let { listOf(poner(temporal, File(carpeta, "$it.zip"))) }
                else -> emptyList()
            }
        } finally {
            temporal.delete()
        }
    }

    /** Solo el nombre: nada de rutas, ni caracteres que Windows no acepta. */
    private fun limpio(nombre: String): String {
        val n = nombre.substringAfterLast('/').substringAfterLast('\\')
            .map { if (it.isISOControl() || it in "<>:\"|?*") '_' else it }.joinToString("").trimStart('.')
        val extension = n.substringAfterLast('.')
        return n.substringBeforeLast('.').take(80).trim().ifEmpty { "juego" } + "." + extension.lowercase()
    }

    private fun poner(origen: File, destino: File): File {
        destino.delete()
        if (!origen.renameTo(destino)) throw IOException("No se pudo guardar el juego")
        return destino
    }

    private fun copiar(carpeta: File, nombre: String, contenido: InputStream, tope: Long): File {
        val destino = File(carpeta, nombre)
        val parcial = File(carpeta, destino.name + ".copia")
        try {
            parcial.outputStream().use { salida ->
                val trozo = ByteArray(1 shl 16)
                var total = 0L
                while (true) {
                    val n = contenido.read(trozo)
                    if (n < 0) break
                    total += n
                    if (total > tope) throw IOException("El archivo es demasiado grande")
                    salida.write(trozo, 0, n)
                }
            }
            return poner(parcial, destino)
        } finally {
            parcial.delete()
        }
    }

    fun juego(archivo: File): Juego {
        val s = Sistema.de(archivo.name)!!
        return Juego(
            "propio-${archivo.name}", titulo(archivo.name), "", "", "", "",
            imagen = null, sistema = s, archivo = archivo.path,
        )
    }
}
