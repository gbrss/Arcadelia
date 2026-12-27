package cl.kadmiel.arcadelia

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Dónde va cada botón según el tamaño de la pantalla. `altoImagen` es lo que ocupa el juego en vertical. */
class Disposicion(ancho: Float, alto: Float, altoImagen: Float, val extras: Int = 0) {
    val vertical = alto > ancho
    val cruz: Offset
    val radioCruz: Float
    var a: Offset private set
    var b: Offset private set
    val radio: Float
    val select: Offset
    val start: Offset
    val pastilla: Size
    /** Solo en las consolas que los tienen. */
    val x: Offset
    val y: Offset
    val l: Offset
    val r: Offset

    init {
        if (vertical) {
            val libre = alto - altoImagen
            radioCruz = min(ancho * .2f, libre * .24f)
            radio = radioCruz * if (extras and Boton.DIAMANTE != 0) .4f else .47f
            val medio = altoImagen + libre * .45f
            cruz = Offset(ancho * .27f, medio)
            a = Offset(ancho * .83f, medio - radio * .75f)
            b = Offset(ancho * .63f, medio + radio * .75f)
            pastilla = Size(ancho * .17f, ancho * .065f)
            val abajo = altoImagen + libre * .82f
            select = Offset(ancho * .39f, abajo)
            start = Offset(ancho * .61f, abajo)
        } else {
            radioCruz = alto * .21f
            radio = radioCruz * if (extras and Boton.DIAMANTE != 0) .4f else .46f
            cruz = Offset(alto * .34f, alto * .64f)
            a = Offset(ancho - alto * .2f, alto * .56f)
            b = Offset(ancho - alto * .43f, alto * .72f)
            pastilla = Size(alto * .2f, alto * .08f)
            select = Offset(ancho * .39f, alto * .91f)
            start = Offset(ancho * .61f, alto * .91f)
        }
    }

    init {
        val rombo = extras and Boton.DIAMANTE != 0
        val centro = if (vertical) Offset(ancho * .75f, altoImagen + (alto - altoImagen) * .45f) else Offset(ancho - alto * .34f, alto * .56f)
        val paso = radio * 1.65f
        if (rombo) { a = centro + Offset(paso, 0f); b = centro + Offset(0f, paso) }
        x = centro + Offset(0f, -paso)
        y = centro + Offset(-paso, 0f)
        if (vertical) {
            val libre = alto - altoImagen
            l = Offset(ancho * .13f, altoImagen + libre * .09f)
            r = Offset(ancho * .87f, altoImagen + libre * .09f)
        } else {
            l = Offset(alto * .16f, alto * .22f)
            r = Offset(ancho - alto * .16f, alto * .22f)
        }
    }

    fun botones(p: Offset): Int {
        var m = 0
        val dx = p.x - cruz.x
        val dy = p.y - cruz.y
        val d = hypot(dx, dy)
        if (d > radioCruz * .16f && d < radioCruz * 1.55f) {
            // Ocho direcciones: cada lado cubre 135° y las diagonales se solapan.
            if (dx > abs(dy) * .41f) m = m or Boton.DERECHA
            if (-dx > abs(dy) * .41f) m = m or Boton.IZQUIERDA
            if (dy > abs(dx) * .41f) m = m or Boton.ABAJO
            if (-dy > abs(dx) * .41f) m = m or Boton.ARRIBA
        }
        val da = hypot(p.x - a.x, p.y - a.y)
        val db = hypot(p.x - b.x, p.y - b.y)
        // Entre los dos se pulsan ambos, como al apoyar el pulgar en un mando real.
        // En rombo los botones quedan más juntos, y cada uno cubre un poco menos.
        val alcance = radio * if (extras and Boton.DIAMANTE != 0) 1.2f else 1.4f
        if (da < alcance) m = m or Boton.A
        if (db < alcance) m = m or Boton.B
        if (extras and Boton.X != 0 && hypot(p.x - x.x, p.y - x.y) < alcance) m = m or Boton.X
        if (extras and Boton.Y != 0 && hypot(p.x - y.x, p.y - y.y) < alcance) m = m or Boton.Y
        fun enPastilla(c: Offset) = abs(p.x - c.x) < pastilla.width * .65f && abs(p.y - c.y) < pastilla.height
        if (extras and Boton.L != 0 && enPastilla(l)) m = m or Boton.L
        if (extras and Boton.R != 0 && enPastilla(r)) m = m or Boton.R
        if (enPastilla(select)) m = m or Boton.SELECT
        if (enPastilla(start)) m = m or Boton.START
        return m
    }
}

/** Mando táctil: admite varios dedos a la vez y deslizarlos de un botón a otro. */
@Composable
fun MandoTactil(altoImagen: Float, alCambiar: (Int) -> Unit, modifier: Modifier = Modifier, opacidad: Float? = null, extras: Int = 0) {
    var mascara by remember { mutableIntStateOf(0) }
    val cambiar by rememberUpdatedState(alCambiar)
    val medidor = rememberTextMeasurer()
    val fuente = letras()
    val pulsada by animateFloatAsState(if (mascara != 0) 1f else 0f)
    DisposableEffect(Unit) { onDispose { cambiar(0) } }
    Canvas(
        modifier.fillMaxSize().pointerInput(altoImagen, extras) {
            awaitPointerEventScope {
                while (true) {
                    val evento = awaitPointerEvent()
                    val d = Disposicion(size.width.toFloat(), size.height.toFloat(), altoImagen, extras)
                    var m = 0
                    evento.changes.forEach { if (it.pressed) m = m or d.botones(it.position); it.consume() }
                    if (m != mascara) { mascara = m; cambiar(m) }
                }
            }
        },
    ) {
        val d = Disposicion(size.width, size.height, altoImagen, extras)
        val opaco = opacidad ?: if (d.vertical) 1f else .55f
        val estilo = TextStyle(fontFamily = fuente, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        cruzDireccional(d, mascara, opaco, pulsada)
        redondo(d.a, d.radio, Coral, "A", mascara and Boton.A != 0, opaco, medidor, estilo)
        redondo(d.b, d.radio, Ambar, "B", mascara and Boton.B != 0, opaco, medidor, estilo)
        if (extras and Boton.X != 0) redondo(d.x, d.radio, Cian, "X", mascara and Boton.X != 0, opaco, medidor, estilo)
        if (extras and Boton.Y != 0) redondo(d.y, d.radio, Crema, "Y", mascara and Boton.Y != 0, opaco, medidor, estilo)
        if (extras and Boton.L != 0) pastilla(d.l, d.pastilla, "L", mascara and Boton.L != 0, opaco, medidor, estilo)
        if (extras and Boton.R != 0) pastilla(d.r, d.pastilla, "R", mascara and Boton.R != 0, opaco, medidor, estilo)
        pastilla(d.select, d.pastilla, "SELECT", mascara and Boton.SELECT != 0, opaco, medidor, estilo)
        pastilla(d.start, d.pastilla, "START", mascara and Boton.START != 0, opaco, medidor, estilo)
    }
}

private fun DrawScope.cruzDireccional(d: Disposicion, m: Int, opaco: Float, pulsada: Float) {
    val r = d.radioCruz
    val g = r * .66f
    val c = d.cruz
    drawCircle(Cian.copy(alpha = (.10f + .08f * pulsada) * opaco), r * 1.22f, c)
    drawCircle(Cian.copy(alpha = .35f * opaco), r * 1.22f, c, style = Stroke(r * .025f))
    val esquina = CornerRadius(r * .14f)
    val base = NocheClara.copy(alpha = opaco)
    drawRoundRect(base, Offset(c.x - g / 2, c.y - r), Size(g, r * 2), esquina)
    drawRoundRect(base, Offset(c.x - r, c.y - g / 2), Size(r * 2, g), esquina)
    listOf(Boton.ARRIBA to Offset(0f, -1f), Boton.ABAJO to Offset(0f, 1f), Boton.IZQUIERDA to Offset(-1f, 0f), Boton.DERECHA to Offset(1f, 0f))
        .forEach { (bit, v) ->
            val centro = Offset(c.x + v.x * r * .67f, c.y + v.y * r * .67f)
            val on = m and bit != 0
            if (on) drawRoundRect(Cian.copy(alpha = .9f), Offset(centro.x - g / 2, centro.y - g / 2), Size(g, g), esquina)
            val lado = Offset(-v.y, v.x) * (r * .12f)
            val flecha = Path().apply {
                val punta = centro + v * (r * .12f)
                val base = centro - v * (r * .06f)
                moveTo(punta.x, punta.y)
                lineTo(base.x + lado.x, base.y + lado.y)
                lineTo(base.x - lado.x, base.y - lado.y)
                close()
            }
            drawPath(flecha, (if (on) Noche else Crema).copy(alpha = if (on) 1f else .8f * opaco))
        }
}

private fun DrawScope.redondo(
    c: Offset, r: Float, color: Color, letra: String, on: Boolean, opaco: Float, medidor: TextMeasurer, estilo: TextStyle,
) {
    drawCircle(color.copy(alpha = if (on) .45f else .16f * opaco), r * (if (on) 1.38f else 1.2f), c)
    drawCircle(Color.Black.copy(alpha = .3f * opaco), r, c + Offset(0f, r * .12f))
    val centro = if (on) c + Offset(0f, r * .08f) else c
    drawCircle(color.copy(alpha = if (on) 1f else .9f * opaco), r, centro)
    drawCircle(Color.White.copy(alpha = .18f * opaco), r * .72f, centro - Offset(0f, r * .12f))
    val t = medidor.measure(letra, estilo.copy(color = Noche, fontSize = (r * .8f / density / fontScale).sp))
    drawText(t, topLeft = centro - Offset(t.size.width / 2f, t.size.height / 2f))
}

private fun DrawScope.pastilla(
    c: Offset, s: Size, texto: String, on: Boolean, opaco: Float, medidor: TextMeasurer, estilo: TextStyle,
) {
    val origen = c - Offset(s.width / 2, s.height / 2)
    drawRoundRect(if (on) Cian else NocheClara.copy(alpha = opaco), origen, s, CornerRadius(s.height / 2))
    drawRoundRect(Crema.copy(alpha = .3f * opaco), origen, s, CornerRadius(s.height / 2), style = Stroke(2f))
    val t = medidor.measure(texto, estilo.copy(color = if (on) Noche else Crema.copy(alpha = opaco), fontSize = (s.height * .42f / density / fontScale).sp))
    drawText(t, topLeft = c - Offset(t.size.width / 2f, t.size.height / 2f))
}
