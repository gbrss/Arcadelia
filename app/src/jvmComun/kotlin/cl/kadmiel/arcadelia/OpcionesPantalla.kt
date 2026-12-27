package cl.kadmiel.arcadelia

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.jetbrains.compose.resources.imageResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.kadmiel.arcadelia.Ajustes.Pagina
import kotlinx.coroutines.delay

/** El botón de opciones del inicio. */
@Composable
fun BotonOpciones(elegido: Boolean, modifier: Modifier, alPulsar: () -> Unit) {
    val forma = RoundedCornerShape(30.dp)
    Row(
        modifier.clip(forma).background(Noche.copy(alpha = .75f))
            .border(if (elegido) 3.dp else 1.dp, if (elegido) Cian else Crema.copy(alpha = .3f), forma)
            .clickable(onClick = alPulsar).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Tres perillas.
        Canvas(Modifier.size(16.dp)) {
            for ((i, x) in listOf(.7f, .3f, .6f).withIndex()) {
                val y = size.height * (.15f + i * .35f)
                drawLine(Crema.copy(alpha = .6f), Offset(0f, y), Offset(size.width, y), 1.6.dp.toPx())
                drawCircle(Ambar, 2.6.dp.toPx(), Offset(size.width * x, y))
            }
        }
        Texto("Opciones", 14.sp)
    }
}

/** El menú de opciones, encima del inicio o del juego en pausa. */
@Composable
fun OpcionesPantalla(c: Consola, p: Plataforma) {
    val a = c.ajustes
    AnimatedVisibility(a.abierto, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().background(Noche).clickable(interactionSource = null, indication = null) {}) {
            Cielo(Modifier.fillMaxWidth().height(260.dp))
            Box(Modifier.fillMaxWidth().height(260.dp).background(Brush.verticalGradient(listOf(Noche.copy(alpha = .35f), Noche))))
            AnimatedContent(
                a.pagina, Modifier.fillMaxSize(),
                transitionSpec = { (fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 24 }) togetherWith fadeOut(tween(90)) },
            ) { q ->
                if (q != null) Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(horizontal = 18.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Texto(q.titulo, 28.sp, titulo = true, centrado = true, modifier = Modifier.padding(bottom = 10.dp))
                    when (q) {
                        is Pagina.Probar -> Prueba(a, p, q.id)
                        is Pagina.Asignar -> Pregunta(a, p, q)
                        else -> {
                            if (q is Pagina.Ayuda) Consejos()
                            if (q is Pagina.Graficos) VistaPrevia(a.graficos)
                            if (q is Pagina.Joystick && a.conectado(q.id)) DibujoMando(a.iluminados(q.id), 0, Modifier.widthIn(max = 300.dp).fillMaxWidth())
                            // La página que se va no se dibuja con las líneas de la que llega.
                            if (q === a.pagina) a.filas().forEachIndexed { i, f ->
                                val elegida = c.navegando && i == a.foco
                                if (q is Pagina.Version && i == 0) Box(Modifier.widthIn(max = 620.dp)) { NovedadTarjeta(c.novedad, p, elegida) }
                                else Linea(f, elegida) { a.elegir(i) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Linea(f: Fila, elegida: Boolean, alPulsar: () -> Unit) {
    val ancho = Modifier.widthIn(max = 620.dp).fillMaxWidth()
    if (f.accion == null) {
        Texto(f.texto, 14.sp, Crema.copy(alpha = .75f), modifier = ancho.padding(horizontal = 6.dp, vertical = 4.dp))
        return
    }
    val forma = RoundedCornerShape(16.dp)
    val brillo by animateFloatAsState(if (elegida) 1f else 0f, tween(140))
    Row(
        aLaVista(elegida).then(ancho).clip(forma).background(lerp(NocheClara, Color(0xFF24407F), brillo))
            .border(if (elegida) 3.dp else 1.dp, if (elegida) Cian else Crema.copy(alpha = .14f), forma)
            .clickable(onClick = alPulsar).defaultMinSize(minHeight = 54.dp).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Texto(f.texto, 16.sp, modifier = Modifier.weight(1f))
        f.valor?.let { Texto(it, 15.sp, Ambar) }
        if (f.entra) Texto("›", 22.sp, Cian)
    }
}

/** Un juego tal como se verá con lo elegido. */
@Composable
private fun VistaPrevia(g: Graficos) {
    val imagen = imageResource(JUEGOS.first().imagen!!)
    val forma = RoundedCornerShape(18.dp)
    Box(
        Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1.6f).clip(forma).background(Color.Black)
            .border(2.dp, Brush.linearGradient(listOf(Coral, Ambar, Cian)), forma).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val aspecto = g.aspecto.de(Sistema.NES)
        Canvas(if (aspecto == null) Modifier.fillMaxSize() else Modifier.fillMaxHeight().aspectRatio(aspecto, matchHeightConstraintsFirst = true)) {
            dibujarCuadro(imagen, g.copy(exacto = false), IntOffset.Zero, IntSize(imagen.width, imagen.height))
        }
    }
}

/** Qué revisar si un teléfono no logra entrar. */
@Composable
fun Consejos() {
    val forma = RoundedCornerShape(16.dp)
    Column(Modifier.widthIn(max = 620.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CONSEJOS.forEach { (t, d) ->
            Column(Modifier.fillMaxWidth().clip(forma).background(NocheClara.copy(alpha = .8f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto(t, 16.sp, Ambar)
                Texto(d, 14.sp, Crema.copy(alpha = .85f))
            }
        }
    }
}

@Composable
private fun Prueba(a: Ajustes, p: Plataforma, id: Int) {
    val crudo = a.crudo(id)
    DibujoMando(a.iluminados(id), 0, Modifier.widthIn(max = 460.dp).fillMaxWidth())
    Texto(if (crudo.isEmpty()) "Aprieta los botones uno por uno" else crudo.sorted().joinToString(" · ", transform = p::nombreEntrada), 18.sp, Ambar, centrado = true)
    if (a.iluminados(id) and Fisico.MENU != 0) Texto("Abre el menú", 14.sp, Cian)
    Texto("Si uno no se ilumina o se ilumina otro, vuelve y asígnalo. Para salir, mantén cualquiera apretado 2 segundos.", 14.sp, Crema.copy(alpha = .75f), centrado = true, modifier = Modifier.widthIn(max = 460.dp))
    LaunchedEffect(crudo) { if (crudo.isNotEmpty()) { delay(2000); a.volver() } }
    BotonArcade("Volver", Modifier.widthIn(max = 300.dp).fillMaxWidth()) { a.volver() }
}

@Composable
private fun Pregunta(a: Ajustes, p: Plataforma, q: Pagina.Asignar) {
    val d = q.destinos[a.paso.coerceAtMost(q.destinos.lastIndex)]
    var queda by remember(a.paso) { mutableIntStateOf(12) }
    LaunchedEffect(a.paso) { while (queda > 0) { delay(1000); queda-- }; a.saltar() }
    DibujoMando(0, d.bit, Modifier.widthIn(max = 460.dp).fillMaxWidth())
    Texto(if (d == Destino.MENU) "Aprieta el botón que abrirá el menú" else "Aprieta el botón para", 16.sp, Crema.copy(alpha = .8f), centrado = true)
    if (d != Destino.MENU) Texto(d.nombre, 40.sp, Ambar, titulo = true)
    if (q.destinos.size > 1) Texto("${a.paso + 1} de ${q.destinos.size}", 14.sp, Cian)
    Texto("¿No lo tiene? Se salta solo en $queda", 14.sp, Crema.copy(alpha = .6f))
    Row(Modifier.widthIn(max = 460.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BotonArcade("Saltar", Modifier.weight(1f)) { a.saltar() }
        BotonArcade("Cancelar", Modifier.weight(1f)) { a.volver() }
    }
}

/** Un mando de dos botones: ilumina lo apretado y hace latir el que se pide. */
@Composable
private fun DibujoMando(apretados: Int, pedido: Int, modifier: Modifier) {
    val late by rememberInfiniteTransition().animateFloat(.35f, 1f, infiniteRepeatable(tween(520), RepeatMode.Reverse))
    Canvas(modifier.aspectRatio(2.3f)) {
        val u = size.height / 10
        val w = size.width
        fun tono(bit: Int, base: Color, vivo: Color) = when {
            apretados and bit != 0 -> vivo
            pedido and bit != 0 -> lerp(base, vivo, late)
            else -> base
        }
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF24407F), NocheClara)), cornerRadius = CornerRadius(u * 2.2f))
        val borde = if (pedido and Fisico.MENU != 0 || apretados and Fisico.MENU != 0) lerp(Crema.copy(alpha = .2f), Cian, if (pedido != 0) late else 1f) else Crema.copy(alpha = .2f)
        drawRoundRect(borde, cornerRadius = CornerRadius(u * 2.2f), style = Stroke(u * .22f))
        // Cruz
        val c = Offset(w * .2f, size.height / 2)
        val l = u * 1.75f
        val r = CornerRadius(u * .35f)
        val apagado = Color(0xFF0B1634)
        drawRect(apagado, Offset(c.x - l / 2, c.y - l / 2), Size(l, l))
        for ((bit, dx, dy) in listOf(Triple(Boton.ARRIBA, 0, -1), Triple(Boton.ABAJO, 0, 1), Triple(Boton.IZQUIERDA, -1, 0), Triple(Boton.DERECHA, 1, 0)))
            drawRoundRect(tono(bit, apagado, Cian), Offset(c.x - l / 2 + dx * l, c.y - l / 2 + dy * l), Size(l, l), r)
        // Select y Start
        for ((bit, x) in listOf(Boton.SELECT to .41f, Boton.START to .54f))
            drawRoundRect(tono(bit, apagado, Crema), Offset(w * x, size.height * .56f), Size(w * .09f, u * .95f), CornerRadius(u * .5f))
        // Arriba, L y R; y junto a B y A, X e Y.
        for ((bit, x) in listOf(Boton.L to .08f, Boton.R to .8f))
            drawRoundRect(tono(bit, apagado, Crema), Offset(w * x, size.height * .06f), Size(w * .12f, u * .9f), CornerRadius(u * .45f))
        for ((bit, x, y) in listOf(Triple(Boton.Y, .68f, .27f), Triple(Boton.X, .81f, .17f))) {
            drawCircle(tono(bit, apagado, Cian), u * .9f, Offset(w * x, size.height * y))
            drawCircle(Cian, u * .9f, Offset(w * x, size.height * y), style = Stroke(u * .12f))
        }
        // B y A
        for ((bit, x, color) in listOf(Triple(Boton.B, .73f, Ambar), Triple(Boton.A, .875f, Coral))) {
            drawCircle(tono(bit, lerp(color, Noche, .62f), color), u * 1.45f, Offset(w * x, size.height * if (bit == Boton.A) .42f else .58f))
            drawCircle(color, u * 1.45f, Offset(w * x, size.height * if (bit == Boton.A) .42f else .58f), style = Stroke(u * .16f))
        }
    }
}
