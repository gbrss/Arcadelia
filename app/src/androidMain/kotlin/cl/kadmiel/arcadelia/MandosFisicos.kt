package cl.kadmiel.arcadelia

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/** Traduce los eventos de Android (joysticks Bluetooth o USB y controles remotos) para [MandosLocales]. */
class MandosFisicos(
    /** Un joystick, su nombre, los botones que tiene apretados y si es de juego o un control remoto. */
    private val alApretar: (id: Int, nombre: String, botones: Int, esJoystick: Boolean) -> Unit,
) {
    private val teclas = mutableMapOf<Int, Int>()
    private val palancas = mutableMapOf<Int, Int>()

    fun esDeMando(origen: Int) =
        origen and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            origen and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
            origen and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD

    fun hayConectado() = InputDevice.getDeviceIds().any { id ->
        val d = InputDevice.getDevice(id) ?: return@any false
        !d.isVirtual && d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
    }

    fun olvidar(id: Int) { teclas.remove(id); palancas.remove(id) }
    fun soltarTodo() { teclas.clear(); palancas.clear() }

    private fun bit(tecla: Int) = when (tecla) {
        KeyEvent.KEYCODE_BUTTON_A -> Fisico.SUR
        KeyEvent.KEYCODE_BUTTON_B -> Fisico.ESTE
        KeyEvent.KEYCODE_BUTTON_X -> Fisico.OESTE
        KeyEvent.KEYCODE_BUTTON_Y -> Fisico.NORTE
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> Fisico.CENTRO
        KeyEvent.KEYCODE_BUTTON_START -> Boton.START
        KeyEvent.KEYCODE_BUTTON_SELECT -> Boton.SELECT
        KeyEvent.KEYCODE_DPAD_UP -> Boton.ARRIBA
        KeyEvent.KEYCODE_DPAD_DOWN -> Boton.ABAJO
        KeyEvent.KEYCODE_DPAD_LEFT -> Boton.IZQUIERDA
        KeyEvent.KEYCODE_DPAD_RIGHT -> Boton.DERECHA
        else -> 0
    }

    private fun avisar(id: Int, origen: Int) {
        val d = InputDevice.getDevice(id)
        val fuentes = origen or (d?.sources ?: 0)
        // El control remoto de una TV también tiene cruz, pero nadie juega con él.
        val esJoystick = fuentes and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            fuentes and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        alApretar(id, d?.name?.takeIf { it.isNotBlank() } ?: "Joystick", (teclas[id] ?: 0) or (palancas[id] ?: 0), esJoystick)
    }

    fun tecla(e: KeyEvent): Boolean {
        val b = bit(e.keyCode)
        if (b == 0 || !esDeMando(e.source)) return false
        val antes = teclas[e.deviceId] ?: 0
        teclas[e.deviceId] = if (e.action == KeyEvent.ACTION_DOWN) antes or b else antes and b.inv()
        avisar(e.deviceId, e.source)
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
        palancas[e.deviceId] = m
        avisar(e.deviceId, e.source)
        return true
    }
}
