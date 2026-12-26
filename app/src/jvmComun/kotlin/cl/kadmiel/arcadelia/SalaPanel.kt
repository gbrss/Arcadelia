package cl.kadmiel.arcadelia

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.kadmiel.arcadelia.red.cuadriculaQr
import kotlinx.coroutines.delay

/** La sala abierta: el QR, el código y quién está dentro. */
@Composable
fun SalaPanel(c: Consola, modifier: Modifier = Modifier) {
    val sala = c.sala ?: return
    // La red puede cambiar (o aparecer) con la sala ya abierta.
    LaunchedEffect(sala) { while (true) { delay(5000); if (c.direcciones.isEmpty()) c.actualizarDirecciones() } }
    val latido by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse))
    val forma = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxWidth().clip(forma).background(NocheClara.copy(alpha = .75f))
            .border(2.dp, Brush.linearGradient(listOf(Coral.copy(alpha = .3f + .6f * latido), Cian.copy(alpha = .9f - .6f * latido))), forma)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Texto("Sala abierta", 20.sp, titulo = true)
        val ip = c.direcciones.firstOrNull()
        if (ip == null) {
            Texto("Conecta este equipo a la red Wi-Fi para que entren los teléfonos.", 14.sp, Ambar, centrado = true)
        } else {
            val url = "http://$ip:${sala.puerto}/?c=${sala.codigo}"
            Qr(url, Modifier.size(196.dp))
            Texto("Escanea con la cámara del teléfono, conectado al mismo Wi-Fi", 13.sp, Crema.copy(alpha = .75f), centrado = true)
            Texto("$ip:${sala.puerto}", 13.sp, Cian)
        }
        Texto("Código ${sala.codigo}", 30.sp, Ambar, titulo = true)
        for (n in 1..2) {
            val j = c.jugadores.firstOrNull { it.numero == n }
            val nombre = j?.nombre ?: c.joysticks[n - 1]
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Noche.copy(alpha = .8f)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (nombre != null) (if (n == 1) Coral else Cian) else Crema.copy(alpha = .2f)))
                Texto(nombre ?: "Jugador $n: libre", 14.sp, Crema.copy(alpha = if (nombre != null) 1f else .55f), modifier = Modifier.weight(1f))
                if (j == null && nombre != null) Texto("Joystick", 13.sp, Cian)
                j?.latencia?.let { Texto("$it ms", 13.sp, if (it < 40) Color(0xFF5FD37A) else if (it < 90) Ambar else Coral) }
            }
        }
        if (null in c.joysticks) Texto(
            "También puedes conectar un joystick USB o Bluetooth a este equipo.", 13.sp, Crema.copy(alpha = .6f), centrado = true,
        )
    }
}

@Composable
private fun Qr(texto: String, modifier: Modifier) {
    val m = remember(texto) { cuadriculaQr(texto) }
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(10.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val lado = size.width / m.size
            for (y in m.indices) for (x in m.indices) {
                if (m[y][x]) drawRect(Noche, Offset(x * lado, y * lado), Size(lado + .5f, lado + .5f))
            }
        }
    }
}
