package cl.kadmiel.arcadelia

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/** Joysticks físicos (Bluetooth o USB). El primero es el jugador 1 y el segundo, el jugador 2. */
class MandosFisicos(private val alCambiar: () -> Unit) {
    private val teclas = mutableMapOf<Int, Int>()
    private val palancas = mutableMapOf<Int, Int>()
    private val orden = mutableListOf<Int>()

    fun esDeMando(origen: Int) =
        origen and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            origen and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
            origen and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD

    fun hayConectado() = InputDevice.getDeviceIds().any { id ->
        val d = InputDevice.getDevice(id) ?: return@any false
        !d.isVirtual && d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
    }

    fun mascara(puerto: Int): Int {
        val id = orden.getOrNull(puerto) ?: return 0
        return (teclas[id] ?: 0) or (palancas[id] ?: 0)
    }

    /** Cuántos joysticks ya tienen puesto de jugador. */
    fun enUso() = orden.size

    /** Devuelve true si el que se desconectó estaba jugando. */
    fun olvidar(id: Int): Boolean {
        teclas.remove(id); palancas.remove(id)
        val jugaba = orden.remove(id)
        alCambiar()
        return jugaba
    }

    fun soltarTodo() { teclas.clear(); palancas.clear(); alCambiar() }

    // Por posición, como en la NES: A a la derecha y B abajo.
    private fun bit(tecla: Int) = when (tecla) {
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y -> Boton.A
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X -> Boton.B
        KeyEvent.KEYCODE_BUTTON_START -> Boton.START
        KeyEvent.KEYCODE_BUTTON_SELECT -> Boton.SELECT
        KeyEvent.KEYCODE_DPAD_UP -> Boton.ARRIBA
        KeyEvent.KEYCODE_DPAD_DOWN -> Boton.ABAJO
        KeyEvent.KEYCODE_DPAD_LEFT -> Boton.IZQUIERDA
        KeyEvent.KEYCODE_DPAD_RIGHT -> Boton.DERECHA
        else -> 0
    }

    /** Fuera del juego, el botón central de un control remoto sirve para elegir. */
    fun tecla(e: KeyEvent, enJuego: Boolean): Boolean {
        val centro = e.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == KeyEvent.KEYCODE_ENTER
        // Elegir en el inicio o en el menú: el botón de abajo (A) confirma.
        val b = if (!enJuego && (centro || e.keyCode == KeyEvent.KEYCODE_BUTTON_A)) Boton.A
        else if (!enJuego && e.keyCode == KeyEvent.KEYCODE_BUTTON_B) Boton.B
        else bit(e.keyCode)
        if (b == 0 || !esDeMando(e.source)) return false
        if (e.deviceId !in orden) orden.add(e.deviceId)
        val antes = teclas[e.deviceId] ?: 0
        teclas[e.deviceId] = if (e.action == KeyEvent.ACTION_DOWN) antes or b else antes and b.inv()
        alCambiar()
        return true
    }

    fun movimiento(e: MotionEvent): Boolean {
        if (e.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK) return false
        fun eje(a: Int, b: Int) = e.getAxisValue(a).let { if (kotlin.math.abs(it) > .5f) it else e.getAxisValue(b) }
        val x = eje(MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_X)
        val y = eje(MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_Y)
        var m = 0
        if (x < -.5f) m = m or Boton.IZQUIERDA
        if (x > .5f) m = m or Boton.DERECHA
        if (y < -.5f) m = m or Boton.ARRIBA
        if (y > .5f) m = m or Boton.ABAJO
        if (m != 0 && e.deviceId !in orden) orden.add(e.deviceId)
        palancas[e.deviceId] = m
        alCambiar()
        return true
    }
}
