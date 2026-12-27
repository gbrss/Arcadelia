package cl.kadmiel.arcadelia

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/** Traduce los eventos de Android (joysticks Bluetooth o USB y controles remotos) para [MandosLocales]. */
class MandosFisicos(
    private val alApretar: (Estado) -> Unit,
) {
    /** `juega` es falso para el control remoto de una TV. En `crudo`, cada tecla o eje con su número. */
    class Estado(val id: Int, val nombre: String, val modelo: String, val botones: Int, val crudo: Set<Int>, val juega: Boolean)

    private val teclas = mutableMapOf<Int, Set<Int>>()
    private val palancas = mutableMapOf<Int, Int>()
    private val ejes = mutableMapOf<Int, Set<Int>>()

    fun esDeMando(origen: Int) =
        origen and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            origen and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
            origen and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD

    fun hayConectado() = InputDevice.getDeviceIds().any { id ->
        val d = InputDevice.getDevice(id) ?: return@any false
        !d.isVirtual && d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
    }

    fun olvidar(id: Int) { teclas.remove(id); palancas.remove(id); ejes.remove(id) }
    fun soltarTodo() { teclas.clear(); palancas.clear(); ejes.clear() }

    private fun bit(tecla: Int) = when (tecla) {
        KeyEvent.KEYCODE_BUTTON_A -> Fisico.SUR
        KeyEvent.KEYCODE_BUTTON_B -> Fisico.ESTE
        KeyEvent.KEYCODE_BUTTON_X -> Fisico.OESTE
        KeyEvent.KEYCODE_BUTTON_Y -> Fisico.NORTE
        KeyEvent.KEYCODE_BUTTON_L1 -> Fisico.L
        KeyEvent.KEYCODE_BUTTON_R1 -> Fisico.R
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> Fisico.CENTRO
        KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BUTTON_THUMBL -> Fisico.MENU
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
        val apretadas = teclas[id].orEmpty()
        alApretar(Estado(
            id, d?.name?.takeIf { it.isNotBlank() } ?: "Joystick",
            d?.let { "%04x-%04x".format(it.vendorId, it.productId) + "-" + it.name.filter { c -> c.isLetterOrDigit() } } ?: "joystick",
            apretadas.fold(palancas[id] ?: 0) { a, t -> a or bit(t) }, apretadas + ejes[id].orEmpty(), esJoystick,
        ))
    }

    fun tecla(e: KeyEvent): Boolean {
        if (!esDeMando(e.source)) return false
        // Los botones que no se reconocen también se siguen: se pueden asignar a mano.
        if (bit(e.keyCode) == 0 && !KeyEvent.isGamepadButton(e.keyCode)) return false
        val antes = teclas[e.deviceId].orEmpty()
        teclas[e.deviceId] = if (e.action == KeyEvent.ACTION_DOWN) antes + e.keyCode else antes - e.keyCode
        avisar(e.deviceId, e.source)
        return true
    }

    fun nombreEntrada(codigo: Int): String {
        if (codigo in EJE until EJE + 4) return "Palanca " + listOf("izquierda", "derecha", "arriba", "abajo")[codigo - EJE]
        if (codigo >= EJE) return MotionEvent.axisToString((codigo - EJE) / 2).removePrefix("AXIS_") + if (codigo % 2 == 0) " -" else " +"
        return KeyEvent.keyCodeToString(codigo).removePrefix("KEYCODE_").removePrefix("BUTTON_").replace('_', ' ')
    }

    fun diagnostico() = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }
        .filter { !it.isVirtual && esDeMando(it.sources) }
        .joinToString("") { "%s [%04x:%04x], fuentes %x, %d ejes\n".format(it.name, it.vendorId, it.productId, it.sources, it.motionRanges.size) }

    private companion object {
        /** Los ejes se numeran desde aquí: dos códigos por cada uno, hacia - y hacia +. */
        const val EJE = 1000
        val EJES = intArrayOf(
            MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ,
            MotionEvent.AXIS_RX, MotionEvent.AXIS_RY, MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS, MotionEvent.AXIS_BRAKE,
        )
    }

    fun movimiento(e: MotionEvent): Boolean {
        if (e.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK) return false
        fun cruz(x: Float, y: Float, minimo: Float) = (if (x < -minimo) Boton.IZQUIERDA else 0) or (if (x > minimo) Boton.DERECHA else 0) or
            (if (y < -minimo) Boton.ARRIBA else 0) or (if (y > minimo) Boton.ABAJO else 0)
        // La palanca, en ocho direcciones. Se suelta más al centro de donde se activa: así no parpadea en el borde.
        val x = e.getAxisValue(MotionEvent.AXIS_X)
        val y = e.getAxisValue(MotionEvent.AXIS_Y)
        val estaba = (palancas[e.deviceId] ?: 0) and Fisico.PALANCA != 0
        val largo = kotlin.math.hypot(x, y)
        val palanca = if (largo > if (estaba) .34f else .46f) cruz(x / largo, y / largo, .38f) else 0
        palancas[e.deviceId] = cruz(e.getAxisValue(MotionEvent.AXIS_HAT_X), e.getAxisValue(MotionEvent.AXIS_HAT_Y), .5f) or (palanca shl Fisico.PASO)
        ejes[e.deviceId] = EJES.flatMap { a ->
            val v = e.getAxisValue(a)
            if (v < -.6f) listOf(EJE + a * 2) else if (v > .6f) listOf(EJE + a * 2 + 1) else emptyList()
        }.toSet()
        avisar(e.deviceId, e.source)
        return true
    }
}
