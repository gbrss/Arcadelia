package cl.kadmiel.arcadelia

import kotlin.test.Test
import kotlin.test.assertEquals

class FichasTest {
    @Test
    fun leeLasListasDeLibretro() {
        val e = Fichas.entradas(
            """
            |clrmamepro (
            |	name "SNK - Neo Geo"
            |)
            |
            |game (
            |	name "Metal Slug - Super Vehicle-001"
            |	publisher "Nazca"
            |	rom ( name "mslug.neo" size 27529216 crc 05BE3849 )
            |)
            |game (
            |	comment "10-Pin Bowling (USA)"
            |	releaseyear "1999"
            |	rom ( crc 9a024415 )
            |)
            """.trimMargin(),
        )
        assertEquals(listOf("Metal Slug - Super Vehicle-001", "10-Pin Bowling (USA)"), e.map { it.nombre })
        assertEquals("mslug", e[0].rom)
        assertEquals("Nazca", e[0].campos["publisher"])
        assertEquals("9A024415", e[1].crc)
        assertEquals("1999", e[1].campos["releaseyear"])
    }

    @Test
    fun comparaTitulosSinEtiquetasNiArticulos() {
        assertEquals(Fichas.normalizar("Legend of Zelda, The (USA) (Rev 1)"), Fichas.normalizar("The Legend of Zelda"))
    }

    @Test
    fun leeElTextoDeUnJson() {
        val json = """{"title":"Metal Slug","extract":"Videojuego de \"Nazca\" para Neo Geo.\nDe 1996 \u00e9xito."}"""
        assertEquals("Metal Slug", Fichas.texto(json, "title"))
        assertEquals("Videojuego de \"Nazca\" para Neo Geo. De 1996 éxito.", Fichas.texto(json, "extract"))
    }
}
