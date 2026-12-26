package cl.kadmiel.arcadelia

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ALTO_BARRA = 38.dp

/**
 * La barra de título, con los colores de Arcadelia en lugar de la del sistema. En pantalla
 * completa aparece al llevar el ratón al borde de arriba.
 */
@Composable
fun BarraTitulo(
    completa: Boolean,
    maximizada: Boolean,
    minimizar: () -> Unit,
    pantallaCompleta: () -> Unit,
    maximizar: () -> Unit,
    cerrar: () -> Unit,
) {
    val alDoble by rememberUpdatedState(maximizar)
    Box(
        Modifier.fillMaxWidth().height(ALTO_BARRA)
            .background(Brush.horizontalGradient(listOf(NocheClara, Noche, Noche)))
            // Mira el doble clic sin quedarse con el clic: si lo consume, la ventana no se puede arrastrar.
            .pointerInput(Unit) {
                var antes = 0L
                awaitEachGesture {
                    val ahora = awaitFirstDown().uptimeMillis
                    antes = if (ahora - antes < viewConfiguration.doubleTapTimeoutMillis) 0L.also { alDoble() } else ahora
                }
            },
    ) {
        Row(Modifier.fillMaxHeight().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            // El logo: una cruz de control.
            Canvas(Modifier.size(16.dp)) {
                val t = size.width / 3
                drawRect(Coral, Offset(t, 0f), Size(t, size.height))
                drawRect(Coral, Offset(0f, t), Size(size.width, t))
                drawRect(Ambar, Offset(t, t), Size(t, t))
            }
            Spacer(Modifier.width(10.dp))
            Texto("ARCADELIA", 13.sp, Crema.copy(alpha = .85f), titulo = true)
        }
        Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight()) {
            BotonBarra(minimizar) { c -> drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx()) }
            BotonBarra(pantallaCompleta) { c -> esquinas(c, completa) }
            if (!completa) BotonBarra(maximizar) { c ->
                val trazo = Stroke(1.5.dp.toPx())
                if (maximizada) {
                    val l = size.width * .72f
                    drawRect(c, Offset(0f, size.height - l), Size(l, l), style = trazo)
                    drawLine(c, Offset(size.width - l, 0f), Offset(size.width, 0f), trazo.width)
                    drawLine(c, Offset(size.width, 0f), Offset(size.width, l), trazo.width)
                } else drawRect(c, style = trazo)
            }
            BotonBarra(cerrar, Color(0xFFE5484D)) { c ->
                drawLine(c, Offset.Zero, Offset(size.width, size.height), 1.5.dp.toPx())
                drawLine(c, Offset(size.width, 0f), Offset(0f, size.height), 1.5.dp.toPx())
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.5.dp).background(Brush.horizontalGradient(listOf(Coral, Ambar, Cian))))
    }
}

/** En pantalla completa, el botón que aparece al llevar el ratón a una esquina de arriba. */
@Composable
fun BotonSalirCompleta(modifier: Modifier, alPulsar: () -> Unit) {
    val toque = remember { MutableInteractionSource() }
    val encima by toque.collectIsHoveredAsState()
    val forma = RoundedCornerShape(30.dp)
    Row(
        modifier.clip(forma).background(if (encima) NocheClara else Noche.copy(alpha = .92f))
            .border(if (encima) 2.dp else 1.dp, if (encima) Cian else Crema.copy(alpha = .35f), forma)
            .hoverable(toque).clickable(interactionSource = toque, indication = null, onClick = alPulsar)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(Modifier.size(13.dp)) { esquinas(Ambar, true) }
        Texto("Salir de pantalla completa", 14.sp)
    }
}

/** Cuatro esquinas: hacia afuera para agrandar, hacia adentro para volver. */
private fun DrawScope.esquinas(color: Color, adentro: Boolean) {
    val l = size.width * .32f
    for (x in listOf(0f, size.width)) for (y in listOf(0f, size.height)) {
        val hx = if (x == 0f) l else -l
        val hy = if (y == 0f) l else -l
        val punta = if (adentro) Offset(x + hx, y + hy) else Offset(x, y)
        val dx = if (adentro) -hx else hx
        val dy = if (adentro) -hy else hy
        drawLine(color, punta, punta + Offset(dx, 0f), 1.5.dp.toPx())
        drawLine(color, punta, punta + Offset(0f, dy), 1.5.dp.toPx())
    }
}

@Composable
private fun BotonBarra(alPulsar: () -> Unit, color: Color = Color(0xFF24407F), dibujo: DrawScope.(Color) -> Unit) {
    val toque = remember { MutableInteractionSource() }
    val encima by toque.collectIsHoveredAsState()
    val fondo by animateColorAsState(if (encima) color else color.copy(alpha = 0f))
    Box(
        Modifier.width(46.dp).fillMaxHeight().background(fondo).hoverable(toque)
            .clickable(interactionSource = toque, indication = null, onClick = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(11.dp)) { dibujo(Crema) }
    }
}
