package cl.kadmiel.arcadelia

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlin.math.sin

/** Al recorrer con un joystick, la lista se desplaza hasta lo elegido. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun aLaVista(elegido: Boolean): Modifier {
    val vista = remember { BringIntoViewRequester() }
    LaunchedEffect(elegido) { if (elegido) vista.bringIntoView() }
    return Modifier.bringIntoViewRequester(vista)
}

/** Aviso de versión nueva en el inicio, con todo el proceso en la misma tarjeta. */
@Composable
fun NovedadTarjeta(n: Novedad, p: Plataforma, elegido: Boolean) {
    val nueva = n.nueva ?: return
    val brillo by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Reverse))
    val forma = RoundedCornerShape(22.dp)
    Column(
        aLaVista(elegido).fillMaxWidth().clip(forma)
            .background(Brush.linearGradient(listOf(NocheClara, lerp(NocheClara, Coral, .28f))))
            .border(2.dp, Brush.linearGradient(listOf(lerp(Coral, Ambar, brillo), lerp(Ambar, Coral, brillo))), forma).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Canvas(Modifier.size(54.dp)) {
                val px = size.width / 14
                heroe(px, px * 2 - kotlin.math.abs(sin(brillo * 6.28f)) * px * 2, px)
            }
            Column(Modifier.weight(1f)) {
                Texto("Nueva versión ${nueva.version}", 19.sp, titulo = true)
                if (nueva.resumen.isNotEmpty()) Texto(nueva.resumen, 14.sp, Crema.copy(alpha = .8f))
            }
        }
        n.fallo?.let { Texto(it, 14.sp, Ambar) }
        if (n.paso == Novedad.Paso.BAJANDO) {
            Texto("Descargando ${(n.avance * 100).toInt()} % de ${megas(nueva.bytes)}", 14.sp, Cian)
            BarraPixeles(n.avance, Modifier.fillMaxWidth().height(22.dp))
        } else {
            if (n.paso == Novedad.Paso.LISTA && n.fallo == null) Texto(
                if (p.sistema == "Android") "Descarga lista. Confirma la instalación cuando Android lo pida; la primera vez hay que permitir instalar desde Arcadelia."
                else "Descarga lista. Arcadelia se cerrará unos segundos y volverá a abrirse.",
                14.sp, Crema.copy(alpha = .8f),
            )
            BotonArcade(
                when {
                    n.paso == Novedad.Paso.INSTALANDO -> "Instalando…"
                    n.paso == Novedad.Paso.LISTA && p.sistema == "Android" -> "Instalar"
                    n.paso == Novedad.Paso.LISTA -> "Reiniciar y actualizar"
                    n.fallo != null -> "Reintentar"
                    else -> "Actualizar (${megas(nueva.bytes)})"
                },
                Modifier.widthIn(max = 420.dp).fillMaxWidth(), principal = true, elegido = elegido,
                activo = n.paso != Novedad.Paso.INSTALANDO, alPulsar = n::seguir,
            )
            Texto("Tus partidas se conservan.", 12.sp, Crema.copy(alpha = .55f))
        }
    }
}

private fun megas(bytes: Long) = "${(bytes + 500_000) / 1_000_000} MB"

/** La descarga, contada por el héroe que corre sobre los bloques. */
@Composable
private fun BarraPixeles(avance: Float, modifier: Modifier) {
    val suave by animateFloatAsState(avance, tween(300, easing = LinearEasing))
    val paso by rememberInfiniteTransition().animateFloat(0f, 6.283f, infiniteRepeatable(tween(500, easing = LinearEasing)))
    Canvas(modifier) {
        val bloque = size.height * .42f
        val cuantos = floor(size.width / (bloque * 1.25f)).toInt().coerceAtLeast(1)
        val ancho = size.width / cuantos
        val y = size.height - bloque
        for (i in 0 until cuantos) {
            val lleno = (i + 1f) / cuantos <= suave + .001f
            drawRect(
                if (lleno) lerp(Coral, Ambar, i / cuantos.toFloat()) else Crema.copy(alpha = .13f),
                Offset(i * ancho, y), Size(ancho * .82f, bloque),
            )
        }
        val px = size.height * .58f / 12
        heroe((suave * size.width - px * 6).coerceIn(0f, size.width - px * 12), kotlin.math.abs(sin(paso)) * -px, px)
    }
}

/** Al pie del inicio: la versión instalada y un toque para buscar otra. */
@Composable
fun PieVersion(n: Novedad, version: String, elegido: Boolean) {
    if (!n.disponible) return
    val forma = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            aLaVista(elegido).clip(forma).border(if (elegido) 3.dp else 1.dp, if (elegido) Cian else Crema.copy(alpha = .14f), forma)
                .clickable { n.buscar(pedido = true) }.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Texto("Versión $version", 13.sp, Crema.copy(alpha = .7f))
            Texto(if (n.buscando) "Buscando…" else "Buscar actualizaciones", 13.sp, Cian)
        }
    }
}
