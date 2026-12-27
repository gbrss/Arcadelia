package cl.kadmiel.arcadelia

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Los juegos que agrega la persona: archivos sueltos en una carpeta de Arcadelia. */
object Biblioteca {
    /** El cartucho más grande de estas consolas mide 32 MB. */
    private const val TOPE = 64L shl 20
    /** Los juegos de Neo Geo van enteros en un solo archivo, y algunos pesan cientos de MB. */
    private const val TOPE_GRANDE = 1L shl 30

    val BIOS = Sistema.NEOGEO.bios!!
    /** Lo que trae dentro la BIOS de Neo Geo, con los nombres que usa FinalBurn Neo. */
    private val PARTES_BIOS = setOf("000-lo.lo", "sfix.sfix", "sm1.sm1", "sp-s2.sp1", "sp-s.sp1")
    /** Los nombres que tenían esos archivos en las BIOS antiguas. */
    private val VIEJOS = mapOf("ng-lo.rom" to "000-lo.lo", "ng-sfix.rom" to "sfix.sfix", "ng-sm1.rom" to "sm1.sm1", "neo-geo.rom" to "sp-s2.sp1")
    /** Sin estos, el núcleo de los juegos .neo no parte. */
    private val NECESARIOS = listOf("000-lo.lo", "sfix.sfix", "sm1.sm1", "sp-s2.sp1")
    /** Las ROM de un juego de Neo Geo: programa (p1), gráficos (c1), sonido (m1)… */
    private val PARTE_NEOGEO = Regex("""(?i)[-_.]([pcmsv])1[a-z]?(\.[a-z0-9]+)?$""")

    /** "neogeo.zip", "Neo Geo (2).zip"… */
    private val NOMBRE_BIOS = Regex("""(?i)neo[-_ ]?geo(\s*\(\d+\))?\.[a-z0-9]+""")

    fun listar(carpeta: File): List<File> = carpeta.listFiles().orEmpty()
        .filter { it.isFile && sirve(it) }
        .sortedBy { titulo(it.name).lowercase() }

    private fun sirve(f: File): Boolean {
        val s = Sistema.de(f.name) ?: return false
        return s != Sistema.NEOGEO || (f.name != BIOS && esNeoGeo(nombres(f)))
    }

    /** La BIOS de Neo Geo, si la persona ya la puso. */
    fun bios(carpeta: File): File? = File(carpeta, BIOS).takeIf { it.isFile }

    /** Si a la BIOS guardada le falta algo, lo que hay que advertir; si no, null. */
    fun dudaBios(carpeta: File): String? {
        val dentro = nombres(bios(carpeta) ?: return null)
        val bases = dentro.map { it.substringAfterLast('/').lowercase() }
        if (bases.none { it in PARTES_BIOS }) {
            return "Guardé tu $BIOS, pero no reconozco sus archivos (${resumen(dentro)}). " +
                "Si el juego muestra archivos faltantes, esa BIOS es de otro formato."
        }
        val faltan = NECESARIOS.filter { it !in bases }
        return if (faltan.isEmpty()) null else "A tu BIOS le faltan archivos: ${faltan.joinToString(", ")}"
    }

    /**
     * Deja la BIOS con los nombres que entienden los núcleos, aunque venga con los antiguos,
     * dentro de una carpeta o sin el archivo del sistema que se busca primero.
     */
    fun normalizarBios(carpeta: File) {
        val f = bios(carpeta) ?: return
        val dentro = nombres(f)
        fun nuevo(n: String): String {
            val base = n.substringAfterLast('/').lowercase()
            return VIEJOS[base] ?: base.takeIf { it in PARTES_BIOS } ?: n
        }
        val finales = dentro.map(::nuevo)
        // Si falta el de Europa, sirve otra versión de la misma recreativa.
        val suplente = if ("sp-s2.sp1" in finales) null else listOf("sp-s.sp1", "sp-u2.sp1").firstOrNull { it in finales }
        if (finales == dentro && suplente == null) return
        val copia = File(carpeta, "$BIOS.copia")
        try {
            ZipFile(f).use { zip ->
                ZipOutputStream(copia.outputStream()).use { salida ->
                    val puestos = mutableSetOf<String>()
                    fun agregar(origen: String, destino: String) {
                        if (!puestos.add(destino)) return
                        salida.putNextEntry(ZipEntry(destino))
                        zip.getInputStream(zip.getEntry(origen)).use { it.copyTo(salida) }
                        salida.closeEntry()
                    }
                    dentro.forEach { agregar(it, nuevo(it)) }
                    suplente?.let { s -> agregar(dentro[finales.indexOf(s)], "sp-s2.sp1") }
                }
            }
            poner(copia, f)
        } catch (e: IOException) {
            e.printStackTrace()  // queda como estaba
        } finally {
            copia.delete()
        }
    }

    private fun esBios(nombres: List<String>): Boolean =
        nombres.any { it.substringAfterLast('/').lowercase().let { b -> b in PARTES_BIOS || b in VIEJOS } }

    private fun resumen(nombres: List<String>): String =
        nombres.take(4).joinToString(", ") + if (nombres.size > 4) " y ${nombres.size - 4} más" else ""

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
        if (nombre.endsWith(".zip", ignoreCase = true)) return agregarZip(carpeta, nombre, contenido, anidado = false)
        if (NOMBRE_BIOS.matches(nombre)) throw IOException("$nombre no sirve: Neo Geo necesita la BIOS en un .zip llamado $BIOS")
        return if (Sistema.de(nombre) == null) emptyList() else listOf(copiar(carpeta, limpio(nombre), contenido, tope(nombre)))
    }

    private fun agregarZip(carpeta: File, nombre: String, contenido: InputStream, anidado: Boolean): List<File> {
        // Se deja aparte hasta saber qué es.
        val parte = if (anidado) "interior.zip.parcial" else "recibido.zip.parcial"
        val temporal = copiar(carpeta, parte, contenido, TOPE_GRANDE)
        try {
            val dentro = nombres(temporal)
            if (dentro.isEmpty()) throw IOException("$nombre no se puede abrir como .zip: está dañado o es .7z o .rar con otro nombre")
            val cartuchos = dentro.filter { Sistema.de(it).let { s -> s != null && s != Sistema.NEOGEO } }
            val zips = dentro.filter { !anidado && it.endsWith(".zip", ignoreCase = true) }
            return when {
                cartuchos.isNotEmpty() -> ZipFile(temporal).use { zip ->
                    cartuchos.take(200).map { n -> zip.getInputStream(zip.getEntry(n)).use { copiar(carpeta, limpio(n), it, tope(n)) } }
                }
                // El núcleo reconoce el juego por el nombre: sin el « (1)» que agregan las descargas.
                esNeoGeo(dentro) -> limpio(nombre).substringBeforeLast('.').replace(Regex("""\s*\(\d+\)$"""), "")
                    .lowercase().let { listOf(poner(temporal, File(carpeta, "$it.zip"))) }
                esBios(dentro) -> listOf(ponerBios(temporal, carpeta))
                // Un .zip con los .zip del juego o de la BIOS dentro.
                zips.isNotEmpty() -> ZipFile(temporal).use { zip ->
                    zips.take(200).flatMap { n ->
                        zip.getInputStream(zip.getEntry(n)).use { agregarZip(carpeta, n.substringAfterLast('/'), it, anidado = true) }
                    }
                }
                // Con su nombre pero otros archivos: el núcleo también los reconoce por su contenido.
                NOMBRE_BIOS.matches(nombre) -> listOf(ponerBios(temporal, carpeta))
                else -> throw IOException("$nombre no es un juego ni la BIOS. Trae: ${resumen(dentro)}")
            }
        } finally {
            temporal.delete()
        }
    }

    private fun ponerBios(origen: File, carpeta: File): File =
        poner(origen, File(carpeta, BIOS)).also { normalizarBios(carpeta) }

    private fun tope(nombre: String) = if (nombre.endsWith(".neo", ignoreCase = true)) TOPE_GRANDE else TOPE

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
