package cl.kadmiel.arcadelia

import androidx.compose.runtime.mutableStateMapOf
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Properties
import java.util.concurrent.Executors
import java.util.zip.CRC32
import javax.net.ssl.HttpsURLConnection

/** Lo que se sabe de un juego propio. */
data class Datos(
    val nombre: String = "",
    val desarrollador: String = "",
    val editor: String = "",
    val anio: String = "",
    val genero: String = "",
    val jugadores: String = "",
    val descripcion: String = "",
    val caratula: File? = null,
) {
    val detalle get() = listOf(
        anio, genero,
        when (jugadores) { "" -> ""; "1" -> "1 jugador"; else -> "Hasta $jugadores jugadores" },
    ).filter { it.isNotEmpty() }.joinToString(" · ")

    val autores get() = listOf(desarrollador, editor).filter { it.isNotEmpty() }.distinct().joinToString(" · ")
}

/**
 * Las fichas de los juegos que agrega la persona. Los datos salen de libretro-database
 * (CC BY-SA 4.0), las descripciones de Wikipedia en español (CC BY-SA 4.0) y las carátulas
 * de las miniaturas de libretro en GitHub. Todo se guarda en el equipo para no pedirlo de nuevo.
 */
class Fichas(private val p: Plataforma) {
    private val carpeta = File(p.carpeta.parentFile, "fichas")
    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "fichas").apply { isDaemon = true } }
    private val pedidas = mutableSetOf<String>()

    /** Por el id del juego. Se lee y se cambia en el hilo principal. */
    val datos = mutableStateMapOf<String, Datos>()

    fun pedir(j: Juego) {
        val archivo = File(j.archivo ?: return)
        if (!pedidas.add(j.id)) return
        hilo.execute {
            try { buscar(j, archivo) }
            catch (e: Exception) { println("Ficha de ${j.nombre}: ${e.message}") }  // se intenta al volver a abrir
        }
    }

    fun olvidar(j: Juego) {
        datos.remove(j.id)
        pedidas.remove(j.id)
        hilo.execute { ficha(j.id).delete(); imagen(j.id).delete() }
    }

    private fun limpio(id: String) = id.replace(Regex("[^A-Za-z0-9._() -]"), "_").take(120)
    private fun ficha(id: String) = File(carpeta, limpio(id) + ".ficha")
    private fun imagen(id: String) = File(carpeta, limpio(id) + ".png")

    private fun publicar(id: String, d: Datos) = p.enPrincipal { datos[id] = d }

    private fun buscar(j: Juego, archivo: File) {
        carpeta.mkdirs()
        val guardado = Properties()
        if (ficha(j.id).isFile) ficha(j.id).inputStream().use { guardado.load(it) }
        fun de(clave: String) = guardado.getProperty(clave, "")
        var d = Datos(
            de("nombre"), de("desarrollador"), de("editor"), de("anio"), de("genero"), de("jugadores"), de("descripcion"),
            imagen(j.id).takeIf { it.isFile },
        )
        if (ficha(j.id).isFile) publicar(j.id, d)
        // El tamaño delata un archivo cambiado por otro con el mismo nombre.
        if (de("tamano") == archivo.length().toString()) return

        val s = j.sistema
        val base = s.base + when (archivo.extension.lowercase()) { "ngc", "wsc" -> " Color"; else -> "" }
        d = datosDe(base, archivo, j.nombre)
        publicar(j.id, d)
        val titulo = if (d.nombre.isEmpty()) j.nombre else Biblioteca.titulo("${d.nombre}.x")

        imagen(j.id).delete()
        caratula(base, d.nombre, titulo)?.let { bytes ->
            val parte = File(carpeta, limpio(j.id) + ".parcial")
            parte.writeBytes(bytes)
            if (parte.renameTo(imagen(j.id))) d = d.copy(caratula = imagen(j.id))
        }
        publicar(j.id, d)
        d = d.copy(descripcion = descripcion(titulo))
        publicar(j.id, d)

        guardado.clear()
        mapOf(
            "nombre" to d.nombre, "desarrollador" to d.desarrollador, "editor" to d.editor, "anio" to d.anio,
            "genero" to d.genero, "jugadores" to d.jugadores, "descripcion" to d.descripcion,
            "tamano" to archivo.length().toString(),
        ).forEach { (k, v) -> guardado.setProperty(k, v) }
        ficha(j.id).outputStream().use { guardado.store(it, null) }
    }

    // ---- libretro-database ----

    private fun datosDe(base: String, archivo: File, titulo: String): Datos {
        val arcade = base == Sistema.NEOGEO.base
        // De Neo Geo hay un solo archivo, con el editor; del resto, uno por cada dato.
        val textos = if (arcade) listOf(bajarBase("dat", base)) else CAMPOS.map { bajarBase("metadat/$it", base) }
        val entradas = textos.flatMap { entradas(it) }
        val crc = if (arcade) emptySet() else crcs(archivo)
        val tronco = archivo.nameWithoutExtension.lowercase()
        val buscado = normalizar(titulo)
        val hallada = entradas.firstOrNull { it.crc in crc }
            ?: entradas.firstOrNull { it.rom == tronco }
            ?: entradas.filter { normalizar(it.nombre) == buscado }.minByOrNull { preferencia(it.nombre) }
            ?: return Datos()
        val suyas = entradas.filter { it.nombre == hallada.nombre }
        fun campo(c: String) = suyas.firstNotNullOfOrNull { it.campos[c] }.orEmpty()
        val genero = campo("genre")
        return Datos(
            hallada.nombre, campo("developer"), campo("publisher"), campo("releaseyear"),
            GENEROS[genero] ?: genero, campo("users"),
        )
    }

    private fun bajarBase(ruta: String, base: String): String {
        val nombre = base + ".dat"
        val local = File(carpeta, "bases/${ruta.substringAfterLast('/')}-$nombre")
        if (local.isFile) return local.readText()
        val bytes = bajar("$BASE/$ruta/${codificar(nombre)}") ?: return ""
        local.parentFile.mkdirs()
        local.writeBytes(bytes)
        return bytes.decodeToString()
    }

    private fun crcs(archivo: File): Set<String> {
        if (archivo.length() > 64L shl 20) return emptySet()
        val bytes = archivo.readBytes()
        // Algunos formatos llevan una cabecera que la base de datos no cuenta.
        val cabecera = when (archivo.extension.lowercase()) { "nes" -> 16; "lnx" -> 64; "a78" -> 128; else -> 0 }
        return setOf(0, cabecera).filter { it < bytes.size }.map { desde ->
            "%08X".format(CRC32().apply { update(bytes, desde, bytes.size - desde) }.value)
        }.toSet()
    }

    // ---- Carátulas ----

    /** Las miniaturas de libretro, desde sus repositorios: un repositorio por consola. */
    private fun caratula(base: String, nombre: String, titulo: String): ByteArray? {
        val repo = base.replace(' ', '_')
        if (nombre.isNotEmpty()) imagenDe(repo, nombre.map { if (it in "&*/:`<>?\\|") '_' else it }.joinToString("") + ".png")
            ?.let { return it }
        val buscado = normalizar(titulo)
        val elegido = listaDeCaratulas(base, repo).map { it to it.removeSuffix(".png") }
            .filter { normalizar(it.second) == buscado }
            .minByOrNull { preferencia(it.second) } ?: return null
        return imagenDe(repo, elegido.first)
    }

    private fun imagenDe(repo: String, archivo: String): ByteArray? {
        val carpetaRemota = "$MINIATURAS/$repo/master/Named_Boxarts/"
        val bytes = bajar(carpetaRemota + codificar(archivo)) ?: return null
        if (esPng(bytes)) return bytes
        // Un nombre alternativo es un enlace: trae solo el nombre del archivo verdadero.
        val destino = bytes.decodeToString().trim()
        if (bytes.size > 300 || !destino.endsWith(".png") || '/' in destino) return null
        return bajar(carpetaRemota + codificar(destino))?.takeIf { esPng(it) }
    }

    private fun esPng(b: ByteArray) = b.size > 8 && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte()

    /** Los nombres de las carátulas de una consola. Si no se puede leer, se intenta otro día. */
    private fun listaDeCaratulas(base: String, repo: String): List<String> {
        val local = File(carpeta, "bases/caratulas-$base.txt")
        if (local.isFile) return local.readLines()
        val api = "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees"
        fun arbol(ref: String) = bajar("$api/$ref")?.decodeToString() ?: throw IOException("no hay lista de carátulas")
        val sha = Regex(""""path"\s*:\s*"Named_Boxarts"[^}]*?"sha"\s*:\s*"([0-9a-f]+)"""").find(arbol("master"))
            ?.groupValues?.get(1) ?: return emptyList()
        val json = arbol(sha)
        val nombres = Regex(""""path"\s*:\s*"((?:[^"\\]|\\.)*\.png)"""").findAll(json)
            .map { texto("{\"n\":\"${it.groupValues[1]}\"}", "n") }.toList()
        local.parentFile.mkdirs()
        local.writeText(nombres.joinToString("\n"))
        return nombres
    }

    // ---- Descripción ----

    private fun descripcion(titulo: String): String {
        val buscado = normalizar(titulo)
        // Muchos comparten nombre con una película o una palabra común.
        for (pagina in listOf(titulo, titulo.replace(" - ", ": "), "$titulo (videojuego)").distinct()) {
            val json = bajar("$WIKIPEDIA/${codificar(pagina.replace(' ', '_'))}")?.decodeToString() ?: continue
            val extracto = texto(json, "extract")
            if (normalizar(texto(json, "title")) == buscado && "videojuego" in extracto.lowercase()) return resumir(extracto)
        }
        return ""
    }

    // ---- Red ----

    /** Null si no existe; otra falla se lanza, para intentarlo de nuevo más adelante. */
    private fun bajar(direccion: String): ByteArray? {
        val c = URL(direccion).openConnection() as HttpURLConnection
        if (c is HttpsURLConnection) p.conexion()?.let { c.sslSocketFactory = it }
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "Arcadelia (https://kadmiel.cl/Arcadelia)")
        try {
            if (c.responseCode == 404) return null
            if (c.responseCode != 200) throw IOException("respondió ${c.responseCode}")
            val salida = ByteArrayOutputStream()
            c.inputStream.use { entrada ->
                val trozo = ByteArray(1 shl 16)
                while (true) {
                    val n = entrada.read(trozo)
                    if (n < 0) break
                    salida.write(trozo, 0, n)
                    if (salida.size() > 8 shl 20) throw IOException("respuesta demasiado grande")
                }
            }
            return salida.toByteArray()
        } catch (e: FileNotFoundException) {
            return null
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val BASE = "https://raw.githubusercontent.com/libretro/libretro-database/master"
        private const val MINIATURAS = "https://raw.githubusercontent.com/libretro-thumbnails"
        private const val WIKIPEDIA = "https://es.wikipedia.org/api/rest_v1/page/summary"
        private val CAMPOS = listOf("developer", "publisher", "releaseyear", "genre", "maxusers")
        private val GENEROS = mapOf(
            "Platform" to "Plataformas", "Action" to "Acción", "Role-playing (RPG)" to "Rol", "Sports" to "Deportes",
            "Puzzle" to "Rompecabezas", "Strategy" to "Estrategia", "Racing" to "Carreras", "Board" to "De mesa",
            "Adventure" to "Aventura", "Shooter" to "Disparos", "Shoot'em Up" to "Disparos", "Lightgun Shooter" to "Disparos",
            "Simulation" to "Simulación", "Gambling" to "Apuestas", "Fighting" to "Lucha", "Beat'em Up" to "Peleas",
            "Compilation" to "Recopilación", "Quiz" to "Preguntas", "Sports with Animals" to "Deportes", "Card" to "Cartas",
            "Hunting and Fishing" to "Caza y pesca", "Pinball" to "Pinball", "Educational" to "Educativo",
            "Music / Dancing" to "Música y baile", "Various" to "Varios",
        )

        internal class Entrada(val nombre: String, val crc: String, val rom: String, val campos: Map<String, String>)

        /** Lee el formato de listas de libretro (clrmamepro). */
        internal fun entradas(texto: String): List<Entrada> = texto.split("\ngame (").drop(1).mapNotNull { bloque ->
            val campos = mutableMapOf<String, String>()
            var crc = ""
            var rom = ""
            for (linea in bloque.lineSequence().map { it.trim() }) {
                if (linea.startsWith("rom (")) {
                    crc = Regex("""\bcrc ([0-9A-Fa-f]{8})""").find(linea)?.groupValues?.get(1)?.uppercase().orEmpty()
                    rom = Regex("""\bname "([^"]+)"""").find(linea)?.groupValues?.get(1)?.substringBeforeLast('.')?.lowercase().orEmpty()
                } else {
                    val clave = linea.substringBefore(' ')
                    val valor = linea.substringAfter(' ', "").removeSurrounding("\"")
                    if (valor.isNotEmpty()) campos[clave] = valor
                }
            }
            val nombre = campos["comment"] ?: campos["name"] ?: return@mapNotNull null
            Entrada(nombre, crc, rom, campos)
        }

        /** "Legend of Zelda, The (USA)" y "The Legend of Zelda" son el mismo. */
        internal fun normalizar(titulo: String): String = titulo
            .replace(Regex("""\s*[(\[][^)\]]*[)\]]"""), "")
            .lowercase()
            .replace(Regex(""", (the|a|an)\b"""), "")
            .replace(Regex("""^(the|a|an) """), "")
            .filter { it.isLetterOrDigit() }

        /** Entre varias ediciones, la de Estados Unidos o mundial. */
        private fun preferencia(nombre: String) = when {
            "(World" in nombre -> 0
            "(USA" in nombre -> 1
            "(Europe" in nombre -> 2
            else -> 3
        } * 1000 + nombre.length

        /** El valor de un texto dentro de un JSON sencillo. */
        internal fun texto(json: String, clave: String): String {
            val m = Regex(""""$clave"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(json) ?: return ""
            return Regex("""\\(u[0-9a-fA-F]{4}|.)""").replace(m.groupValues[1]) {
                val e = it.groupValues[1]
                when {
                    e.length == 5 -> e.substring(1).toInt(16).toChar().toString()
                    e == "n" -> " "
                    e == "t" -> " "
                    else -> e
                }
            }
        }

        private fun resumir(texto: String): String =
            if (texto.length <= 420) texto
            else texto.take(420).let { it.substringBeforeLast(". ", "").ifEmpty { it.substringBeforeLast(' ') + "…" }.trimEnd('.') + "." }

        private fun codificar(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }
}
