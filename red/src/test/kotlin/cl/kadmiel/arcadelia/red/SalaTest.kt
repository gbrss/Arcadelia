package cl.kadmiel.arcadelia.red

import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SalaTest {
    private val menus = CopyOnWriteArrayList<Int>()
    private val sala = Sala("Prueba", {}, { menus.add(it) }, puertoSala = 0, puertoBusqueda = 47899)
        .also { assertTrue(it.abrir()) }
    private val controles = mutableListOf<Control>()

    @AfterTest fun cerrar() { controles.forEach { it.cerrar() }; sala.cerrar() }

    private fun esperar(que: String, condicion: () -> Boolean) {
        val fin = System.currentTimeMillis() + 5000
        while (!condicion()) {
            if (System.currentTimeMillis() > fin) throw AssertionError("No ocurrió: $que")
            Thread.sleep(10)
        }
    }

    private fun entrar(ficha: String, codigo: String = sala.codigo): Pair<Control, CopyOnWriteArrayList<Control.Estado>> {
        val estados = CopyOnWriteArrayList<Control.Estado>()
        val c = Control("127.0.0.1", sala.puerto, codigo, ficha, ficha) { estados.add(it) }
        controles.add(c)
        return c to estados
    }

    @Test fun dosJugadoresApretanYSueltan() {
        val (uno, _) = entrar("ana")
        esperar("entra el primero") { sala.jugadores().size == 1 }
        val (dos, estados) = entrar("beto")
        esperar("entra el segundo") { sala.jugadores().size == 2 }
        uno.botones(256)
        dos.botones(16)
        esperar("cada uno en su puesto") { sala.botones(0) == 256 && sala.botones(1) == 16 }
        Thread.sleep(1500)
        assertEquals(256, sala.botones(0), "un botón mantenido sigue apretado")
        uno.botones(0)
        esperar("suelta") { sala.botones(0) == 0 }
        esperar("se mide la demora") { sala.jugadores().all { it.latencia != null } }
        assertTrue(estados.any { it is Control.Estado.Dentro && it.jugador == 2 })
        dos.menu()
        esperar("pide el menú") { menus == listOf(2) }
    }

    @Test fun elTerceroNoEntraYAlSalirQuedaElPuesto() {
        val (uno, _) = entrar("a")
        entrar("b")
        esperar("sala completa") { sala.jugadores().size == 2 }
        val (_, tercero) = entrar("c")
        esperar("rechazado") { tercero.any { it is Control.Estado.Fuera && "dos jugadores" in it.motivo } }
        uno.botones(1)
        esperar("apretado") { sala.botones(0) == 1 || sala.botones(1) == 1 }
        uno.cerrar()
        esperar("se libera") { sala.jugadores().size == 1 && sala.botones(0) == 0 }
    }

    @Test fun codigoErradoNoEntraYTrasCincoSeBloquea() {
        val malo = if (sala.codigo == "0000") "1111" else "0000"
        fun probar(codigo: String): String = Socket("127.0.0.1", sala.puerto).use { s ->
            s.getOutputStream().write("H $codigo x y\n".toByteArray())
            s.getInputStream().bufferedReader().readLine()
        }
        repeat(5) { assertEquals("NO codigo", probar(malo)) }
        assertEquals("NO espera", probar(sala.codigo))
        assertEquals(0, sala.jugadores().size)
    }

    @Test fun sirveLaPaginaDeControl() {
        val c = URI("http://127.0.0.1:${sala.puerto}/?c=1234").toURL().openConnection() as HttpURLConnection
        assertEquals(200, c.responseCode)
        assertTrue("Arcadelia" in c.inputStream.reader().readText())
        val otra = URI("http://127.0.0.1:${sala.puerto}/../secreto").toURL().openConnection() as HttpURLConnection
        assertEquals(404, otra.responseCode)
    }
}
