package cl.kadmiel.arcadelia

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.imageResource

@Composable
fun Inicio(c: Consola, p: Plataforma) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Noche)) {
        // En una TV o un computador la sala va al costado, siempre a la vista.
        val ancha = maxWidth >= 760.dp && maxWidth > maxHeight
        // Cuántas tarjetas de consola caben a lo ancho.
        val util = minOf(maxWidth - if (ancha && c.sala != null) 330.dp else 0.dp, if (ancha) 780.dp else 560.dp) - 36.dp
        val columnas = (util / 160.dp).toInt().coerceIn(2, 4)
        SideEffect { c.juegosEnFila = ancha; c.columnasConsolas = columnas }
        Row(Modifier.fillMaxSize()) {
            key(c.abierta) {
                val consola = c.abierta
                if (consola == null) Lista(c, p, ancha, columnas, Modifier.weight(1f).fillMaxHeight())
                else PantallaConsola(c, p, consola, ancha, Modifier.weight(1f).fillMaxHeight())
            }
            if (ancha && c.sala != null) Column(
                Modifier.width(330.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),
            ) { SalaPanel(c) }
        }
    }
}

@Composable
private fun Lista(c: Consola, p: Plataforma, ancha: Boolean, columnas: Int, modifier: Modifier) {
    // Mientras el inicio está a la vista, se fija de vez en cuando si hay una versión nueva.
    LaunchedEffect(Unit) { while (true) { c.novedad.revisar(); delay(30 * 60_000L) } }
    LaunchedEffect(Unit) { c.revisarPropios() }
    val elegido = if (c.navegando) c.elementos().getOrNull(c.foco)?.first else null
    Column(modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(if (ancha) 220.dp else 300.dp)) {
            Cielo(Modifier.fillMaxSize())
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = if (ancha) 26.dp else 50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Texto("ARCADELIA", 40.sp, titulo = true)
                Texto(if (p.esPantalla) "Tu pantalla, tus teléfonos como control" else "Tu teléfono es la consola", 15.sp, Ambar)
            }
            BotonOpciones(elegido == "opciones", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp)) { c.ajustes.abrir() }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(70.dp)
                    .background(Brush.verticalGradient(listOf(Noche.copy(alpha = 0f), Noche))),
            )
        }
        Column(
            Modifier.widthIn(max = if (ancha) 780.dp else 560.dp).navigationBarsPadding().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            NovedadTarjeta(c.novedad, p, elegido == "actualizar")
            if (!ancha && c.sala != null) SalaPanel(c)
            Texto("Consolas", 20.sp, titulo = true)
            Consolas(c, columnas, elegido)
            AgregarJuegos(c, p, elegido == "agregar")
            if (!p.esPantalla) Tarjeta {
                Texto("Jugar en grupo", 18.sp, titulo = true)
                Texto("Abre una sala en este equipo y que otros teléfonos sean los controles.", 14.sp, Crema.copy(alpha = .7f))
                BotonArcade(
                    if (c.sala == null) "Crear sala" else "Cerrar sala", Modifier.fillMaxWidth(),
                    principal = c.sala == null, elegido = elegido == "sala", alPulsar = c::alternarSala,
                )
            }
            if (p.puedeSerControl) Tarjeta {
                Texto("Usar como control", 18.sp, titulo = true)
                Texto("Conecta este teléfono a una TV o un PC y úsalo como joystick.", 14.sp, Crema.copy(alpha = .7f))
                BotonArcade("Conectar a una sala", Modifier.fillMaxWidth(), elegido = elegido == "control", alPulsar = c::entrarComoControl)
            }
            PieVersion(c.novedad, p.version, elegido == "buscar")
            Texto(
                "Juegos incluidos de Damian Yerrick · Núcleos libres FCEUmm, Gambatte, mGBA, Stella, ProSystem, Handy, Beetle y Geolith\nArcadelia es software libre (GPL-3.0) · Kadmiel Software",
                12.sp, Crema.copy(alpha = .45f), centrado = true, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
internal fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    val forma = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxWidth().clip(forma).background(NocheClara.copy(alpha = .7f))
            .border(1.dp, Crema.copy(alpha = .12f), forma).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = contenido,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Ficha(juego: Juego, hayPartida: Boolean, elegido: String?, jugar: (Juego, Boolean) -> Unit) {
    // Al recorrer con un joystick, la lista se desplaza hasta lo elegido.
    val vista = remember { BringIntoViewRequester() }
    val aqui = elegido?.substringAfter(':') == juego.id
    LaunchedEffect(elegido) { if (aqui) vista.bringIntoView() }
    val zoom by rememberInfiniteTransition().animateFloat(
        1f, 1.09f, infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    Tarjeta(Modifier.bringIntoViewRequester(vista)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(14.dp))) {
            Image(
                imageResource(juego.imagen!!), juego.nombre,
                Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom },
                contentScale = ContentScale.Crop, filterQuality = FilterQuality.None,
            )
        }
        Texto(juego.nombre, 20.sp, titulo = true)
        Texto(juego.resumen, 14.sp, Crema.copy(alpha = .75f))
        Texto("${juego.jugadores} · ${juego.autor} · ${juego.licencia}", 12.sp, Cian)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (hayPartida) {
                BotonArcade("Continuar", Modifier.weight(1f), principal = true, elegido = aqui && elegido?.startsWith("continuar") == true) { jugar(juego, true) }
                BotonArcade("Desde cero", Modifier.weight(1f), elegido = aqui && elegido?.startsWith("jugar") == true) { jugar(juego, false) }
            } else {
                BotonArcade("Jugar aquí", Modifier.weight(1f), principal = true, elegido = aqui) { jugar(juego, false) }
            }
        }
    }
}
