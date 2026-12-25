package cl.kadmiel.arcadelia

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class OpcionMenu(val texto: String, val activa: Boolean = true, val accion: () -> Unit)

@Composable
fun Partida(
    juego: Juego,
    aspecto: Float,
    conMandoFisico: Boolean,
    menu: Boolean,
    opciones: List<OpcionMenu>,
    elegida: Int,
    aviso: String?,
    abrirMenu: () -> Unit,
    tocar: () -> Unit,
    alCambiar: (Int) -> Unit,
    imagen: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.displayCutout)) {
        val densidad = LocalDensity.current
        val ancho = constraints.maxWidth.toFloat()
        val alto = constraints.maxHeight.toFloat()
        val vertical = alto > ancho
        // En vertical el juego va arriba; en horizontal, al centro y con los botones encima.
        val margenArriba = if (vertical) with(densidad) { 56.dp.toPx() } else 0f
        val anchoImagen = if (vertical) ancho else minOf(ancho, alto * aspecto)
        val altoImagen = if (vertical) minOf(ancho / aspecto, alto * .58f) else anchoImagen / aspecto
        val medidaX = with(densidad) { minOf(anchoImagen, altoImagen * aspecto).toDp() }
        val medidaY = with(densidad) { altoImagen.toDp() }

        if (vertical) Canvas(Modifier.fillMaxSize()) {
            drawRect(Noche, Offset(0f, margenArriba + altoImagen), Size(size.width, size.height - margenArriba - altoImagen))
            drawRect(Coral, Offset(0f, margenArriba + altoImagen), Size(size.width / 3, 3.dp.toPx()))
            drawRect(Ambar, Offset(size.width / 3, margenArriba + altoImagen), Size(size.width / 3, 3.dp.toPx()))
            drawRect(Cian, Offset(size.width * 2 / 3, margenArriba + altoImagen), Size(size.width / 3, 3.dp.toPx()))
        }
        Box(
            Modifier.align(if (vertical) Alignment.TopCenter else Alignment.Center)
                .padding(top = with(densidad) { margenArriba.toDp() }),
        ) { imagen(Modifier.size(medidaX, medidaY)) }

        if (!conMandoFisico) {
            MandoTactil(margenArriba + altoImagen, alCambiar)
        } else {
            // Un toque en la pantalla devuelve los botones táctiles.
            Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = tocar))
        }

        Box(
            Modifier.align(Alignment.TopStart).padding(8.dp).size(42.dp).clip(CircleShape)
                .background(NocheClara.copy(alpha = .75f)).clickable(onClick = abrirMenu),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(18.dp)) {
                for (i in 0..2) drawRect(Crema, Offset(0f, size.height * (.14f + i * .31f)), Size(size.width, size.height * .12f))
            }
        }
        if (vertical) Texto(juego.nombre, 15.sp, Crema.copy(alpha = .8f), titulo = true, modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp))

        AnimatedVisibility(aviso != null, Modifier.align(Alignment.TopCenter).padding(top = 64.dp), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.clip(RoundedCornerShape(30.dp)).background(Crema).padding(horizontal = 18.dp, vertical = 8.dp)) {
                Texto(aviso.orEmpty(), 14.sp, Noche)
            }
        }

        AnimatedVisibility(menu, enter = fadeIn() + scaleIn(initialScale = .96f), exit = fadeOut()) {
            Box(
                Modifier.fillMaxSize().background(Noche.copy(alpha = .86f)).clickable(interactionSource = null, indication = null) {},
                contentAlignment = Alignment.Center,
            ) {
                val forma = RoundedCornerShape(24.dp)
                // En horizontal hay poco alto: las opciones van en dos columnas.
                val columnas = if (vertical) 1 else 2
                Column(
                    Modifier.padding(16.dp).widthIn(max = if (vertical) 360.dp else 560.dp).clip(forma).background(Noche)
                        .border(1.dp, Crema.copy(alpha = .15f), forma).verticalScroll(rememberScrollState()).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Texto("En pausa", 24.sp, titulo = true, modifier = Modifier.fillMaxWidth(), centrado = true)
                    opciones.withIndex().chunked(columnas).forEach { grupo ->
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            grupo.forEach { (i, o) ->
                                BotonArcade(
                                    o.texto, Modifier.weight(1f), principal = i == 0,
                                    elegido = conMandoFisico && i == elegida, activo = o.activa, alPulsar = o.accion,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
