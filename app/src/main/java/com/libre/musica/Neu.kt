package com.libre.musica

import android.graphics.LinearGradient
import android.graphics.Shader
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Paint as NPaint

/** Paleta del diseño: carbón con sombras suaves y acentos color arena. */
object Neu {
    val Bg = Color(0xFF111113)
    val BgHi = Color(0xFF17171A)
    val BgLo = Color(0xFF0D0D0F)
    val ShadowLight = Color(0xFF232327)
    val ShadowDark = Color(0xFF000000)
    val Text = Color(0xFFF2F0F5)
    val TextDim = Color(0xFF8E8C94)
    val TextFaint = Color(0xFF5A5860)
    val Accent = Color(0xFFC9B8FF)
    val Groove = Color(0xFF09090B)
}

val NeuColors = darkColorScheme(
    primary = Neu.Accent,
    onPrimary = Neu.Bg,
    secondary = Neu.Accent,
    onSecondary = Neu.Bg,
    background = Neu.Bg,
    onBackground = Neu.Text,
    surface = Neu.Bg,
    onSurface = Neu.Text,
    surfaceVariant = Neu.BgHi,
    onSurfaceVariant = Neu.TextDim,
    surfaceContainerLowest = Neu.BgLo,
    surfaceContainerLow = Neu.Bg,
    surfaceContainer = Color(0xFF1E1E22),
    surfaceContainerHigh = Color(0xFF222226),
    surfaceContainerHighest = Color(0xFF29292E),
    outline = Neu.TextFaint,
    outlineVariant = Neu.Groove
)

/**
 * Relieve neumórfico: sombra clara arriba-izquierda y oscura abajo-derecha.
 * Con pressed = true se ve hundido.
 */
fun Modifier.neu(radius: Dp, elevation: Dp = 8.dp, pressed: Boolean = false): Modifier =
    this.drawWithCache {
        val w = size.width
        val h = size.height
        val r = radius.toPx().coerceAtMost(minOf(w, h) / 2f)
        val e = elevation.toPx()
        val base = Neu.Bg.toArgb()
        val darkP = NPaint(NPaint.ANTI_ALIAS_FLAG).apply {
            color = base
            if (e > 0f) setShadowLayer(e * 1.6f, e * 0.75f, e * 0.75f, Neu.ShadowDark.toArgb())
        }
        val lightP = NPaint(NPaint.ANTI_ALIAS_FLAG).apply {
            color = base
            if (e > 0f) setShadowLayer(e * 1.4f, -e * 0.6f, -e * 0.6f, Neu.ShadowLight.toArgb())
        }
        val fillP = NPaint(NPaint.ANTI_ALIAS_FLAG).apply {
            shader = if (pressed) {
                LinearGradient(0f, 0f, w, h, Neu.Groove.toArgb(), Neu.BgHi.toArgb(), Shader.TileMode.CLAMP)
            } else {
                LinearGradient(0f, 0f, w, h, Neu.BgHi.toArgb(), Neu.BgLo.toArgb(), Shader.TileMode.CLAMP)
            }
        }
        val stroke = 1.dp.toPx()
        val rimP = NPaint(NPaint.ANTI_ALIAS_FLAG).apply {
            style = NPaint.Style.STROKE
            strokeWidth = stroke
            shader = LinearGradient(
                0f, 0f, w, h,
                if (pressed) Neu.ShadowDark.toArgb() else Neu.ShadowLight.toArgb(),
                Color.Transparent.toArgb(),
                Shader.TileMode.CLAMP
            )
        }
        onDrawBehind {
            drawIntoCanvas { c ->
                val nc = c.nativeCanvas
                if (!pressed && e > 0f) {
                    nc.drawRoundRect(0f, 0f, w, h, r, r, darkP)
                    nc.drawRoundRect(0f, 0f, w, h, r, r, lightP)
                }
                nc.drawRoundRect(0f, 0f, w, h, r, r, fillP)
                val s = stroke / 2f
                nc.drawRoundRect(s, s, w - s, h - s, r, r, rimP)
            }
        }
    }

@Composable
fun NeuCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    active: Boolean = false,
    elevation: Dp = 6.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .size(size)
            .neu(999.dp, elevation, pressed = pressed || active)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (active) Neu.Accent else Neu.TextDim,
            modifier = Modifier.size(size * 0.42f)
        )
    }
}

@Composable
fun NeuPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier
            .height(38.dp)
            .neu(19.dp, 5.dp, pressed = pressed || selected)
            .clip(RoundedCornerShape(19.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) Neu.Accent else Neu.TextDim, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            color = if (selected) Neu.Accent else Neu.Text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/** Barra superior como la del diseño: flecha, título en mayúsculas espaciado y acciones. */
@Composable
fun NeuTopBar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (onBack != null) {
                Icon(
                    Icons.Filled.ChevronLeft,
                    contentDescription = "Atrás",
                    tint = Neu.TextDim,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                )
            }
        }
        Text(
            title.uppercase(),
            modifier = Modifier.weight(1f),
            color = Neu.TextDim,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(Modifier.widthIn(min = 44.dp), horizontalArrangement = Arrangement.End, content = actions)
    }
}
