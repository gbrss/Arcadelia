package cl.kadmiel.arcadelia

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.kadmiel.arcadelia.recursos.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Las tarjetas de todas las consolas, con cuántos juegos tiene cada una. */
@Composable
fun Consolas(c: Consola, columnas: Int, elegido: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Sistema.consolas.chunked(columnas).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fila.forEach { Box(Modifier.weight(1f)) { TarjetaConsola(c, it, elegido == "consola:${it.name}") } }
                repeat(columnas - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TarjetaConsola(c: Consola, s: Sistema, elegida: Boolean) {
    val juegos = c.juegosDe(s.nombre).size
    val forma = RoundedCornerShape(20.dp)
    // Al pasar el joystick por encima, la tarjeta crece un poco.
    val escala by animateFloatAsState(if (elegida) 1.05f else 1f)
    Column(
        aLaVista(elegida).fillMaxWidth().graphicsLayer { scaleX = escala; scaleY = escala }.clip(forma)
            .background(NocheClara.copy(alpha = .7f))
            .border(if (elegida) 3.dp else 1.dp, if (elegida) Cian else Crema.copy(alpha = .12f), forma)
            .clickable { c.abrirConsola(s.nombre) },
    ) {
        Portada(s, Modifier.fillMaxWidth().height(92.dp))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Texto(s.nombre, 15.sp, titulo = true)
            val falta = s.bios != null && !c.hayBios && juegos > 0
            Texto(
                if (falta) "Falta la BIOS" else when (juegos) { 0 -> "Sin juegos"; 1 -> "1 juego"; else -> "$juegos juegos" },
                12.sp, if (falta) Ambar else if (juegos == 0) Crema.copy(alpha = .45f) else Cian,
            )
        }
    }
}

/** El color de la consola con su silueta flotando y un reflejo que la cruza. */
@Composable
private fun Portada(s: Sistema, modifier: Modifier) {
    val vida = rememberInfiniteTransition()
    val brillo by vida.animateFloat(-1f, 3f, infiniteRepeatable(tween(4200 + s.ordinal * 230, easing = LinearEasing), RepeatMode.Restart))
    val flota by vida.animateFloat(-1f, 1f, infiniteRepeatable(tween(1900 + s.ordinal * 90, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    val (claro, oscuro) = colores(s)
    Canvas(modifier.background(Brush.linearGradient(listOf(claro, oscuro)))) {
        silueta(s, size.height * .62f, Offset(size.width / 2, size.height / 2 + flota * size.height * .04f), oscuro)
        val x = size.width * brillo
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = .22f), Color.Transparent),
                start = Offset(x - size.width * .4f, 0f), end = Offset(x, size.height * .5f),
            ),
        )
    }
}

/** Dibujos propios según el tipo de aparato; sin logotipos, que son marcas de cada fabricante. */
private fun DrawScope.silueta(s: Sistema, alto: Float, centro: Offset, fondo: Color) {
    val u = alto / 10
    fun caja(x: Float, y: Float, a: Float, h: Float, r: Float, color: Color = Crema) =
        drawRoundRect(color, Offset(centro.x + x * u, centro.y + y * u), Size(a * u, h * u), CornerRadius(r * u))
    fun punto(x: Float, y: Float, r: Float, color: Color = fondo) = drawCircle(color, r * u, Offset(centro.x + x * u, centro.y + y * u))
    when (s) {
        Sistema.GB, Sistema.GBC, Sistema.NGP -> {  // portátil vertical
            caja(-3.2f, -5f, 6.4f, 10f, 1.2f)
            caja(-2.2f, -4f, 4.4f, 3.6f, .4f, fondo)
            caja(-2.2f, 1.4f, 2f, .7f, .2f, fondo); caja(-1.55f, .75f, .7f, 2f, .2f, fondo)
            punto(1.7f, 1.3f, .6f); punto(.8f, 2.4f, .6f)
        }
        Sistema.GBA, Sistema.LYNX, Sistema.WS -> {  // portátil apaisada
            caja(-7f, -3.6f, 14f, 7.2f, 2.4f)
            caja(-3.2f, -2.5f, 6.4f, 5f, .4f, fondo)
            caja(-6f, -.4f, 2.2f, .8f, .2f, fondo); caja(-5.3f, -1.1f, .8f, 2.2f, .2f, fondo)
            punto(5.6f, -.6f, .65f); punto(4.4f, .7f, .65f)
        }
        Sistema.NEOGEO, Sistema.NEOGEO_NEO -> {  // mueble de recreativa
            caja(-3.4f, -5f, 6.8f, 10f, .8f)
            caja(-2.6f, -4.4f, 5.2f, 1.1f, .3f, fondo)
            caja(-2.6f, -2.8f, 5.2f, 3.8f, .4f, fondo)
            caja(-3.4f, 1.6f, 6.8f, 1.6f, .2f, fondo)
            punto(-1.6f, 2.4f, .55f, Crema); punto(.7f, 2.4f, .4f, Crema); punto(1.9f, 2.4f, .4f, Crema)
        }
        else -> {  // consola de casa con su control
            caja(-5.6f, -3.6f, 11.2f, 4.4f, .9f)
            caja(-3f, -4.6f, 6f, 1.6f, .4f)
            caja(-4.4f, -2.2f, 5f, .6f, .3f, fondo); punto(3.6f, -1.9f, .5f)
            caja(-4f, 1.8f, 8f, 3f, 1.4f)
            caja(-3f, 3f, 1.6f, .55f, .2f, fondo); caja(-2.48f, 2.48f, .55f, 1.6f, .2f, fondo)
            punto(1.6f, 3.5f, .45f); punto(2.8f, 3f, .45f)
        }
    }
}

/** Los juegos de una consola, con su carátula y sus datos. */
@Composable
fun PantallaConsola(c: Consola, p: Plataforma, consola: String, ancha: Boolean, modifier: Modifier) {
    LaunchedEffect(Unit) { c.revisarPropios() }
    val elegido = if (c.navegando) c.elementos().getOrNull(c.foco)?.first else null
    val sistema = Sistema.consolas.first { it.nombre == consola }
    val juegos = c.juegosDe(consola)
    val incluidos = juegos.filter { !it.propio }
    Column(modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(if (ancha) 150.dp else 180.dp)) {
            Portada(sistema, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(90.dp).background(Brush.verticalGradient(listOf(Noche.copy(alpha = 0f), Noche))))
            BotonArcade(
                "← Consolas", aLaVista(elegido == "volver").align(Alignment.TopStart).statusBarsPadding().padding(12.dp),
                elegido = elegido == "volver", alPulsar = c::cerrarConsola,
            )
            Texto(consola, 30.sp, titulo = true, modifier = Modifier.align(Alignment.BottomCenter))
        }
        Column(
            Modifier.widthIn(max = if (ancha) 780.dp else 560.dp).fillMaxWidth().navigationBarsPadding().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (!ancha && c.sala != null) SalaPanel(c)
            // En una pantalla ancha los juegos incluidos van lado a lado.
            if (ancha && incluidos.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                incluidos.forEach { Box(Modifier.weight(1f)) { Ficha(it, c.hayPartida(it), elegido, c::jugar) } }
            } else incluidos.forEach { Ficha(it, c.hayPartida(it), elegido, c::jugar) }
            juegos.filter { it.propio }.forEach { key(it.id) { Cartucho(c, it, elegido) } }
            AgregarJuegos(c, p, elegido == "agregar")
            if (consola == Sistema.NEOGEO.nombre) NeoGeo(c, elegido)
            if (juegos.any { it.propio }) Texto(
                "Datos: libretro-database (CC BY-SA 4.0) · Descripciones: Wikipedia (CC BY-SA 4.0) · Carátulas: miniaturas de libretro",
                11.sp, Crema.copy(alpha = .45f), centrado = true, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun AgregarJuegos(c: Consola, p: Plataforma, elegido: Boolean) {
    Tarjeta {
        Texto(
            "Agrega tus juegos, sueltos o en .zip: cada uno aparece en su consola con la carátula y los datos que " +
                "se encuentren en internet. Usa solo juegos que tengas derecho a usar.",
            14.sp, Crema.copy(alpha = .75f),
        )
        BotonArcade("Agregar juegos", aLaVista(elegido).fillMaxWidth(), principal = c.propios.isEmpty(), elegido = elegido, alPulsar = c::agregarJuegos)
        Texto("También puedes copiarlos a: ${p.carpetaJuegos.path}", 11.sp, Crema.copy(alpha = .45f))
    }
}

/** Neo Geo necesita dos cosas que no vienen con la app: su complemento y la BIOS de la consola. */
@Composable
private fun NeoGeo(c: Consola, elegido: String?) {
    val x = c.complemento
    Tarjeta {
        Texto("Neo Geo", 18.sp, titulo = true)
        Texto(
            "Los juegos en .zip se juegan con un complemento, FinalBurn Neo, que no es software libre: su licencia prohíbe venderlo o ganar " +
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
        Texto("Los juegos .neo no necesitan el complemento: se juegan con Geolith, que viene incluido.", 13.sp, Cian)
        c.notaArchivo?.let { Texto(it, 14.sp, Ambar) }
        if (c.hayBios) Texto("✓ BIOS agregada", 14.sp, Cian)
        else {
            Texto(
                "Además hace falta la BIOS de la consola. Sirve con cualquier nombre de .zip. Es de SNK y Arcadelia no la trae: usa la de tu propia consola.",
                14.sp, Crema.copy(alpha = .75f),
            )
        }
        BotonArcade(
            if (c.hayBios) "Cambiar BIOS" else "Agregar BIOS",
            aLaVista(elegido == "bios").fillMaxWidth(), elegido = elegido == "bios", alPulsar = c::agregarJuegos,
        )
        Texto("Los juegos en .zip van sin descomprimir y con su nombre original. En la recreativa, Select pone una ficha y Start comienza.", 12.sp, Crema.copy(alpha = .55f))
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
    Sistema.NEOGEO, Sistema.NEOGEO_NEO -> Color(0xFFFFC83D) to Color(0xFF7A1F1F)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cartucho(c: Consola, j: Juego, elegido: String?) {
    val vista = remember { BringIntoViewRequester() }
    val aqui = elegido?.substringAfter(':') == j.id
    fun marcado(que: String) = aqui && elegido?.startsWith("$que:") == true
    LaunchedEffect(elegido) { if (aqui) vista.bringIntoView() }
    LaunchedEffect(j.id) { c.fichas.pedir(j) }
    val d = c.fichas.datos[j.id]
    val caratula by produceState<ImageBitmap?>(null, d?.caratula) {
        value = d?.caratula?.let { f -> withContext(Dispatchers.IO) { runCatching { f.readBytes().decodeToImageBitmap() }.getOrNull() } }
    }
    val nombre = d?.nombre?.takeIf { it.isNotEmpty() }?.let { Biblioteca.titulo("$it.x") } ?: j.nombre
    // Un reflejo que cruza la carátula de vez en cuando.
    val brillo by rememberInfiniteTransition().animateFloat(
        -1f, 3f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
    )
    val (claro, oscuro) = colores(j.sistema)
    Tarjeta(Modifier.bringIntoViewRequester(vista)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.width(96.dp).height(128.dp).clip(RoundedCornerShape(14.dp))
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
                val imagen = caratula
                if (imagen != null) Image(imagen, nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else Texto(nombre.filter { it.isLetterOrDigit() }.take(2).uppercase(), 28.sp, Crema, titulo = true)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto(nombre, 18.sp, titulo = true)
                d?.detalle?.takeIf { it.isNotEmpty() }?.let { Texto(it, 13.sp, Cian) }
                d?.autores?.takeIf { it.isNotEmpty() }?.let { Texto(it, 12.sp, Crema.copy(alpha = .6f)) }
            }
        }
        d?.descripcion?.takeIf { it.isNotEmpty() }?.let { Texto(it, 13.sp, Crema.copy(alpha = .75f)) }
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
