package cl.kadmiel.arcadelia

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** `factor` es cuánto agranda el motor la imagen antes de mostrarla. */
enum class Calidad(val nombre: String, val factor: Int, val suave: Boolean) {
    ORIGINAL("Original, píxel nítido", 1, false),
    SUAVE("Suavizada", 1, true),
    ALTA("Alta definición", 2, true),
    MAXIMA("Máxima definición", 3, true),
}

enum class Efecto(val nombre: String) {
    NINGUNO("Ninguno"),
    LINEAS("Líneas de TV"),
    TUBO("Televisor de tubo"),
    PORTATIL("Consola portátil"),
}

enum class Aspecto(val nombre: String) {
    CONSOLA("De la consola"),
    TV("TV clásica 4:3"),
    CUADRADO("Píxel cuadrado"),
    LLENAR("Llenar la pantalla"),
    ;
    /** Ancho dividido por alto; sin valor, ocupa toda la pantalla. */
    fun de(s: Sistema): Float? = when (this) {
        CONSOLA -> s.aspecto
        TV -> 4f / 3
        CUADRADO -> s.ancho.toFloat() / s.alto
        LLENAR -> null
    }
}

data class Graficos(
    val calidad: Calidad = Calidad.ORIGINAL,
    val efecto: Efecto = Efecto.NINGUNO,
    val aspecto: Aspecto = Aspecto.CONSOLA,
    /** La altura es un múltiplo exacto de las líneas del juego: todos los píxeles miden igual. */
    val exacto: Boolean = false,
)

/**
 * Dibuja un cuadro del juego con la calidad y el efecto elegidos, centrado en el lienzo.
 * El lienzo ya viene con la relación de aspecto.
 */
fun DrawScope.dibujarCuadro(
    imagen: ImageBitmap, g: Graficos, origen: IntOffset, medida: IntSize,
    /** Las líneas y columnas que tiene el juego, antes de agrandarlo. */
    lineas: Int = medida.height, columnas: Int = medida.width,
) {
    val veces = (size.height / lineas).toInt()
    val escala = if (g.exacto && veces >= 1) veces * lineas / size.height else 1f
    val ancho = (size.width * escala).roundToInt()
    val alto = (size.height * escala).roundToInt()
    val x = ((size.width - ancho) / 2).roundToInt()
    val y = ((size.height - alto) / 2).roundToInt()
    drawImage(
        imagen, origen, medida, IntOffset(x, y), IntSize(ancho, alto),
        filterQuality = if (g.calidad.suave) FilterQuality.Low else FilterQuality.None,
    )
    efecto(g.efecto, Offset(x.toFloat(), y.toFloat()), Size(ancho.toFloat(), alto.toFloat()), lineas, columnas)
}

/** Los efectos son patrones que se repiten sobre la imagen: valen igual en todos los equipos. */
private fun DrawScope.efecto(efecto: Efecto, desde: Offset, medida: Size, lineas: Int, columnas: Int) {
    if (efecto == Efecto.NINGUNO) return
    // Cada cuántos píxeles de pantalla se repite; con menos de 3 no se alcanza a ver.
    val linea = maxOf(medida.height / lineas, 3f)
    val columna = maxOf(medida.width / columnas, 3f)
    val nada = Color.Transparent
    fun franjas(vertical: Boolean, paso: Float, parte: Float, color: Color) = drawRect(
        Brush.linearGradient(
            0f to nada, parte to nada, parte to color, 1f to color,
            start = desde, end = desde + if (vertical) Offset(paso, 0f) else Offset(0f, paso), tileMode = TileMode.Repeated,
        ),
        desde, medida,
    )
    clipRect(desde.x, desde.y, desde.x + medida.width, desde.y + medida.height) {
        when (efecto) {
            Efecto.LINEAS -> franjas(false, linea, .58f, Color.Black.copy(alpha = .42f))
            Efecto.TUBO -> {
                franjas(false, linea, .62f, Color.Black.copy(alpha = .34f))
                // La rejilla de colores del tubo.
                val tres = maxOf(columna, 3f)
                drawRect(
                    Brush.linearGradient(
                        0f to Color.Red, .333f to Color.Red, .333f to Color.Green, .666f to Color.Green, .666f to Color.Blue, 1f to Color.Blue,
                        start = desde, end = desde + Offset(tres, 0f), tileMode = TileMode.Repeated,
                    ),
                    desde, medida, alpha = .10f,
                )
                // Las esquinas más oscuras.
                drawRect(
                    Brush.radialGradient(
                        0f to nada, .62f to nada, 1f to Color.Black.copy(alpha = .55f),
                        center = desde + Offset(medida.width / 2, medida.height / 2), radius = medida.maxDimension * .68f,
                    ),
                    desde, medida,
                )
            }
            Efecto.PORTATIL -> {
                franjas(false, linea, .72f, Color(0xFF07120A).copy(alpha = .38f))
                franjas(true, columna, .72f, Color(0xFF07120A).copy(alpha = .38f))
                drawRect(Color(0xFF9BE08A).copy(alpha = .07f), desde, medida)
            }
            Efecto.NINGUNO -> {}
        }
    }
}
