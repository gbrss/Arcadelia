package cl.kadmiel.arcadelia

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** La app completa, igual en todos los sistemas. */
@Composable
fun Aplicacion(c: Consola, p: Plataforma) {
    Box(Modifier.fillMaxSize().background(Noche)) {
        val juego = c.juego
        val control = c.control
        when {
            control != null -> PantallaControl(c, control)
            juego == null -> Inicio(c, p)
            else -> Partida(
                juego, c.ajustes.graficos.aspecto.de(juego.sistema), c.sinTactil, c.menu, c.opciones(), c.elegida,
                pie = c.sala?.let { s -> "Sala ${s.codigo}" + (c.direcciones.firstOrNull()?.let { " · $it:${s.puerto}" } ?: "") },
                abrirMenu = c::abrirMenu,
                tocar = { c.conMando = false },
                alCambiar = c::tocado,
                alAcomodar = { c.columnasMenu = it },
                imagen = { p.Imagen(it, c.ajustes.graficos) },
            )
        }
        LaunchedEffect(c.startApretado) {
            // Muchos joysticks no tienen Select ni un botón para el menú.
            if (c.startApretado && c.ajustes.menuConStart) { delay(1000); c.abrirMenu() }
        }
        OpcionesPantalla(c, p)
        LaunchedEffect(c.aviso) { if (c.aviso != null) { delay(2200); c.aviso = null } }
        AnimatedVisibility(
            c.aviso != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
            enter = fadeIn(), exit = fadeOut(),
        ) {
            Box(Modifier.clip(RoundedCornerShape(30.dp)).background(Crema).padding(horizontal = 18.dp, vertical = 8.dp)) {
                Texto(c.aviso.orEmpty(), 14.sp, Noche)
            }
        }
    }
}
