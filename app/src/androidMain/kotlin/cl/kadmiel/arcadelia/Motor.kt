package cl.kadmiel.arcadelia

import android.graphics.Bitmap

/** El motor en C++ (libretro). Todas las llamadas se hacen desde el hilo principal. */
object Motor {
    init { System.loadLibrary("arcadelia") }

    external fun abrir(nucleo: String, juego: String, carpeta: String): Boolean
    external fun cerrar()
    external fun botones(puerto: Int, mascara: Int)
    external fun pausar(pausa: Boolean)
    external fun reiniciar()
    external fun guardar(archivo: String): Boolean
    external fun cargar(archivo: String): Boolean
    external fun imagen(mapa: Bitmap): Boolean
}
