package cl.kadmiel.arcadelia

import cl.kadmiel.arcadelia.MandosLocales.Cambio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MandosLocalesTest {
    private var jugando = false
    private val telefonos = mutableSetOf<Int>()
    private val m = MandosLocales({ jugando }, { it in telefonos })

    @Test fun elPrimeroQueAprietaEsElJugadorUno() {
        m.conectar(7, "Uno"); m.conectar(9, "Dos"); m.conectar(11, "Tres")
        assertEquals(listOf<String?>(null, null), m.jugadores())
        assertEquals(Cambio.TOMA_PUESTO, m.apretar(9, Fisico.SUR))
        assertEquals(Cambio.TOMA_PUESTO, m.apretar(7, Boton.ARRIBA))
        assertEquals(listOf<String?>("Dos", "Uno"), m.jugadores())
        assertEquals(Cambio.SIN_PUESTO, m.apretar(11, Boton.ABAJO))
        assertEquals(Boton.ABAJO, m.sinPuesto(), "sin puesto igual se mueve por el menú")
        jugando = true
        assertEquals(0, m.sinPuesto(), "pero no por el juego")
        assertEquals(3, m.reservados())
    }

    @Test fun convivenConLosTelefonos() {
        telefonos += 0
        m.conectar(1, "Uno")
        m.apretar(1, Boton.START)
        assertEquals(1, m.puesto(1), "el teléfono ya era el jugador 1")
        assertEquals(2, m.reservados())
        assertTrue(m.olvidar(1))
        assertFalse(m.olvidar(1))
        telefonos.clear()
        m.conectar(2, "Uno")
        m.apretar(2, Boton.START)
        assertEquals(0, m.puesto(2))
    }

    @Test fun elControlRemotoNoOcupaPuesto() {
        m.conectar(3, "Remoto", juega = false)
        assertEquals(Cambio.NADA, m.apretar(3, Fisico.CENTRO))
        assertEquals(Boton.A, m.sinPuesto())
        assertEquals(0, m.reservados())
    }

    @Test fun botonesPorPosicionEnElJuegoYPorNombreEnElMenu() {
        m.conectar(1, "Xbox"); m.conectar(2, "Nintendo", aAlEste = true)
        m.apretar(1, Fisico.SUR); m.apretar(2, Fisico.ESTE)
        assertEquals(Boton.A, m.mascara(0)); assertEquals(Boton.A, m.mascara(1))
        m.apretar(1, 0); m.apretar(2, 0)
        jugando = true
        for (id in 1..2) {
            m.apretar(id, Fisico.SUR); assertEquals(Boton.B, m.mascara(id - 1))
            m.apretar(id, Fisico.ESTE or Boton.DERECHA); assertEquals(Boton.A or Boton.DERECHA, m.mascara(id - 1))
        }
    }

    @Test fun loApretadoEnElMenuNoPasaAlJuego() {
        m.conectar(1, "Uno")
        m.apretar(1, Fisico.SUR or Boton.ABAJO)
        jugando = true  // eligió «Jugar»
        assertEquals(Boton.ABAJO, m.mascara(0), "la cruz sí sigue")
        m.apretar(1, Fisico.SUR)
        assertEquals(0, m.mascara(0))
        m.apretar(1, 0)
        assertEquals(0, m.mascara(0), "nada queda pegado")
        m.apretar(1, Fisico.SUR)
        assertEquals(Boton.B, m.mascara(0), "al volver a apretar ya cuenta")
        m.apretar(1, 0)
        jugando = false  // otro abrió el menú con este en reposo
        m.apretar(1, Fisico.SUR)
        assertEquals(Boton.A, m.mascara(0), "el primer toque en el menú cuenta")
    }
}
