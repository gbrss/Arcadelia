package cl.kadmiel.arcadelia

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BibliotecaTest {
    private fun carpeta() = File.createTempFile("juegos", "").apply { delete(); mkdirs(); deleteOnExit() }

    @Test
    fun titulosSinEtiquetas() {
        assertEquals("Mi Juego", Biblioteca.titulo("Mi_Juego (USA) [!].gb"))
        assertEquals("(Demo)", Biblioteca.titulo("(Demo).nes"))
    }

    @Test
    fun agregaSoloLoQueSePuedeAbrirYSinRutas() {
        val c = carpeta()
        assertTrue(Biblioteca.agregar(c, "nota.txt", "x".byteInputStream()).isEmpty())
        assertEquals("malo.gba", Biblioteca.agregar(c, "../../malo.GBA", "abc".byteInputStream()).single().name)
        assertEquals(listOf("malo.gba"), Biblioteca.listar(c).map { it.name })
        assertEquals(Sistema.GBA, Biblioteca.juego(Biblioteca.listar(c).single()).sistema)
    }

    @Test
    fun sacaLosJuegosDeUnZip() {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { z ->
            for (n in listOf("leeme.txt", "carpeta/uno.gbc", "../dos.pce")) {
                z.putNextEntry(ZipEntry(n)); z.write(n.toByteArray()); z.closeEntry()
            }
        }
        val c = carpeta()
        val puestos = Biblioteca.agregar(c, "varios.zip", bytes.toByteArray().inputStream())
        assertEquals(listOf("uno.gbc", "dos.pce"), puestos.map { it.name })
        assertTrue(puestos.all { it.parentFile == c })
    }
}
