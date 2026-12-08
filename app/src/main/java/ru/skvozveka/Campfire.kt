package ru.skvozveka

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val flameShapes = listOf(
    "M-14 0 C-18 -18 -6 -26 -4 -44 C4 -30 16 -24 12 0 Z" to Color(0xFFFF8A2B),
    "M-8 0 C-10 -14 -2 -18 2 -32 C8 -20 12 -12 8 0 Z" to Color(0xFFFFC04A),
    "M-4 0 C-5 -8 0 -12 1 -18 C5 -10 6 -6 4 0 Z" to Color(0xFFFFF0B0),
)

internal enum class CampfireScene(
    val artHeight: Float, val x: Float, val y: Float, val flameScale: Float, val cropBias: Float = 0f,
) {
    MENU(844f, 196f, 532f, .84f),
    STONE(600f, 52f, 540f, 1f, cropBias = -.45f),
    FORTIFICATION(590f, .165f, .91f, .82f),
}

/** Place the flame above the logs using the same scale as the scene. */
@Composable
internal fun Campfire(scene: CampfireScene, effects: Int, modifier: Modifier = Modifier) {
    val phase = if (effects > 0) {
        rememberInfiniteTransition(label = "Campfire").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing)),
            label = "Campfire cycle",
        )
    } else null
    BoxWithConstraints(modifier) {
        val isFortification = scene == CampfireScene.FORTIFICATION
        val widthScale = maxWidth.value / 390f
        val heightScale = maxHeight.value / scene.artHeight
        val scale = if (isFortification) min(widthScale, heightScale) else max(widthScale, heightScale)
        val unit = scale.dp
        val fireX = if (isFortification) maxWidth * scene.x else
            (maxWidth - unit * 390f) * ((1f + scene.cropBias) / 2f) + unit * scene.x
        val fireY = if (isFortification) maxHeight * scene.y + unit * 14f else maxHeight - unit * (scene.artHeight - scene.y)
        Canvas(
            Modifier.absoluteOffset(fireX - unit * 30f, fireY - unit * 112f)
                .size(unit * 60f, unit * 117f)
                .graphicsLayer()
                .drawWithCache {
                    val flames = flameShapes.map { (shape, color) -> PathParser().parsePathString(shape).toPath() to color }
                    val scaleX = size.width / 60f
                    val scaleY = size.height / 117f
                    val flameScale = scene.flameScale
                    onDrawBehind {
                        // Read the animation only during drawing so the landscape and HUD stay idle.
                        val cycle = phase?.value ?: 0f
                        val angle = cycle * (2 * PI).toFloat()
                        withTransform({
                            translate(size.width / 2f, 112f * scaleY)
                            scale(scaleX, scaleY, Offset.Zero)
                        }) {
                            flames.forEachIndexed { index, (shape, color) ->
                                val flicker = if (phase == null) 0f else
                                    .09f * sin(angle * 2 + index * .85f) + .05f * sin(angle * 3 - index)
                                withTransform({
                                    rotate(flicker * 30f, Offset.Zero)
                                    scale(flameScale * (1f - flicker * .6f), flameScale * (1f + flicker), Offset.Zero)
                                }) { drawPath(shape, color) }
                            }
                            val sparks = when (effects) { 2 -> 5; 1 -> 3; else -> 0 }
                            for (index in 0 until sparks) {
                                val rise = (cycle + index * .23f) % 1f
                                val fade = 4f * rise * (1f - rise) * (1f - rise)
                                val drift = (index - 2) * 7f * rise + 4f * sin(rise * 4f + index)
                                drawCircle(Color(0xFFFFBC61).copy(alpha = fade), 1.4f - rise * .75f,
                                    Offset(drift, -flameScale * 30f - rise * (46f + index * 6f)))
                            }
                        }
                    }
                },
        ) {}
    }
}
