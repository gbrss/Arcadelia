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

    @Test fun loAsignadoReemplazaALoReconocido() {
        // El sistema cree que el botón 0 es el de abajo y el 1 el de la derecha; la persona los invierte.
        val a = Asignacion().con(Destino.A, 0, Fisico.SUR).con(Destino.B, 1, Fisico.ESTE).con(Destino.MENU, 7, 0)
        assertEquals(a, Asignacion.leer(a.escrita()))
        m.conectar(1, "Raro", asignacion = a)
        jugando = true
        m.apretar(1, Fisico.SUR, setOf(0)); assertEquals(Boton.A, m.mascara(0))
        m.apretar(1, Fisico.ESTE, setOf(1)); assertEquals(Boton.B, m.mascara(0))
        m.apretar(1, Boton.ARRIBA, setOf(48)); assertEquals(Boton.ARRIBA, m.mascara(0), "lo no asignado sigue igual")
        assertFalse(m.pideMenu(1))
        m.apretar(1, 0, setOf(7)); assertTrue(m.pideMenu(1)); assertEquals(0, m.mascara(0))
        m.apretar(1, 0, emptySet())
        jugando = false
        m.apretar(1, Fisico.SUR, setOf(0)); assertEquals(Boton.A, m.mascara(0), "en el menú confirma el mismo A")
        jugando = true
        assertEquals(0, m.mascara(0), "y no pasa al juego hasta soltarlo")
    }

    @Test fun laPalancaSirveAunqueLaCruzEsteAsignada() {
        fun palanca(cruz: Int) = cruz shl Fisico.PASO
        m.conectar(1, "NGC")
        jugando = true
        m.apretar(1, palanca(Boton.IZQUIERDA or Boton.ARRIBA), setOf(32, 34)); assertEquals(Boton.IZQUIERDA or Boton.ARRIBA, m.mascara(0))
        // Asigna la cruz a mano, como al elegir «Asignar todos los botones».
        var a = Asignacion().con(Destino.ARRIBA, 48, Boton.ARRIBA).con(Destino.DERECHA, 49, Boton.DERECHA)
            .con(Destino.ABAJO, 50, Boton.ABAJO).con(Destino.IZQUIERDA, 51, Boton.IZQUIERDA)
        m.asignar("NGC", a)
        assertEquals(Boton.IZQUIERDA or Boton.ARRIBA, m.mascara(0))
        m.apretar(1, Boton.DERECHA, setOf(49)); assertEquals(Boton.DERECHA, m.mascara(0))
        // Lo mismo en el menú, y se puede desactivar.
        m.apretar(1, 0); jugando = false
        m.apretar(1, palanca(Boton.ABAJO), setOf(35)); assertEquals(Boton.ABAJO, m.mascara(0))
        a = a.copy(palanca = false)
        assertEquals(a, Asignacion.leer(a.escrita())); assertTrue(Asignacion.leer("A=2 anula=0").palanca)
        m.asignar("NGC", a); assertEquals(0, m.mascara(0))
        // Una palanca al revés se corrige asignándola: ya no mueve hacia los dos lados.
        m.asignar("NGC", Asignacion().con(Destino.ARRIBA, 35, palanca(Boton.ABAJO)))
        assertEquals(Boton.ARRIBA, m.mascara(0))
        m.apretar(1, Boton.ARRIBA, setOf(48)); assertEquals(Boton.ARRIBA, m.mascara(0), "y la cruz sigue")
    }

    @Test fun botonDePantallaCompleta() {
        m.conectar(1, "Uno")
        m.apretar(1, Fisico.PANTALLA)
        assertEquals(true, m.pidePantalla(1))
        assertEquals(0, m.mascara(0), "no mueve el juego")
        // Asignado a mano a otra entrada, el de fábrica deja de valer.
        m.asignar("Uno", Asignacion().con(Destino.PANTALLA, 9, Fisico.PANTALLA))
        m.apretar(1, Fisico.PANTALLA)
        assertEquals(false, m.pidePantalla(1))
        m.apretar(1, 0, setOf(9))
        assertEquals(true, m.pidePantalla(1))
        assertEquals(0, m.mascara(0))
    }

    @Test fun startYSelectDelJugadorDosTambienSonDelUno() {
        val dos = Boton.START or Boton.A or Boton.DERECHA
        assertEquals(Boton.B or Boton.START to dos, repartir(Boton.B, dos, compartir = true))
        assertEquals(Boton.B to dos, repartir(Boton.B, dos, compartir = false))
        assertEquals(Boton.START to 0, repartir(Boton.START, 0, compartir = true))
    }

    @Test fun unJoystickQueNadieReconoceTambienJuega() {
        m.conectar(1, "Sin mapa")
        assertEquals(Cambio.TOMA_PUESTO, m.apretar(1, 0, setOf(20)))
        m.asignar("Sin mapa", Asignacion().con(Destino.START, 20, 0))
        jugando = true
        m.apretar(1, 0, emptySet()); m.apretar(1, 0, setOf(20))
        assertEquals(Boton.START, m.mascara(0))
    }

    @Test fun rotarPuestos() {
        m.conectar(1, "Uno"); m.conectar(2, "Dos")
        m.apretar(1, Boton.START); m.apretar(2, Boton.START)
        m.rotarPuesto(1)
        assertEquals(listOf<String?>("Dos", "Uno"), m.jugadores(), "se cambian")
        m.rotarPuesto(1)
        assertEquals(listOf<String?>("Dos", null), m.jugadores())
        m.apretar(1, 0); assertEquals(Cambio.NADA, m.apretar(1, Boton.START), "desactivado no juega")
        assertEquals(0, m.sinPuesto())
        m.rotarPuesto(1)
        assertEquals(listOf<String?>("Uno", null), m.jugadores())
        telefonos += 1
        m.rotarPuesto(1)
        assertEquals(listOf<String?>(null, null), m.jugadores(), "el 2 es de un teléfono")
    }
}
