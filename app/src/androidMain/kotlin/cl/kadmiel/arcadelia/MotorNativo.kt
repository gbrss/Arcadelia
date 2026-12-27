package cl.kadmiel.arcadelia

import android.graphics.Bitmap

/** El motor en C++ (libretro). Todas las llamadas se hacen desde el hilo principal. */
object MotorNativo : Motor {
    init { System.loadLibrary("arcadelia") }

    private external fun abrir(nucleo: String, juego: String, carpeta: String, recorte: Int): Boolean
    override fun abrir(juego: String, carpeta: String, sistema: Sistema, complemento: String?) =
        abrir(complemento ?: "lib${sistema.nucleo}.so", juego, carpeta, sistema.recorte)
    external override fun sirve(nucleo: String): Boolean
    external override fun cerrar()
    external override fun botones(puerto: Int, mascara: Int)
    external override fun pausar(pausa: Boolean)
    external override fun reiniciar()
    external override fun guardar(archivo: String): Boolean
    external override fun cargar(archivo: String): Boolean
    /** Prepara el último cuadro, agrandado `factor` veces (1 a 3): ancho * 65536 + alto, o 0 si no hay otro. */
    external fun cuadro(factor: Int): Int
    /** Lo copia en un mapa de ese tamaño. */
    external fun copiar(mapa: Bitmap): Boolean
}
