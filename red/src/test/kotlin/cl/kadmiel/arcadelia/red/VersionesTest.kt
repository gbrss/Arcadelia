package cl.kadmiel.arcadelia.red

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VersionesTest {
    private val carpeta = Files.createTempDirectory("versiones").toFile()
    private val datos = Random(3).nextBytes(500_000)
    private var servido = datos
    private var ficha = ""
    private var cortarEn = -1
    private val rangos = mutableListOf<String?>()
    private val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/latest/download/version.properties") { x ->
            val b = ficha.toByteArray()
            x.sendResponseHeaders(if (ficha.isEmpty()) 404 else 200, b.size.toLong().coerceAtLeast(-1).let { if (it == 0L) -1 else it })
            x.responseBody.use { it.write(b) }
        }
        createContext("/download/v0.3.0/Arcadelia-Android.apk") { x ->
            val rango = x.requestHeaders.getFirst("Range")
            rangos += rango
            val desde = rango?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
            if (rango != null) x.responseHeaders.add("Content-Range", "bytes $desde-${servido.size - 1}/${servido.size}")
            x.sendResponseHeaders(if (rango != null) 206 else 200, (servido.size - desde).toLong())
            if (cortarEn > 0) { x.responseBody.write(servido, desde, cortarEn); x.responseBody.flush(); x.close() }
            else x.responseBody.use { it.write(servido, desde, servido.size - desde) }
        }
        createContext("/latest/download/complementos.properties") { x ->
            val b = "version=0.3.0\nNeoGeo-Android-x86_64=fbneo-Android-x86_64.so 7 ${"0".repeat(64)}\n".toByteArray()
            x.sendResponseHeaders(200, b.size.toLong())
            x.responseBody.use { it.write(b) }
        }
        start()
    }
    private val versiones = Versiones("http://127.0.0.1:${servidor.address.port}", "Android", File(carpeta, "v"))

    @AfterTest fun cerrar() { servidor.stop(0); carpeta.deleteRecursively() }

    private fun publicar(version: String = "0.3.0", nombre: String = "Arcadelia-Android.apk") {
        val f = File(carpeta, "original").apply { writeBytes(datos) }
        ficha = "version=$version\nresumen=Más consolas: ahora con SNES\nAndroid=$nombre ${datos.size} ${Versiones.huella(f)}\n"
    }

    @Test fun comparaPorNumeros() {
        assertTrue(compararVersiones("0.2.10", "0.2.9") > 0)
        assertTrue(compararVersiones("1.0", "0.9.9") > 0)
        assertEquals(0, compararVersiones("0.2", "0.2.0"))
        assertTrue(compararVersiones("0.2.0", "0.2.1") < 0)
    }

    @Test fun encuentraSoloLoMasNuevo() {
        publicar()
        val p = versiones.buscar("0.2.1")!!
        assertEquals("0.3.0", p.version)
        assertEquals("Más consolas: ahora con SNES", p.resumen)
        assertNull(versiones.buscar("0.3.0"))
        assertNull(versiones.buscar("0.10.0"))
    }

    @Test fun noOfreceLoQueEsteAndroidNoPuedeInstalar() {
        publicar()
        ficha += "Android.minimo=28\n"
        val fuente = "http://127.0.0.1:${servidor.address.port}"
        assertNull(Versiones(fuente, "Android", carpeta, nivel = 23).buscar("0.2.1"))
        assertEquals("0.3.0", Versiones(fuente, "Android", carpeta, nivel = 28).buscar("0.2.1")?.version)
    }

    @Test fun borraEnlacesSinSeguirlos() {
        val ajena = File(carpeta, "ajena").apply { mkdirs() }
        File(ajena, "a").writeText("x")
        val b = File(carpeta, "borrar").apply { mkdirs() }
        Files.createSymbolicLink(File(b, "enlace").toPath(), ajena.toPath())
        Files.createSymbolicLink(File(b, "roto").toPath(), File(carpeta, "no existe").toPath())
        assertTrue(Versiones.borrar(b, 1))
        assertTrue(File(ajena, "a").exists())
        assertFalse(b.exists())
    }

    @Test fun rechazaFichasInvalidas() {
        assertFailsWith<FalloVersion> { versiones.buscar("0.2.1") }  // no existe
        for (mala in listOf("hola", "version=0.3.0", "version=../x\nAndroid=a 1 ${"0".repeat(64)}", "version=0.3.0\nAndroid=../a.apk 9 ${"0".repeat(64)}", "version=0.3.0\nAndroid=a.apk 9 corta")) {
            ficha = mala
            assertFailsWith<FalloVersion>(mala) { versiones.buscar("0.2.1") }
        }
    }

    @Test fun leeLosComplementosConGuionBajo() {
        assertEquals("fbneo-Android-x86_64.so", versiones.complemento("NeoGeo-Android-x86_64").archivo)
        assertFailsWith<FalloVersion> { versiones.complemento("NeoGeo-Linux") }
    }

    @Test fun bajaYComprueba() {
        publicar()
        val p = versiones.buscar("0.2.1")!!
        var ultimo = 0f
        val f = versiones.bajar(p) { assertTrue(it >= ultimo); ultimo = it }
        assertContentEquals(datos, f.readBytes())
        assertEquals(1f, ultimo)
        versiones.bajar(p) {}
        assertEquals(1, rangos.size, "ya descargado: no se pide otra vez")
    }

    @Test fun sigueDondeSeCorto() {
        publicar()
        val p = versiones.buscar("0.2.1")!!
        cortarEn = 200_000
        assertFailsWith<FalloVersion> { versiones.bajar(p) {} }
        cortarEn = -1
        assertContentEquals(datos, versiones.bajar(p) {}.readBytes())
        assertTrue(rangos.last()!!.removePrefix("bytes=").removeSuffix("-").toInt() > 0, "pidió solo lo que faltaba: $rangos")
    }

    @Test fun rechazaUnArchivoCambiado() {
        publicar()
        val p = versiones.buscar("0.2.1")!!
        servido = datos.copyOf().also { it[1000] = (it[1000] + 1).toByte() }
        assertFailsWith<FalloVersion> { versiones.bajar(p) {} }
        assertEquals(emptyList(), File(carpeta, "v").list()!!.toList(), "no deja nada dañado")
        servido = datos + ByteArray(10)  // más grande que lo anunciado
        assertFailsWith<FalloVersion> { versiones.bajar(p) {} }
        servido = datos
        assertContentEquals(datos, versiones.bajar(p) {}.readBytes())
    }

    @Test fun limpiaLoViejo() {
        val v = File(carpeta, "v").apply { mkdirs() }
        for (n in listOf("0.2.0-a.apk", "0.2.1-a.apk", "0.3.0-a.apk", "0.3.0-a.apk.parte", "listo")) File(v, n).writeText("x")
        File(v, "nueva/Arcadelia").mkdirs()
        versiones.limpiar("0.2.1")
        assertEquals(listOf("0.3.0-a.apk", "0.3.0-a.apk.parte"), v.list()!!.sorted())
    }

    private fun arbol(raiz: File) = raiz.walkTopDown().filter { it.isFile }.associate { it.relativeTo(raiz).invariantSeparatorsPath to it.readText() }
    private fun instalar(nombre: String, marca: String) = File(carpeta, nombre).apply {
        for (n in listOf("bin/Arcadelia", "lib/app/a.jar", "lib/runtime/b")) File(this, n).apply { parentFile.mkdirs(); writeText(marca) }
        File(this, "bin/Arcadelia").setExecutable(true)
    }

    @Test fun reemplazaSinTocarLoAjeno() {
        val raiz = instalar("puesta", "vieja")
        File(raiz, "lib/app/sobra.jar").writeText("vieja")
        File(raiz, "mis notas.txt").writeText("mías")
        val nueva = instalar("nueva", "nueva")
        Relevo.reemplazar(nueva, raiz)
        assertEquals("vieja", File(raiz, ".anterior/bin/Arcadelia").readText())
        Relevo.limpiar(raiz)
        assertEquals(
            mapOf("bin/Arcadelia" to "nueva", "lib/app/a.jar" to "nueva", "lib/runtime/b" to "nueva", "mis notas.txt" to "mías"), arbol(raiz),
        )
        assertTrue(File(raiz, "bin/Arcadelia").canExecute())
    }

    @Test fun siFallaVuelveAtras() {
        // Falla en cada uno de los pasos posibles.
        for (paso in 1..4) {
            val raiz = instalar("puesta$paso", "vieja")
            val antes = arbol(raiz)
            val nueva = instalar("nueva$paso", "nueva")
            var n = 0
            assertFailsWith<FalloVersion> {
                Relevo.reemplazar(nueva, raiz, insistir = 0) { de: Path, a: Path ->
                    if (++n >= paso) throw IOException("ocupado")
                    Files.move(de, a)
                }
            }
            assertEquals(antes, arbol(raiz), "paso $paso")
            assertEquals(listOf("bin", "lib"), raiz.list()!!.sorted(), "paso $paso")
        }
    }

    @Test fun elZipNoEscribeFueraDeSuCarpeta() {
        val z = File(carpeta, "malo.zip")
        ZipOutputStream(z.outputStream()).use { it.putNextEntry(ZipEntry("../fuera.txt")); it.write(1); it.closeEntry() }
        assertFailsWith<FalloVersion> { Relevo.desempacar(z, File(carpeta, "destino")) }
        assertFalse(File(carpeta, "fuera.txt").exists())
    }
}
