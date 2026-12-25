package cl.kadmiel.arcadelia

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.floor
import kotlin.random.Random
import kotlin.math.sin

private val COLORES = mapOf(
    'c' to Crema, 'w' to Cian, 'k' to Noche, 'a' to Coral, 'r' to Ambar,
    'g' to Color(0xFF5FD37A), 'G' to Color(0xFF2E8F5B), 't' to Color(0xFF8A4B3A), 'T' to Color(0xFF5C2F35),
    'm' to Color(0xFFA06BD6), 'M' to Color(0xFF6B3FA0), 'y' to Color(0xFFFFE0A3),
)

private val HEROE = listOf(
    "....cccc....", "...cccccc...", "..cwwccwwc..", "..cwkccwkc..", "..cccccccc..", "...acccca...",
    "..aaaaaaaa..", ".cc.aaaa.cc.", ".cc.aaaa.cc.", "....a..a....", "...rr..rr...", "...rr..rr...",
)
private val BICHO = listOf(
    "..m......m..", "...m....m...", "..mmmmmmmm..", ".mmcwmmcwmm.", ".mmkkmmkkmm.",
    "mmmmmmmmmmmm", "mMmmmmmmmmMm", ".MM.MMMM.MM.",
)
private val GEMA = listOf("..www..", ".wcwww.", "wcwwwww", "wwwwwww", ".wwwww.", "..www..", "...w...")

private fun DrawScope.figura(filas: List<String>, x: Float, y: Float, px: Float) {
    filas.forEachIndexed { j, fila ->
        fila.forEachIndexed { i, c ->
            val color = COLORES[c] ?: return@forEachIndexed
            drawRect(color, Offset(x + i * px, y + j * px), Size(px + .6f, px + .6f))
        }
    }
}

/** El personaje de Arcadelia: 12 x 12 píxeles de lado `px`. */
fun DrawScope.heroe(x: Float, y: Float, px: Float) = figura(HEROE, x, y, px)

private fun DrawScope.isla(x: Float, y: Float, bloques: Int, px: Float) {
    val ancho = bloques * 4
    for (i in 0 until ancho) {
        drawRect(COLORES.getValue('g'), Offset(x + i * px, y), Size(px + .6f, px * 1.6f))
        drawRect(COLORES.getValue('G'), Offset(x + i * px, y + px * 1.5f), Size(px + .6f, px * (1f + (i % 3 == 0).compareTo(false))))
    }
    for (fila in 0 until 4) {
        val margen = fila * 2 + 1
        for (i in margen until ancho - margen) {
            val c = if ((i + fila) % 4 == 0) 'T' else 't'
            drawRect(COLORES.getValue(c), Offset(x + i * px, y + px * (2.5f + fila * 1.5f)), Size(px + .6f, px * 1.5f + .6f))
        }
    }
}

/** Atardecer de píxeles con islas flotantes, gemas y criaturas, siempre en movimiento. */
@Composable
fun Cielo(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition()
    val fase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(4200, easing = LinearEasing)))
    val deriva by t.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart))
    val estrellas = remember { Random(7).let { r -> List(70) { Offset(r.nextFloat(), r.nextFloat()) } } }
    Canvas(modifier.clipToBounds()) {
        val px = floor(size.width / 130f).coerceAtLeast(2f)
        drawRect(
            Brush.verticalGradient(
                listOf(0xFF0D1B3A, 0xFF1B2559, 0xFF33306F, 0xFF5D3A7D, 0xFF97497D, 0xFFCF5F70, 0xFFF08561, 0xFFFBB06A)
                    .map { Color(it) },
            ),
        )
        estrellas.forEachIndexed { i, e ->
            val brillo = .2f + .7f * (sin(fase * (1 + i % 3) + i) + 1) / 2
            drawRect(Crema.copy(alpha = brillo), Offset(e.x * size.width, e.y * size.height * .5f), Size(px * .8f, px * .8f))
        }
        // Sol poniente: un disco de píxeles que se abre en franjas hacia abajo.
        val radio = floor(size.height * .2f / px) * px
        val centro = Offset(size.width * .5f, size.height * .72f)
        var dy = -radio
        var fila = 0
        while (dy < radio * .8f) {
            val hueco = dy > 0 && fila % (if (dy > radio * .4f) 2 else 4) == 0
            if (!hueco) {
                val y = dy + px / 2
                val medio = floor(kotlin.math.sqrt((radio * radio - y * y).coerceAtLeast(0f)) / px) * px
                val color = lerp(Color(0xFFFFE9B0), Color(0xFFFF9A5C), (dy + radio) / (radio * 1.8f))
                drawRect(color, Offset(centro.x - medio, centro.y + dy), Size(medio * 2, px + .6f))
            }
            dy += px
            fila++
        }
        // Nubes que cruzan.
        for (n in 0 until 3) {
            val x = ((deriva + n * .37f) % 1f) * (size.width * 1.4f) - size.width * .2f
            val y = size.height * (.3f + n * .17f)
            drawRect(Crema.copy(alpha = .14f), Offset(x, y), Size(px * 22, px * 3))
            drawRect(Crema.copy(alpha = .14f), Offset(x + px * 5, y - px * 3), Size(px * 12, px * 3))
        }
        val flota = sin(fase) * px * 2
        val otra = sin(fase + 2.2f) * px * 2
        val baja = size.height * .74f
        isla(size.width * .04f, baja + flota, 9, px)
        figura(HEROE, size.width * .13f, baja + flota - px * 12, px)
        isla(size.width * .62f, size.height * .63f + otra, 8, px)
        figura(BICHO, size.width * .70f, size.height * .63f + otra - px * 8 - kotlin.math.abs(sin(fase * 2)) * px * 4, px)
        figura(GEMA, size.width * .36f, size.height * .56f + sin(fase * 2 + 1) * px * 2, px)
        figura(GEMA, size.width * .88f, size.height * .36f + sin(fase * 2 + 3) * px * 2, px * .8f)
    }
}
