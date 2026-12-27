package cl.kadmiel.arcadelia.red

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Properties
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocketFactory

/** Una versión publicada y el archivo que le toca a este equipo. */
class Publicada(val version: String, val resumen: String, val archivo: String, val bytes: Long, val sha256: String)

/** Algo salió mal y el mensaje se puede mostrar tal cual. */
class FalloVersion(mensaje: String, causa: Throwable? = null) : Exception(mensaje, causa)

/** Compara "0.2.10" con "0.2.9" por números, no por letras. */
fun compararVersiones(a: String, b: String): Int {
    val x = a.split('.').map { it.toIntOrNull() ?: 0 }
    val y = b.split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(x.size, y.size)) {
        val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
        if (d != 0) return d
    }
    return 0
}

/**
 * Busca y descarga versiones nuevas.
 *
 * `fuente` es la página de versiones de GitHub. Cada versión trae un `version.properties`
 * con el tamaño y la huella SHA-256 de cada archivo; nada se instala si no coinciden.
 */
class Versiones(
    private val fuente: String,
    private val sistema: String,
    private val carpeta: File,
    /** El nivel de Android. Una versión que pide uno mayor no se ofrece. */
    private val nivel: Int = Int.MAX_VALUE,
    /** Certificados propios, si los del sistema son demasiado antiguos (ver [conexionSegura]). */
    private val segura: () -> SSLSocketFactory? = { null },
) {

    private val seguraUna by lazy { segura() }

    /** La última versión publicada, o null si `actual` ya está al día. */
    fun buscar(actual: String): Publicada? {
        val p = ficha("version.properties")
        val v = publicada(p, sistema)
        if (compararVersiones(v.version, actual) <= 0) return null
        if ((p.getProperty("$sistema.minimo")?.trim()?.toIntOrNull() ?: 0) > nivel) return null
        return v
    }

    /** Un complemento de la última versión publicada, por ejemplo "NeoGeo-Linux". */
    fun complemento(clave: String): Publicada = publicada(ficha("complementos.properties"), clave)

    private fun ficha(nombre: String): Properties {
        val c = conectar("$fuente/latest/download/$nombre")
        val datos = try {
            if (c.responseCode != 200) throw FalloVersion("No se encontró la información de versiones (${c.responseCode})")
            c.inputStream.use { leerHasta(it, 64 * 1024) }
        } catch (e: IOException) {
            throw FalloVersion("No se pudo buscar. Revisa la conexión", e)
        } finally { c.disconnect() }
        return Properties().apply { load(String(datos, Charsets.UTF_8).reader()) }
    }

    private fun publicada(p: Properties, clave: String): Publicada {
        val version = p.getProperty("version").orEmpty().trim()
        val partes = p.getProperty(clave).orEmpty().trim().split(' ')
        val bytes = partes.getOrNull(1)?.toLongOrNull() ?: 0
        // Los nombres terminan en una dirección y en un archivo: solo letras, números, punto y guiones
        // (el bajo, por "x86_64").
        if (!version.matches(Regex("\\d+(\\.\\d+){1,3}")) || partes.size != 3 ||
            !partes[0].matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]*")) || bytes !in 1..MAXIMO ||
            !partes[2].matches(Regex("[0-9a-f]{64}"))
        ) throw FalloVersion("La información de versiones no es válida")
        return Publicada(version, p.getProperty("resumen").orEmpty().trim(), partes[0], bytes, partes[2])
    }

    /** Descarga y comprueba. Si se cortó antes, sigue donde quedó. */
    fun bajar(p: Publicada, avance: (Float) -> Unit): File {
        carpeta.mkdirs()
        val destino = File(carpeta, "${p.version}-${p.archivo}")
        if (destino.length() == p.bytes && huella(destino) == p.sha256) return destino
        destino.delete()
        val parte = File(carpeta, destino.name + ".parte")
        if (parte.length() > p.bytes) parte.delete()
        if (carpeta.usableSpace in 1 until p.bytes - parte.length()) throw FalloVersion("No queda espacio para la descarga")

        if (parte.length() < p.bytes) {
            val c = conectar("$fuente/download/v${p.version}/${p.archivo}")
            try {
                if (parte.length() > 0) c.setRequestProperty("Range", "bytes=${parte.length()}-")
                val sigue = when (c.responseCode) {
                    200 -> false
                    206 -> c.getHeaderField("Content-Range").orEmpty().startsWith("bytes ${parte.length()}-")
                    else -> throw FalloVersion("No se pudo descargar (${c.responseCode})")
                }
                if (c.responseCode == 206 && !sigue) { parte.delete(); throw FalloVersion("La descarga se cortó. Inténtalo otra vez") }
                RandomAccessFile(parte, "rw").use { f ->
                    if (!sigue) f.setLength(0)
                    f.seek(f.length())
                    var van = f.length()
                    val bloque = ByteArray(64 * 1024)
                    c.inputStream.use { e ->
                        while (true) {
                            val n = e.read(bloque)
                            if (n < 0) break
                            van += n
                            if (van > p.bytes) break  // no es el archivo anunciado
                            f.write(bloque, 0, n)
                            avance(van.toFloat() / p.bytes)
                        }
                    }
                    if (van > p.bytes) f.setLength(0)
                }
            } catch (e: IOException) {
                throw FalloVersion("La descarga se cortó. Inténtalo otra vez", e)
            } finally { c.disconnect() }
        }
        if (parte.length() in 1 until p.bytes) throw FalloVersion("La descarga se cortó. Inténtalo otra vez")
        if (parte.length() != p.bytes || huella(parte) != p.sha256) {
            parte.delete()
            throw FalloVersion("El archivo llegó dañado. Inténtalo otra vez")
        }
        if (!parte.renameTo(destino)) throw FalloVersion("No se pudo guardar la descarga")
        return destino
    }

    /** Borra lo que ya no sirve: todo menos las descargas de versiones más nuevas que esta. */
    fun limpiar(actual: String) {
        carpeta.listFiles()?.forEach { f ->
            val v = f.name.substringBefore('-')
            val futura = f.isFile && v.matches(Regex("\\d+(\\.\\d+)+")) && compararVersiones(v, actual) > 0
            if (!futura) borrar(f)
        }
    }

    private fun conectar(direccion: String) = (URL(direccion).openConnection() as HttpURLConnection).apply {
        if (this is HttpsURLConnection) seguraUna?.let { sslSocketFactory = it }
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("Accept-Encoding", "identity")
        setRequestProperty("User-Agent", "Arcadelia")
    }

    private fun leerHasta(e: java.io.InputStream, tope: Int): ByteArray {
        val s = java.io.ByteArrayOutputStream()
        val bloque = ByteArray(8192)
        while (true) {
            val n = e.read(bloque)
            if (n < 0) return s.toByteArray()
            s.write(bloque, 0, n)
            if (s.size() > tope) throw FalloVersion("La información de versiones no es válida")
        }
    }

    companion object {
        private const val MAXIMO = 1_000_000_000L

        fun huella(f: File): String {
            val m = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { e ->
                val bloque = ByteArray(64 * 1024)
                while (true) { val n = e.read(bloque); if (n < 0) break; m.update(bloque, 0, n) }
            }
            return m.digest().joinToString("") { "%02x".format(it) }
        }

        /** Borra insistiendo un poco: en Windows un programa que se está cerrando aún ocupa sus archivos. */
        fun borrar(f: File, intentos: Int = 20): Boolean {
            repeat(intentos) { i ->
                if (i > 0) Thread.sleep(500)
                borrarUna(f)
                if (f.absoluteFile.parentFile?.list()?.contains(f.name) != true) return true
            }
            return false
        }

        private fun borrarUna(f: File) {
            // Un enlace se borra, no se sigue. (java.nio.file no existe antes de Android 8.)
            if (f.isDirectory && !esEnlace(f)) f.listFiles()?.forEach { borrarUna(it) }
            f.delete()
        }

        private fun esEnlace(f: File): Boolean {
            val aqui = File(f.absoluteFile.parentFile.canonicalFile, f.name)
            return aqui.canonicalFile != aqui
        }
    }
}
