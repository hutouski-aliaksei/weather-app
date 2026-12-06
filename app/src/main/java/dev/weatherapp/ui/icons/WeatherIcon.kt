package dev.weatherapp.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.model.WeatherCondition.*
import dev.weatherapp.ui.theme.wc
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * The «Чистый» (flat) weather icons from the approved WeatherIcon design component, drawn on a
 * 64×64 grid like the SVG. [animated] runs the same motions as the mockup (falling drops, spinning
 * rays, drifting fog…); static icons freeze at a moment where every element is visible.
 * [moonPhase] (0 new … 0.5 full) shapes the moon on night icons.
 */
@Composable
fun WeatherIcon(
    condition: WeatherCondition,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    animated: Boolean = false,
    moonPhase: Double = 0.25,
) {
    val palette = if (wc.dark) DarkIconColors else LightIconColors
    val clock = remember { mutableLongStateOf(STILL_MS) }
    if (animated) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            while (true) withFrameMillis { clock.longValue = it - start + STILL_MS }
        }
    }
    val moon = remember(moonPhase) { PathParser().parsePathString(moonLitPath(moonPhase)).toPath() }
    Canvas(modifier.size(size)) {
        val t = clock.longValue / 1000f
        scale(this.size.width / 64f, pivot = Offset.Zero) {
            drawIcon(condition, palette, t, moon, still = !animated)
        }
    }
}

private const val STILL_MS = 700L

private class IconColors(
    val ray: Color, val sun: Color, val moon: Color, val moonDark: Color, val back: Color,
    val cloud: Color, val cloudDark: Color, val drop: Color, val ice: Color, val iceMark: Color,
    val flake: Color, val hail: Color, val bolt: Color, val fog: Color, val wind: Color,
)

private val LightIconColors = IconColors(
    ray = Color(0xFFF2B33D), sun = Color(0xFFF2B33D), moon = Color(0xFF9AA1AB), moonDark = Color(0xFFE3E6EA),
    back = Color(0xFFDFE3E8), cloud = Color(0xFFC3CAD3), cloudDark = Color(0xFF959EAA), drop = Color(0xFF2F6FD6),
    ice = Color(0xFF5EC8E8), iceMark = Color.White, flake = Color(0xFF6D8FC7), hail = Color(0xFF8FA6BF),
    bolt = Color(0xFFF2B33D), fog = Color(0xFFB5BDC7), wind = Color(0xFF9AA1AB),
)

private val DarkIconColors = IconColors(
    ray = Color(0xFFF2B33D), sun = Color(0xFFF2B33D), moon = Color(0xFFE9E4D6), moonDark = Color(0xFF2C313A),
    back = Color(0xFF4A525E), cloud = Color(0xFF7B8490), cloudDark = Color(0xFF5A626E), drop = Color(0xFF6FA0FF),
    ice = Color(0xFF8FDCF5), iceMark = Color(0xFF1A1D23), flake = Color(0xFFCFE0FF), hail = Color(0xFFB7C7D9),
    bolt = Color(0xFFF2B33D), fog = Color(0xFF7D8590), wind = Color(0xFF9AA1AB),
)

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private val CLOUD = path("M17 46h29a11 11 0 0 0 1.6-21.9A15 15 0 0 0 20 25.2A10.5 10.5 0 0 0 17 46z")
private val DROP = path("M0-7C2.7-3.3 4.2-.8 4.2 1.8a4.2 4.2 0 0 1-8.4 0C-4.2-.8-2.7-3.3 0-7z")
private val RAYS = path(
    "M32 5l2.2 8h-4.4zM32 59l-2.2-8h4.4zM5 32l8-2.2v4.4zM59 32l-8 2.2v-4.4zM12.9 12.9l7.2 4.1-3.1 3.1z" +
        "M51.1 51.1l-7.2-4.1 3.1-3.1zM12.9 51.1l4.1-7.2 3.1 3.1zM51.1 12.9l-4.1 7.2-3.1-3.1z",
)
private val FLAKE = path("M0-5v10M-4.3-2.5l8.6 5M-4.3 2.5l8.6-5M-1.3-4.2L0-3l1.3-1.2M-1.3 4.2L0 3l1.3 1.2")
private val ICE_MARK = path("M0-.6v4.4M-1.9 .5l3.8 2.2M-1.9 2.7l3.8-2.2")
private val BOLT = path("M35 33l-8 13.5h6.5L30 59l12-17h-6.8l4.4-9z")
private val GUST = path("M5 46H36a5 5 0 1 0-5-5")
private val WIND_LINES = listOf(
    path("M6 21.3H29.3A5.3 5.3 0 1 0 25.6 12.2"),
    path("M6 32H52A6.7 6.7 0 1 0 47.3 20.6"),
    path("M6 42.7H37.3A5.3 5.3 0 1 1 33.6 51.8"),
)

/** Lit part of a moon of radius 15 at (30, 32), exactly as the design component builds it. */
private fun moonLitPath(phase: Double): String {
    val ph = ((phase % 1) + 1) % 1
    val r = 15.0
    val rx = r * abs(cos(2 * PI * ph))
    val waxing = ph < 0.5
    val crescent = ph < 0.25 || ph > 0.75
    val limb = if (waxing) 1 else 0
    val term = if (waxing) (if (crescent) 0 else 1) else (if (crescent) 1 else 0)
    return "M30 17A15 15 0 0 $limb 30 47A${"%.2f".format(java.util.Locale.ROOT, rx)} 15 0 0 $term 30 17Z"
}

private enum class Item { DROP, ICE, FLAKE, HAIL, GRAIN }

private class Particle(val type: Item, val x: Float, val y: Float, val s: Float, val delay: Float)

private class Spec(
    val sun: Boolean = false,
    val sunPartly: Boolean = false,
    val moon: Boolean = false,
    val moonPartly: Boolean = false,
    val back: Boolean = false,
    val cloud: Boolean = false,
    val darkCloud: Boolean = false,
    val cloudDx: Float = 0f,
    val cloudDy: Float = 0f,
    val cloudScale: Float = 1f,
    val items: List<Particle> = emptyList(),
    val bolt: Boolean = false,
    val fogY: List<Float>? = null,
    val wind: Boolean = false,
    val gust: Boolean = false,
)

private fun row3(type: Item, s: Float, y: Float = 51f, gap: Float = 12f) =
    listOf(Particle(type, 32 - gap, y, s, 0f), Particle(type, 32f, y + 4, s, 0.5f), Particle(type, 32 + gap, y, s, 1f))

private val SPECS: Map<WeatherCondition, Spec> = mapOf(
    CLEAR_DAY to Spec(sun = true),
    CLEAR_NIGHT to Spec(moon = true),
    PARTLY_DAY to Spec(sun = true, sunPartly = true, cloud = true, cloudDx = -2f, cloudDy = 8f, cloudScale = .88f),
    PARTLY_NIGHT to Spec(moon = true, moonPartly = true, cloud = true, cloudDx = -2f, cloudDy = 8f, cloudScale = .88f),
    CLOUDY to Spec(back = true, cloud = true, cloudDx = -2f, cloudDy = 4f),
    OVERCAST to Spec(back = true, cloud = true, darkCloud = true, cloudDx = -2f, cloudDy = 4f),
    FOG to Spec(fogY = listOf(20f, 31f, 42f)),
    RIME_FOG to Spec(
        fogY = listOf(14f, 25f, 36f),
        items = listOf(Particle(Item.FLAKE, 18f, 52f, .9f, 0f), Particle(Item.FLAKE, 33f, 55f, .75f, .8f), Particle(Item.FLAKE, 47f, 51f, .9f, 1.6f)),
    ),
    DRIZZLE to Spec(cloud = true, cloudDy = -6f, items = row3(Item.DROP, .55f, 49f)),
    FREEZING_DRIZZLE to Spec(cloud = true, cloudDy = -6f, items = row3(Item.ICE, .6f, 49f)),
    RAIN to Spec(cloud = true, cloudDy = -6f, items = row3(Item.DROP, .85f)),
    HEAVY_RAIN to Spec(
        back = true, cloud = true, darkCloud = true, cloudDy = -7f,
        items = listOf(Particle(Item.DROP, 14f, 49f, .72f, 0f), Particle(Item.DROP, 26f, 55f, .72f, .55f), Particle(Item.DROP, 38f, 49f, .72f, .25f), Particle(Item.DROP, 50f, 55f, .72f, .8f)),
    ),
    FREEZING_RAIN to Spec(cloud = true, cloudDy = -6f, items = row3(Item.ICE, .85f)),
    SLEET to Spec(
        cloud = true, cloudDy = -6f,
        items = listOf(Particle(Item.DROP, 19f, 51f, .8f, 0f), Particle(Item.FLAKE, 32f, 55f, .85f, .5f), Particle(Item.DROP, 45f, 51f, .8f, 1f)),
    ),
    SNOW to Spec(cloud = true, cloudDy = -6f, items = row3(Item.FLAKE, .85f, 51f, 13f)),
    HEAVY_SNOW to Spec(
        back = true, cloud = true, darkCloud = true, cloudDy = -7f,
        items = listOf(Particle(Item.FLAKE, 14f, 49f, .78f, 0f), Particle(Item.FLAKE, 26f, 56f, .78f, .9f), Particle(Item.FLAKE, 38f, 49f, .78f, .45f), Particle(Item.FLAKE, 50f, 56f, .78f, 1.35f)),
    ),
    SNOW_GRAINS to Spec(
        cloud = true, cloudDy = -6f,
        items = listOf(Particle(Item.GRAIN, 17f, 50f, 1f, 0f), Particle(Item.GRAIN, 27f, 56f, 1f, .4f), Particle(Item.GRAIN, 37f, 50f, 1f, .8f), Particle(Item.GRAIN, 47f, 56f, 1f, 1.2f)),
    ),
    HAIL to Spec(cloud = true, darkCloud = true, cloudDy = -6f, items = row3(Item.HAIL, .95f, 51f, 13f)),
    THUNDER to Spec(
        back = true, cloud = true, darkCloud = true, cloudDy = -8f, bolt = true,
        items = listOf(Particle(Item.DROP, 18f, 50f, .75f, 0f), Particle(Item.DROP, 47f, 51f, .75f, .6f)),
    ),
    THUNDER_HAIL to Spec(
        cloud = true, darkCloud = true, cloudDy = -8f, bolt = true,
        items = listOf(Particle(Item.HAIL, 18f, 50f, .9f, 0f), Particle(Item.HAIL, 47f, 52f, .9f, .7f)),
    ),
    WIND to Spec(wind = true),
    BLIZZARD to Spec(
        cloud = true, darkCloud = true, cloudDy = -10f, cloudScale = .95f, gust = true,
        items = listOf(Particle(Item.FLAKE, 12f, 56f, .7f, 0f), Particle(Item.FLAKE, 29f, 58f, .7f, .7f), Particle(Item.FLAKE, 47f, 55f, .7f, 1.4f)),
    ),
)

// ---- animation curves (seconds), matching the CSS keyframes of the design component ----

private fun cycle(t: Float, duration: Float, delay: Float = 0f): Float = (((t - delay) % duration) + duration) % duration / duration

/** 0→1→0 for `alternate` animations, eased in and out. */
private fun swing(t: Float, duration: Float, delay: Float = 0f): Float {
    val p = cycle(t, duration * 2, delay) * 2
    val x = if (p <= 1) p else 2 - p
    return x * x * (3 - 2 * x)
}

private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

private fun DrawScope.drawIcon(c: WeatherCondition, k: IconColors, t: Float, moonLit: Path, still: Boolean) {
    val s = SPECS.getValue(c)

    if (s.sun) {
        val place: DrawScope.() -> Unit = {
            rotate(cycle(t, 40f) * 360f, pivot = Offset(32f, 32f)) { drawPath(RAYS, k.ray) }
            drawCircle(k.sun, 12.5f, Offset(32f, 32f))
        }
        if (s.sunPartly) translate(40f, 22f) { scale(.7f, pivot = Offset.Zero) { translate(-32f, -32f) { place() } } } else place()
    }
    if (s.moon) {
        val place: DrawScope.() -> Unit = {
            drawCircle(k.moonDark, 15f, Offset(30f, 32f))
            drawPath(moonLit, k.moon)
        }
        if (s.moonPartly) translate(40f, 22f) { scale(.72f, pivot = Offset.Zero) { translate(-30f, -32f) { place() } } } else place()
    }
    if (s.back) translate(30f, 4f) { scale(.56f, pivot = Offset.Zero) { drawPath(CLOUD, k.back) } }
    if (s.cloud) {
        val bob = lerp(-1f, 1f, swing(t, 3.2f))
        translate(s.cloudDx, s.cloudDy + bob) {
            scale(s.cloudScale, pivot = Offset.Zero) { drawPath(CLOUD, if (s.darkCloud) k.cloudDark else k.cloud) }
        }
    }
    s.items.forEach { p -> drawParticle(p, k, t, still) }
    if (s.bolt) {
        val f = cycle(t, 3f)
        val alpha = when {
            f < .58f || f > .66f -> 1f
            f < .60f -> lerp(1f, .2f, (f - .58f) / .02f)
            f <= .64f -> .2f
            else -> lerp(.2f, 1f, (f - .64f) / .02f)
        }
        drawPath(BOLT, k.bolt, alpha = if (still) 1f else alpha)
    }
    s.fogY?.let { ys ->
        val bars = listOf(Triple(6f, 48f, 0f), Triple(12f, 46f, -2f), Triple(4f, 40f, 0f))
        bars.forEachIndexed { i, (x, w, delay) ->
            val m = swing(t, 4f, delay)
            drawRoundRect(
                k.fog, Offset(x + lerp(-3f, 3f, m), ys[i]), Size(w, 6f), CornerRadius(3f), alpha = lerp(.8f, 1f, m),
            )
        }
    }
    if (s.gust) {
        val m = swing(t, 2.6f)
        translate(lerp(-2f, 2f, m), 0f) {
            drawPath(GUST, k.wind, alpha = lerp(.85f, 1f, m), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    if (s.wind) {
        WIND_LINES.forEachIndexed { i, line ->
            val m = swing(t, 2.6f, listOf(0f, -.9f, -1.7f)[i])
            translate(lerp(-2f, 2f, m), 0f) {
                drawPath(line, k.wind, alpha = lerp(.85f, 1f, m), style = Stroke(3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

private fun DrawScope.drawParticle(p: Particle, k: IconColors, t: Float, still: Boolean) {
    var dx = 0f
    var dy: Float
    var rot = 0f
    var alpha: Float
    when (p.type) {
        Item.FLAKE -> {
            val f = cycle(t, 2.6f, p.delay)
            dx = lerp(-1f, 2f, f); dy = lerp(-5f, 8f, f); rot = 120f * f
            alpha = if (f < .25f) f / .25f else 1 - (f - .25f) / .75f
        }
        Item.HAIL -> {
            val f = cycle(t, 1.6f, p.delay)
            dy = when {
                f < .65f -> lerp(-6f, 7f, (f / .65f).let { it * it })
                f < .78f -> lerp(7f, 4f, (f - .65f) / .13f)
                f < .90f -> lerp(4f, 7f, (f - .78f) / .12f)
                else -> 7f
            }
            alpha = when {
                f < .15f -> f / .15f
                f < .90f -> 1f
                else -> 1 - (f - .9f) / .1f
            }
        }
        else -> {
            val f = cycle(t, 1.5f, p.delay)
            dy = lerp(-5f, 8f, f * f)
            alpha = if (f < .2f) f / .2f else 1 - (f - .2f) / .8f
        }
    }
    if (still) {
        // A frozen frame of a falling animation would leave some particles half-faded.
        dx = 0f; dy = 0f; rot = 0f; alpha = 1f
    }
    translate(p.x + dx, p.y + dy) {
        scale(p.s, pivot = Offset.Zero) {
            rotate(rot, pivot = Offset.Zero) {
                when (p.type) {
                    Item.DROP -> drawPath(DROP, k.drop, alpha = alpha)
                    Item.ICE -> {
                        drawPath(DROP, k.ice, alpha = alpha)
                        drawPath(DROP, k.ice, alpha = alpha, style = Stroke(.9f))
                        drawPath(ICE_MARK, k.iceMark, alpha = alpha, style = Stroke(.7f, cap = StrokeCap.Round))
                    }
                    Item.FLAKE -> drawPath(FLAKE, k.flake, alpha = alpha, style = Stroke(1.3f, cap = StrokeCap.Round))
                    Item.HAIL -> drawCircle(k.hail, 3.4f, Offset.Zero, alpha = alpha)
                    Item.GRAIN -> drawCircle(k.hail, 1.8f, Offset.Zero, alpha = alpha)
                }
            }
        }
    }
}
