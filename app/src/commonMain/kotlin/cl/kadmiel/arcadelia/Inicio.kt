package cl.kadmiel.arcadelia

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.imageResource

@Composable
fun Inicio(hayPartida: (Juego) -> Boolean, jugar: (Juego, continuar: Boolean) -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Noche).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            Cielo(Modifier.fillMaxSize())
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Texto("ARCADELIA", 40.sp, titulo = true)
                Texto("Tu teléfono es la consola", 15.sp, Ambar)
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(70.dp)
                    .background(Brush.verticalGradient(listOf(Noche.copy(alpha = 0f), Noche))),
            )
        }
        Column(
            Modifier.widthIn(max = 560.dp).navigationBarsPadding().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Texto("Juegos incluidos", 20.sp, titulo = true)
            JUEGOS.forEach { Ficha(it, hayPartida(it), jugar) }
            Tarjeta {
                Texto("Usar como control", 18.sp, titulo = true)
                Texto("Conecta este teléfono a una TV o un PC y úsalo como joystick. Llega en la próxima etapa.", 14.sp, Crema.copy(alpha = .7f))
            }
            Texto(
                "Juegos libres de Damian Yerrick · Núcleo FCEUmm · Arcadelia es software libre (GPL-3.0)\nKadmiel Software",
                12.sp, Crema.copy(alpha = .45f), centrado = true, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Tarjeta(contenido: @Composable ColumnScope.() -> Unit) {
    val forma = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(forma).background(NocheClara.copy(alpha = .7f))
            .border(1.dp, Crema.copy(alpha = .12f), forma).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = contenido,
    )
}

@Composable
private fun Ficha(juego: Juego, hayPartida: Boolean, jugar: (Juego, Boolean) -> Unit) {
    val zoom by rememberInfiniteTransition().animateFloat(
        1f, 1.09f, infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    Tarjeta {
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(14.dp))) {
            Image(
                imageResource(juego.imagen), juego.nombre,
                Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom },
                contentScale = ContentScale.Crop, filterQuality = FilterQuality.None,
            )
        }
        Texto(juego.nombre, 20.sp, titulo = true)
        Texto(juego.resumen, 14.sp, Crema.copy(alpha = .75f))
        Texto("${juego.jugadores} · ${juego.autor} · ${juego.licencia}", 12.sp, Cian)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (hayPartida) {
                BotonArcade("Continuar", Modifier.weight(1f), principal = true) { jugar(juego, true) }
                BotonArcade("Desde cero", Modifier.weight(1f)) { jugar(juego, false) }
            } else {
                BotonArcade("Jugar aquí", Modifier.weight(1f), principal = true) { jugar(juego, false) }
            }
        }
    }
}
