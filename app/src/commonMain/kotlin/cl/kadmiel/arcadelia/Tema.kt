package cl.kadmiel.arcadelia

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.kadmiel.arcadelia.recursos.Res
import cl.kadmiel.arcadelia.recursos.saira_ancha_bold
import cl.kadmiel.arcadelia.recursos.saira_semibold
import org.jetbrains.compose.resources.Font

val Noche = Color(0xFF0D1B3A)
val NocheClara = Color(0xFF17285A)
val Crema = Color(0xFFFFF7E6)
val Coral = Color(0xFFFF6B61)
val Cian = Color(0xFF2CC7D6)
val Ambar = Color(0xFFFFB35C)

@Composable
fun titulos() = FontFamily(Font(Res.font.saira_ancha_bold, FontWeight.Bold))

@Composable
fun letras() = FontFamily(Font(Res.font.saira_semibold, FontWeight.SemiBold))

@Composable
fun Texto(
    texto: String,
    tam: TextUnit = 15.sp,
    color: Color = Crema,
    titulo: Boolean = false,
    modifier: Modifier = Modifier,
    centrado: Boolean = false,
) {
    BasicText(
        texto, modifier,
        TextStyle(
            color = color, fontSize = tam, lineHeight = tam * 1.35f,
            fontFamily = if (titulo) titulos() else letras(),
            fontWeight = if (titulo) FontWeight.Bold else FontWeight.SemiBold,
            textAlign = if (centrado) TextAlign.Center else TextAlign.Start,
        ),
    )
}

/** Botón principal (relleno) o secundario (borde). `elegido` lo resalta al usar un mando. */
@Composable
fun BotonArcade(
    texto: String,
    modifier: Modifier = Modifier,
    principal: Boolean = false,
    elegido: Boolean = false,
    activo: Boolean = true,
    alPulsar: () -> Unit,
) {
    val forma = RoundedCornerShape(16.dp)
    val fondo = if (principal) Brush.horizontalGradient(listOf(Coral, Ambar))
    else Brush.horizontalGradient(listOf(NocheClara, NocheClara))
    Row(
        modifier.clip(forma).background(fondo, alpha = if (activo) 1f else .4f)
            .border(if (elegido) 3.dp else 1.dp, if (elegido) Cian else Crema.copy(alpha = .18f), forma)
            .clickable(enabled = activo, onClick = alPulsar)
            .defaultMinSize(minHeight = 50.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Texto(texto, 16.sp, if (principal) Noche else Crema.copy(alpha = if (activo) 1f else .5f), titulo = true)
    }
}
