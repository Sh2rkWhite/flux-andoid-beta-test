package com.flux.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.rob

/**
 * Light "liquid glass": translucent fill, soft top highlight, 1 dp gradient rim, small shadow.
 * No backdrop blur here on purpose (cheap enough for every key control); stage 2 adds real blur
 * behind the tab bar and chat header on API 31+.
 */
fun Modifier.glass(shape: Shape, tint: Color? = null, elevation: Dp = 0.dp): Modifier = composed {
    val p = LocalPalette.current
    val rimTop = if (p.isLight) Color.White.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.22f)
    val rimBottom = if (p.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.05f)
    val highlight = Color.White.copy(alpha = if (p.isLight) 0.35f else 0.07f)
    var m = this
    if (elevation > 0.dp) {
        m = m.shadow(elevation, shape, clip = false,
            ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.25f))
    }
    m.clip(shape)
        .background(tint ?: p.glassFill)
        .background(Brush.verticalGradient(0f to highlight, 0.45f to Color.Transparent))
        .border(1.dp, Brush.verticalGradient(listOf(rimTop, rimBottom)), shape)
}

/** Solid surface (default for almost everything): token colour fill and a thin border. */
fun Modifier.solid(shape: Shape, fill: Color? = null, stroke: Boolean = true): Modifier = composed {
    val p = LocalPalette.current
    val base = this.clip(shape).background(fill ?: p.surface)
    if (stroke) base.border(0.5.dp, p.border.copy(alpha = if (p.isLight) 1f else 0.7f), shape) else base
}

/** Press feedback in the control's own shape only: a spring scale, no ripple rectangles. */
fun Modifier.pressable(enabled: Boolean = true, scaleTo: Float = 0.94f, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) scaleTo else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    this.graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun GlassCircleButton(icon: ImageVector, size: Dp = 44.dp, tint: Color? = null, contentDescription: String? = null,
                      enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(size).pressable(enabled, onClick = onClick).glass(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint ?: p.text, modifier = Modifier.size(size * 0.48f))
    }
}

/**
 * iOS AvatarView: the profile photo when there is one, otherwise a gradient circle with initials.
 * `photo` is an absolute file path; each saved photo gets a new file name, so Coil's cache never
 * shows a stale picture.
 */
@Composable
fun Avatar(title: String, size: Dp, modifier: Modifier = Modifier, gold: Boolean = false, photo: String? = null) {
    if (photo != null) {
        val file = remember(photo) { java.io.File(photo) }
        if (file.exists()) {
            coil.compose.AsyncImage(
                model = file, contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = modifier.size(size).clip(CircleShape),
            )
            return
        }
    }
    val p = LocalPalette.current
    val initials = title.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
    val seed = title.hashCode()
    val palettes = listOf(
        listOf(Color(0xFF60A5FA), Color(0xFF2563EB)), listOf(Color(0xFFF472B6), Color(0xFFDB2777)),
        listOf(Color(0xFF34D399), Color(0xFF059669)), listOf(Color(0xFFFBBF24), Color(0xFFD97706)),
        listOf(Color(0xFFA78BFA), Color(0xFF7C3AED)), listOf(Color(0xFF22D3EE), Color(0xFF0891B2)),
        listOf(Color(0xFFFB7185), Color(0xFFE11D48)),
    )
    val colors = if (gold) listOf(Color(0xFFFDE047), Color(0xFFFACC15)) else palettes[Math.floorMod(seed, palettes.size)]
    Box(
        modifier.size(size).clip(CircleShape).background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, style = rob((size.value * 0.38f), FontWeight.Medium),
            color = if (gold) Color(0xFF0B1220) else Color.White)
    }
    @Suppress("UNUSED_EXPRESSION") p
}
