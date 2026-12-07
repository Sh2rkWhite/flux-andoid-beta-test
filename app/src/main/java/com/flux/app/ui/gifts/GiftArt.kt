package com.flux.app.ui.gifts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieConstants
import com.flux.app.data.OwnedGiftEntity
import com.flux.app.gifts.Nft
import com.flux.app.gifts.NftBackdrop
import com.flux.app.gifts.NftCollection
import com.flux.app.gifts.NftPattern
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.components.pressable
import com.flux.app.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Static model PNG, decoded off the main thread and cached (iOS NFTThumbImage). */
@Composable
fun ModelImage(c: NftCollection, file: String, modifier: Modifier = Modifier, px: Int = 256) {
    val img by produceState<ImageBitmap?>(Nft.cachedThumb(c, file, px), c.config.catalogId, file, px) {
        if (value == null) value = withContext(Dispatchers.IO) { Nft.thumb(c, file, px) }
    }
    val bmp = img
    if (bmp != null) Image(bmp, null, modifier, contentScale = ContentScale.Fit) else Box(modifier)
}

/** Lottie model from the .tgs; the static PNG shows until the animation is decoded. */
@Composable
fun AnimatedModel(c: NftCollection, file: String, modifier: Modifier = Modifier) {
    val comp by produceState<LottieComposition?>(Nft.cachedComposition(c, file), c.config.catalogId, file) {
        if (value == null) value = withContext(Dispatchers.IO) { Nft.composition(c, file) }
    }
    Box(modifier) {
        val cc = comp
        if (cc == null) ModelImage(c, file, Modifier.fillMaxSize())
        else LottieAnimation(cc, Modifier.fillMaxSize(), iterations = LottieConstants.IterateForever)
    }
}

/** iOS NFTPatternLayout rings. */
private class Ring(val radius: Float, val count: Int, val size: Float, val alpha: Float, val phase: Double)
private val RINGS = listOf(
    Ring(0.36f, 8, 0.085f, 0.5f, 0.39), Ring(0.48f, 12, 0.07f, 0.38f, 0.0), Ring(0.60f, 16, 0.06f, 0.28f, 0.2),
    Ring(0.74f, 20, 0.055f, 0.2f, 0.0), Ring(0.90f, 24, 0.05f, 0.14f, 0.13),
)

@Composable
private fun PatternRings(c: NftCollection, pattern: NftPattern, color: Color, centerY: Float, modifier: Modifier) {
    val cell by produceState<ImageBitmap?>(Nft.cachedPattern(c, pattern.index), c.config.catalogId, pattern.index) {
        if (value == null) value = withContext(Dispatchers.IO) { Nft.pattern(c, pattern.index) }
    }
    val filter = remember(color) { ColorFilter.tint(color) }
    Canvas(modifier) {
        val img = cell ?: return@Canvas
        val side = min(size.width, size.height)
        val cx = size.width / 2
        val cy = size.height * centerY
        for (ring in RINGS) {
            val d = (ring.size * side).toInt().coerceAtLeast(1)
            for (i in 0 until ring.count) {
                val a = i.toDouble() / ring.count * 2 * PI + ring.phase
                val x = cx + cos(a).toFloat() * ring.radius * side
                val y = cy + sin(a).toFloat() * ring.radius * side
                drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset((x - d / 2).toInt(), (y - d / 2).toInt()),
                    IntSize(d, d), alpha = ring.alpha, colorFilter = filter)
            }
        }
    }
}

/**
 * Backdrop (radial gradient) + pattern rings + model, every layer changing in place:
 * gradient colours animate, pattern and model cross-fade (iOS NFTHero).
 */
@Composable
fun NftArt(
    c: NftCollection, modelFile: String, backdrop: NftBackdrop?, pattern: NftPattern?, modifier: Modifier = Modifier,
    animated: Boolean = false, modelScale: Float = 0.56f, centerY: Float = 0.5f, fadeMs: Int = 300,
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        if (backdrop != null) {
            val center by animateColorAsState(backdrop.center, tween(fadeMs), label = "bdc")
            val edge by animateColorAsState(backdrop.edge, tween(fadeMs), label = "bde")
            val patternColor by animateColorAsState(backdrop.pattern, tween(fadeMs), label = "bdp")
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.radialGradient(listOf(center, edge), Offset(size.width / 2, size.height * centerY),
                    max(size.width, size.height) * 0.7f))
            }
            if (pattern != null) {
                Crossfade(pattern, animationSpec = tween(fadeMs), label = "pattern") { pt ->
                    PatternRings(c, pt, patternColor, centerY, Modifier.fillMaxSize())
                }
            }
        }
        val side = min(maxWidth.value, maxHeight.value).dp * modelScale
        val offsetY = maxHeight * (centerY - 0.5f)
        Crossfade(modelFile, animationSpec = tween(fadeMs), label = "model",
            modifier = Modifier.align(Alignment.Center).offset(y = offsetY).size(side)) { f ->
            if (animated) AnimatedModel(c, f, Modifier.fillMaxSize()) else ModelImage(c, f, Modifier.fillMaxSize())
        }
    }
}

/** Square tile: upgraded = backdrop + pattern + model; not upgraded = transparent model only. */
@Composable
fun GiftTile(gift: OwnedGiftEntity, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val c = Nft.collection(gift.catalogId) ?: return
    val look = c.look(gift.nftModel, gift.nftBackdrop, gift.nftPattern)
    Box(modifier.aspectRatio(1f).pressable(scaleTo = 0.96f, onClick = onClick).clip(RoundedCornerShape(16.dp))
        .background(if (look == null) p.card else Color.Transparent)) {
        if (look != null) NftArt(c, look.model.file, look.backdrop, look.pattern, Modifier.fillMaxSize(), modelScale = 0.62f)
        else ModelImage(c, c.originalFile, Modifier.align(Alignment.Center).fillMaxSize(0.7f), px = 192)
        if (gift.isPinned) Icon(Icons.Rounded.PushPin, null, tint = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(14.dp))
        if (gift.nftNumber != null) Text("#${gift.nftNumber}", style = com.flux.app.ui.theme.rob(10f), color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp))
    }
}

/** Only gifts the owner pinned ("Pin to profile") and did not hide go around the avatar. */
fun orbitGifts(gifts: List<OwnedGiftEntity>): List<OwnedGiftEntity> = gifts.filter { it.isPinned && !it.hidden }.take(8)

/**
 * Gifts floating around the avatar in fixed, equal slots (max 8) with a gentle bob (<= 3 dp), so they
 * never overlap each other or leave the box (name and buttons are outside it). Models are transparent.
 */
@Composable
fun GiftOrbit(gifts: List<OwnedGiftEntity>, avatarSize: Dp, paused: Boolean = false, onTap: (OwnedGiftEntity) -> Unit,
              avatar: @Composable () -> Unit) {
    val item = 38.dp
    val ring = avatarSize / 2 + item / 2 + 14.dp
    val boxSize = ring * 2 + item
    val shown = gifts.take(8)
    val reduce = LocalSettings.current.reduceAnimations || paused
    val phase = if (!reduce && shown.isNotEmpty()) {
        val inf = rememberInfiniteTransition(label = "orbit")
        inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "bob")
    } else null
    Box(Modifier.size(boxSize), contentAlignment = Alignment.Center) {
        avatar()
        val n = shown.size
        shown.forEachIndexed { i, g ->
            val c = Nft.collection(g.catalogId) ?: return@forEachIndexed
            val look = c.look(g.nftModel, g.nftBackdrop, g.nftPattern)
            val a = -PI / 2 + i * 2 * PI / maxOf(n, 1) + if (n % 2 == 0) PI / n else 0.0
            Box(
                Modifier.offset(x = ring * cos(a).toFloat(), y = ring * sin(a).toFloat()).size(item)
                    .graphicsLayer { translationY = (phase?.value?.let { sin(it + i * 1.3f) } ?: 0f) * 3.dp.toPx() }
                    .pressable { onTap(g) },
            ) { ModelImage(c, look?.model?.file ?: c.originalFile, Modifier.fillMaxSize(), px = 128) }
        }
    }
}

/** Drum value: the new text slides in from the top, the old one leaves downwards, inside a fixed clip. */
@Composable
fun Drum(text: String, style: TextStyle, color: Color, height: Dp, modifier: Modifier = Modifier, durationMs: Int = 260,
         alignment: Alignment = Alignment.CenterStart) {
    Box(modifier.height(height).clipToBounds(), contentAlignment = alignment) {
        AnimatedContent(text, transitionSpec = {
            (slideInVertically(tween(durationMs)) { -it } + fadeIn(tween(durationMs))) togetherWith
                (slideOutVertically(tween(durationMs)) { it } + fadeOut(tween(durationMs))) using SizeTransform(clip = true)
        }, label = "drum", contentAlignment = alignment) { value ->
            Text(value, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private class Particle(
    val x: Float, val delay: Float, val vy: Float, val vx: Float, val life: Float, val color: Color, val shape: Int,
    val w: Float, val h: Float, val spin: Float,
)

/**
 * Exactly one salvo: particles leave the bottom edge across the full width within 0.12 s, reach about the
 * middle of the screen (apex = v^2 / 2g with v = 1.1 h, g = 1.2 h) and fade out by ~2.1 s. Full-screen,
 * drawn on a Canvas without pointer input, so it never blocks touches. `token` = 0 means nothing to play;
 * each new token plays once.
 */
@Composable
fun FireworksLayer(token: Int, colors: List<Color>) {
    if (token == 0) return
    val particles = remember(token) {
        val pal = colors.ifEmpty { listOf(Color.White) }
        List(220) {
            Particle(Random.nextFloat(), Random.nextFloat() * 0.12f, 1.1f + (Random.nextFloat() - 0.5f) * 0.16f,
                (Random.nextFloat() - 0.5f) * 0.3f, 1.9f + (Random.nextFloat() - 0.5f) * 0.5f, pal[Random.nextInt(pal.size)],
                Random.nextInt(3), 4f + Random.nextFloat() * 5f, 6f + Random.nextFloat() * 7f, (Random.nextFloat() - 0.5f) * 1400f)
        }
    }
    var t by remember(token) { mutableFloatStateOf(0f) }
    LaunchedEffect(token) {
        val start = withFrameNanos { it }
        while (t < 2.4f) withFrameNanos { now -> t = (now - start) / 1_000_000_000f }
    }
    if (t >= 2.4f) return
    Canvas(Modifier.fillMaxSize()) {
        val hgt = size.height
        val g = 1.2f * hgt
        val density = this.density
        for (p in particles) {
            val tt = t - p.delay
            if (tt < 0f || tt > p.life) continue
            val x = p.x * size.width + p.vx * hgt * 0.25f * tt
            val y = hgt + 8f - (p.vy * hgt * tt - 0.5f * g * tt * tt)
            val alpha = (1f - tt / p.life).coerceIn(0f, 1f)
            val w = p.w * density
            val h = p.h * density
            rotate(p.spin * tt, Offset(x, y)) {
                when (p.shape) {
                    0 -> drawRect(p.color, Offset(x - w / 2, y - h / 2), Size(w, h), alpha = alpha)
                    1 -> drawCircle(p.color, w * 0.6f, Offset(x, y), alpha = alpha)
                    else -> drawRect(p.color, Offset(x - h / 2, y - w / 4), Size(h, w / 2), alpha = alpha)
                }
            }
        }
    }
}

@Composable
fun GiftGrid(gifts: List<OwnedGiftEntity>, columns: Int = 3, onTap: (OwnedGiftEntity) -> Unit) {
    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        gifts.chunked(columns).forEach { row ->
            androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                row.forEach { g -> GiftTile(g, Modifier.weight(1f)) { onTap(g) } }
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
