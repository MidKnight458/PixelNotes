package com.midknight.pixelnotes.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun MorphingLoaderIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    description: String = "Loading"
) {
    val infiniteTransition = rememberInfiniteTransition(label = "expressive_loader")
    val shapes = remember {
        listOf(
            RoundedPolygon.star(numVerticesPerRadius = 8, innerRadius = 0.7f, rounding = CornerRounding(0.15f)),
            RoundedPolygon.star(numVerticesPerRadius = 8, innerRadius = 0.8f, rounding = CornerRounding(0.2f)),
            RoundedPolygon.star(numVerticesPerRadius = 4, innerRadius = 0.75f, rounding = CornerRounding(0.4f)),
            RoundedPolygon(numVertices = 6, rounding = CornerRounding(0.4f)),
            RoundedPolygon.star(numVerticesPerRadius = 7, innerRadius = 0.85f, rounding = CornerRounding(0.3f)),
            RoundedPolygon.star(numVerticesPerRadius = 12, innerRadius = 0.9f, rounding = CornerRounding(0.25f))
        )
    }
    val morphs = remember {
        shapes.mapIndexed { index, shape ->
            Morph(shape, shapes[(index + 1) % shapes.size])
        }
    }

    val globalProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = shapes.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = shapes.size * 700, easing = LinearEasing)
        ),
        label = "morph_progress"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing)
        ),
        label = "morph_rotation"
    )

    val currentIndex = globalProgress.toInt() % shapes.size
    val rawFraction = globalProgress - globalProgress.toInt()
    val easedFraction = remember { CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f) }.transform(rawFraction)
    val scaleMultiplier = 1f + (0.06f * sin(rawFraction * PI).toFloat())
    val activeMorph = morphs[currentIndex]
    val shapeColor = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description }
    ) {
        val baseScale = this.size.width / 2f
        val path = activeMorph.toPath(easedFraction).asComposePath()
        withTransform({
            translate(left = center.x, top = center.y)
            scale(scaleX = baseScale * scaleMultiplier, scaleY = baseScale * scaleMultiplier, pivot = Offset.Zero)
            rotate(degrees = rotation, pivot = Offset.Zero)
        }) {
            drawPath(path = path, color = shapeColor)
        }
    }
}

@Composable
fun MorphingLoaderOverlay(statusText: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(1000f)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.36f))
            .pointerInput(Unit) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MorphingLoaderIndicator(size = 48.dp, description = statusText)
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun MorphingLoader() {
    MorphingLoaderIndicator()
}
