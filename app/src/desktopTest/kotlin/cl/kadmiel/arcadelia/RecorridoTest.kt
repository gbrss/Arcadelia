package cl.kadmiel.arcadelia

import kotlin.test.Test
import kotlin.test.assertEquals

class RecorridoTest {
    private fun ir(filas: List<Int>, desde: Int, vararg botones: Int, inactivo: Int = -1) =
        botones.fold(desde) { i, b -> recorrer(filas, filas.indices.map { it != inactivo }, i, b) }

    @Test fun enDosColumnasBajaDeVerdad() {
        val f = listOf(0, 0, 1, 1, 2, 2)
        assertEquals(2, ir(f, 0, Boton.ABAJO))
        assertEquals(5, ir(f, 1, Boton.ABAJO, Boton.ABAJO))
        assertEquals(1, ir(f, 5, Boton.ABAJO), "da la vuelta en la misma columna")
        assertEquals(4, ir(f, 0, Boton.ARRIBA))
        assertEquals(1, ir(f, 0, Boton.DERECHA))
        assertEquals(3, ir(f, 0, Boton.ABAJO, inactivo = 2), "salta lo que no se puede elegir")
        assertEquals(3, ir(f, 1, Boton.DERECHA, inactivo = 2))
    }

    @Test fun enUnaColumnaTodoSigueElOrden() {
        val f = listOf(0, 1, 2)
        assertEquals(1, ir(f, 0, Boton.ABAJO)); assertEquals(1, ir(f, 0, Boton.DERECHA))
        assertEquals(2, ir(f, 0, Boton.ARRIBA)); assertEquals(0, ir(f, 2, Boton.SELECT))
        assertEquals(0, ir(listOf(0), 0, Boton.ABAJO)); assertEquals(0, ir(listOf(0), 0, Boton.DERECHA))
    }

    @Test fun filasDistintas() {
        val f = listOf(0, 1, 1, 1, 2)  // aviso, tres botones de juegos, pie
        assertEquals(0, ir(f, 3, Boton.ARRIBA)); assertEquals(4, ir(f, 3, Boton.ABAJO))
        assertEquals(1, ir(f, 0, Boton.ABAJO))
    }
}
