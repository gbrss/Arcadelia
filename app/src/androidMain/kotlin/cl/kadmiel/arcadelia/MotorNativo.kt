package cl.kadmiel.arcadelia

import android.graphics.Bitmap

/** El motor en C++ (libretro). Todas las llamadas se hacen desde el hilo principal. */
object MotorNativo : Motor {
    init { System.loadLibrary("arcadelia") }

    private external fun abrir(nucleo: String, juego: String, carpeta: String): Boolean
    override fun abrir(juego: String, carpeta: String) = abrir("libfceumm.so", juego, carpeta)
    external override fun cerrar()
    external override fun botones(puerto: Int, mascara: Int)
    external override fun pausar(pausa: Boolean)
    external override fun reiniciar()
    external override fun guardar(archivo: String): Boolean
    external override fun cargar(archivo: String): Boolean
    /** `factor` es cuánto se agranda (1 a 3); el mapa debe medir 256 x 240 por ese factor. */
    external fun imagen(mapa: Bitmap, factor: Int): Boolean
}
