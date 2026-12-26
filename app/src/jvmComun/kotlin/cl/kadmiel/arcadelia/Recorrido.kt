package cl.kadmiel.arcadelia

import kotlin.math.abs

/**
 * Adónde lleva la cruz: izquierda y derecha pasan al de al lado, arriba y abajo cambian de
 * fila, igual que se ve en la pantalla. Da la vuelta en los extremos y salta lo inactivo.
 *
 * `filas` dice en qué fila está cada elemento, en orden.
 */
fun recorrer(filas: List<Int>, activos: List<Boolean>, actual: Int, botones: Int): Int {
    val n = filas.size
    val salto = when {
        botones and (Boton.DERECHA or Boton.SELECT) != 0 -> 1
        botones and Boton.IZQUIERDA != 0 -> -1
        else -> 0
    }
    if (salto != 0) {
        var i = actual
        repeat(n) { i = (i + salto + n) % n; if (activos[i]) return i }
        return actual
    }
    val baja = when {
        botones and Boton.ABAJO != 0 -> 1
        botones and Boton.ARRIBA != 0 -> -1
        else -> return actual
    }
    val todas = filas.distinct()
    val columna = actual - filas.indexOf(filas[actual])
    var f = todas.indexOf(filas[actual])
    repeat(todas.size) {
        f = (f + baja + todas.size) % todas.size
        val primero = filas.indexOf(todas[f])
        filas.indices.filter { filas[it] == todas[f] && activos[it] }
            .minByOrNull { abs(it - primero - columna) }?.let { return it }
    }
    return actual
}
