package cl.kadmiel.arcadelia

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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

    private fun zip(vararg nombres: String): java.io.InputStream {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { z -> nombres.forEach { z.putNextEntry(ZipEntry(it)); z.write(1); z.closeEntry() } }
        return bytes.toByteArray().inputStream()
    }

    @Test
    fun neoGeoQuedaEnteroConSuNombre() {
        val c = carpeta()
        val juego = Biblioteca.agregar(c, "KOF98 (1).zip", zip("242-p1.p1", "242-c1.c1", "242-m1.m1", "242-v1.v1", "242-s1.s1"))
        assertEquals("kof98.zip", juego.single().name)
        assertEquals(Sistema.NEOGEO, Biblioteca.juego(juego.single()).sistema)
        assertEquals(listOf("kof98.zip"), Biblioteca.listar(c).map { it.name })
    }

    @Test
    fun laBiosSeGuardaYNoApareceComoJuego() {
        val c = carpeta()
        assertEquals(null, Biblioteca.bios(c))
        Biblioteca.agregar(c, "neogeo (2).zip", zip("000-lo.lo", "sfix.sfix", "sm1.sm1", "sp-s2.sp1"))
        assertEquals("neogeo.zip", Biblioteca.bios(c)?.name)
        assertTrue(Biblioteca.listar(c).isEmpty())
    }

    @Test
    fun unZipCualquieraNoSeGuarda() {
        val c = carpeta()
        val e = assertFailsWith<java.io.IOException> { Biblioteca.agregar(c, "fotos.zip", zip("playa.jpg", "leeme.txt")) }
        assertTrue("playa.jpg" in e.message!!)
        assertFailsWith<java.io.IOException> { Biblioteca.agregar(c, "roto.zip", "esto no es un zip".byteInputStream()) }
        assertFailsWith<java.io.IOException> { Biblioteca.agregar(c, "neogeo.rom", "x".byteInputStream()) }
        assertEquals(emptyList(), c.list()!!.toList())
    }

    @Test
    fun aceptaUnaBiosConOtrosNombresPeroLoAdvierte() {
        val c = carpeta()
        Biblioteca.agregar(c, "Neo Geo (1).zip", zip("neo-geo.rom", "ng-sfix.rom"))
        assertEquals("neogeo.zip", Biblioteca.bios(c)?.name)
        assertTrue("neo-geo.rom" in Biblioteca.dudaBios(c)!!)
        Biblioteca.agregar(c, "neogeo.zip", zip("sm1.sm1"))
        assertEquals(null, Biblioteca.dudaBios(c))
    }

    @Test
    fun abreUnZipDentroDeOtro() {
        val dentro = zip("000-lo.lo", "sfix.sfix").readBytes()
        val fuera = ByteArrayOutputStream()
        ZipOutputStream(fuera).use { z -> z.putNextEntry(ZipEntry("bios/neogeo.zip")); z.write(dentro); z.closeEntry() }
        val c = carpeta()
        Biblioteca.agregar(c, "paquete.zip", fuera.toByteArray().inputStream())
        assertEquals(listOf("neogeo.zip"), c.list()!!.toList())
    }
}
