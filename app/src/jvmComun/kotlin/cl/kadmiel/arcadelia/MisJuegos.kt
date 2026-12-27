package cl.kadmiel.arcadelia

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.kadmiel.arcadelia.recursos.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Los juegos que agregó la persona, y el botón para agregar más. */
@Composable
fun MisJuegos(c: Consola, p: Plataforma, elegido: String?) {
    Texto("Mis juegos", 20.sp, titulo = true)
    c.propios.forEach { Cartucho(c, it, elegido) }
    Tarjeta {
        Texto(
            "Agrega tus juegos de " + Sistema.entries.map { it.nombre }.let { it.dropLast(1).joinToString(", ") + " o " + it.last() } +
                ". Sirven sueltos o en .zip. Usa solo juegos que tengas derecho a usar.",
            14.sp, Crema.copy(alpha = .75f),
        )
        BotonArcade("Agregar juegos", Modifier.fillMaxWidth(), principal = c.propios.isEmpty(), elegido = elegido == "agregar", alPulsar = c::agregarJuegos)
        Texto("También puedes copiarlos a: ${p.carpetaJuegos.path}", 11.sp, Crema.copy(alpha = .45f))
    }
    NeoGeo(c, elegido)
}

/** Neo Geo necesita dos cosas que no vienen con la app: su complemento y la BIOS de la consola. */
@Composable
private fun NeoGeo(c: Consola, elegido: String?) {
    val x = c.complemento
    Tarjeta {
        Texto("Neo Geo", 18.sp, titulo = true)
        Texto(
            "Se juega con un complemento, FinalBurn Neo, que no es software libre: su licencia prohíbe venderlo o ganar " +
                "dinero con él. Por eso no viene dentro de Arcadelia.",
            14.sp, Crema.copy(alpha = .75f),
        )
        x.fallo?.let { Texto(it, 14.sp, Ambar) }
        when {
            x.instalado -> Texto("✓ Complemento instalado", 14.sp, Cian)
            x.bajando -> Texto(
                "Descargando ${(x.avance * 100).toInt()} %" + if (x.bytes > 0) " de ${(x.bytes + 500_000) / 1_000_000} MB" else "",
                14.sp, Cian,
            )
            x.disponible -> BotonArcade("Descargar complemento", aLaVista(elegido == "complemento").fillMaxWidth(), principal = true, elegido = elegido == "complemento", alPulsar = x::descargar)
            else -> Texto("El complemento se descarga desde las versiones publicadas de Arcadelia.", 13.sp, Crema.copy(alpha = .6f))
        }
        BotonArcade(
            if (x.verLicencia) "Ocultar licencia" else "Ver licencia",
            aLaVista(elegido == "licencia").fillMaxWidth(), elegido = elegido == "licencia",
        ) { x.verLicencia = !x.verLicencia }
        if (x.verLicencia) Licencia()
        c.notaArchivo?.let { Texto(it, 14.sp, Ambar) }
        if (c.hayBios) Texto("✓ BIOS agregada", 14.sp, Cian)
        else {
            Texto(
                "Además hace falta la BIOS de la consola (neogeo.zip). Es de SNK y Arcadelia no la trae: usa la de tu propia consola.",
                14.sp, Crema.copy(alpha = .75f),
            )
        }
        BotonArcade(
            if (c.hayBios) "Cambiar BIOS" else "Agregar BIOS",
            aLaVista(elegido == "bios").fillMaxWidth(), elegido = elegido == "bios", alPulsar = c::agregarJuegos,
        )
        Texto("Los juegos van en .zip, sin descomprimir y con su nombre original. Agrégalos con «Agregar juegos».", 12.sp, Crema.copy(alpha = .55f))
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
private fun Licencia() {
    val texto by produceState("") { value = Res.readBytes("files/FBNeo-licencia.txt").decodeToString() }
    Texto(texto, 11.sp, Crema.copy(alpha = .6f))
}

/** El color de cada consola, para su carátula. */
private fun colores(s: Sistema) = when (s) {
    Sistema.NES -> Color(0xFFE5484D) to Color(0xFF5B1A2B)
    Sistema.GB -> Color(0xFF9BC53D) to Color(0xFF1F4A33)
    Sistema.GBC -> Color(0xFFB45CFF) to Color(0xFF2B1E6B)
    Sistema.GBA -> Color(0xFF4C7DFF) to Color(0xFF17255C)
    Sistema.PCE -> Color(0xFFFF9F43) to Color(0xFF6B2A12)
    Sistema.A2600 -> Color(0xFFD98E32) to Color(0xFF4A2408)
    Sistema.A7800 -> Color(0xFFC0475F) to Color(0xFF3A1030)
    Sistema.LYNX -> Color(0xFFE8B931) to Color(0xFF4D3A05)
    Sistema.NGP -> Color(0xFF2EC4B6) to Color(0xFF0B3D46)
    Sistema.WS -> Color(0xFF8FA3C8) to Color(0xFF27324F)
    Sistema.NEOGEO -> Color(0xFFFFC83D) to Color(0xFF7A1F1F)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cartucho(c: Consola, j: Juego, elegido: String?) {
    val vista = remember { BringIntoViewRequester() }
    val aqui = elegido?.substringAfter(':') == j.id
    fun marcado(que: String) = aqui && elegido?.startsWith("$que:") == true
    LaunchedEffect(elegido) { if (aqui) vista.bringIntoView() }
    // Un reflejo que cruza la carátula de vez en cuando.
    val brillo by rememberInfiniteTransition().animateFloat(
        -1f, 3f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
    )
    val (claro, oscuro) = colores(j.sistema)
    Tarjeta(Modifier.bringIntoViewRequester(vista)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(claro, oscuro)))
                    .drawWithContent {
                        drawContent()
                        val x = size.width * brillo
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = .28f), Color.Transparent),
                                start = Offset(x - size.width * .5f, 0f), end = Offset(x, size.height * .5f),
                            ),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Texto(j.nombre.filter { it.isLetterOrDigit() }.take(2).uppercase(), 28.sp, Crema, titulo = true)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto(j.nombre, 18.sp, titulo = true)
                Texto(j.sistema.nombre, 13.sp, Cian)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (c.hayPartida(j)) {
                BotonArcade("Continuar", Modifier.weight(1f), principal = true, elegido = marcado("continuar")) { c.jugar(j, true) }
                BotonArcade("Desde cero", Modifier.weight(1f), elegido = marcado("jugar")) { c.jugar(j, false) }
            } else {
                BotonArcade("Jugar", Modifier.weight(1f), principal = true, elegido = marcado("jugar")) { c.jugar(j, false) }
            }
            BotonArcade(if (c.porQuitar == j.id) "¿Seguro?" else "Quitar", Modifier.weight(.7f), elegido = marcado("quitar")) { c.quitar(j) }
        }
    }
}
