package cl.kadmiel.arcadelia

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.kadmiel.arcadelia.red.Control
import cl.kadmiel.arcadelia.red.Protocolo
import cl.kadmiel.arcadelia.red.SalaEncontrada
import cl.kadmiel.arcadelia.red.buscarSalas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun PantallaControl(c: Consola, m: ModoControl) {
    val estado = m.estado
    if (estado is Control.Estado.Dentro) Mando(c, estado) else Elegir(c, m)
}

@Composable
private fun Mando(c: Consola, estado: Control.Estado.Dentro) {
    Box(Modifier.fillMaxSize().background(Noche).windowInsetsPadding(WindowInsets.displayCutout)) {
        // Sin imagen de juego: los botones usan toda la pantalla.
        MandoTactil(0f, c::tocado, opacidad = 1f, extras = estado.extras)
        Column(Modifier.align(Alignment.TopCenter).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("Jugador ${estado.jugador}" + (estado.latencia?.let { " · $it ms" } ?: ""), 14.sp, Cian)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pildora("Pausa", c::pedirMenuRemoto)
                Pildora("Salir", c::salirDeControl)
            }
        }
    }
}

@Composable
private fun Pildora(texto: String, alPulsar: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(30.dp)).background(NocheClara).clickable(onClick = alPulsar).padding(horizontal = 18.dp, vertical = 9.dp)) {
        Texto(texto, 13.sp)
    }
}

@Composable
private fun Elegir(c: Consola, m: ModoControl) {
    var salas by remember { mutableStateOf<List<SalaEncontrada>>(emptyList()) }
    var codigo by remember { mutableStateOf(m.codigo) }
    var direccion by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) { salas = withContext(Dispatchers.IO) { buscarSalas() }; delay(1500) }
    }
    val flota by rememberInfiniteTransition().animateFloat(-1f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse))
    val estado = m.estado
    var tarda by remember { mutableStateOf(false) }

    fun entrar(donde: String, puerto: Int) {
        if (codigo.length == 4) c.conectar(donde, puerto, codigo) else c.aviso = "Escribe los 4 números de la pantalla"
    }

    Column(Modifier.fillMaxSize().background(Noche).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(200.dp)) {
            Cielo(Modifier.fillMaxSize())
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 18.dp).graphicsLayer { translationY = flota * 6 }, horizontalAlignment = Alignment.CenterHorizontally) {
                Texto("Usar como control", 28.sp, titulo = true)
                Texto("Conéctate a la sala de una TV o un PC", 14.sp, Ambar)
            }
        }
        Column(
            Modifier.widthIn(max = 480.dp).navigationBarsPadding().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Texto("Código que muestra la pantalla", 14.sp, Crema.copy(alpha = .7f))
            Campo(codigo, "0000", 30) { t -> codigo = t.filter { it.isDigit() }.take(4) }
            if (estado == Control.Estado.Conectando) Texto("Conectando…", 14.sp, Cian)
            if (estado is Control.Estado.Fuera) Texto(estado.motivo, 14.sp, Coral)
            // Si no entra o no aparece ninguna sala en un rato, qué revisar.
            LaunchedEffect(salas.isEmpty()) { if (salas.isEmpty()) { delay(7000); tarda = true } else tarda = false }
            if (tarda || estado is Control.Estado.Fuera) Consejos()
            Texto("Salas en tu red", 18.sp, titulo = true)
            if (salas.isEmpty()) Texto("Buscando… La pantalla y este teléfono deben estar en el mismo Wi-Fi.", 14.sp, Crema.copy(alpha = .6f))
            salas.forEach { s -> BotonArcade("Entrar a ${s.nombre}", Modifier.fillMaxWidth(), principal = true) { entrar(s.direccion, s.puerto) } }
            Texto("¿No aparece? Escribe la dirección de la pantalla", 13.sp, Crema.copy(alpha = .6f))
            Campo(direccion, "192.168.1.20:${Protocolo.PUERTO_SALA}", 17) { direccion = it.trim().take(40) }
            BotonArcade("Conectar por dirección", Modifier.fillMaxWidth(), activo = direccion.isNotBlank()) {
                entrar(direccion.substringBefore(':'), direccion.substringAfter(':', "").toIntOrNull() ?: Protocolo.PUERTO_SALA)
            }
            BotonArcade("Volver", Modifier.fillMaxWidth()) { c.salirDeControl() }
        }
    }
}

@Composable
private fun Campo(valor: String, pista: String, tam: Int, alCambiar: (String) -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    BasicTextField(
        valor, alCambiar,
        Modifier.fillMaxWidth().clip(forma).background(NocheClara).border(1.dp, Crema.copy(alpha = .2f), forma).padding(14.dp),
        singleLine = true,
        textStyle = TextStyle(color = Crema, fontSize = tam.sp, textAlign = TextAlign.Center, fontFamily = letras()),
        cursorBrush = SolidColor(Ambar),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        decorationBox = { campo ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (valor.isEmpty()) Texto(pista, tam.sp, Crema.copy(alpha = .3f))
                campo()
            }
        },
    )
}
