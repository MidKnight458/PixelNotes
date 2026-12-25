package com.midknight.pixelnotes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

private val SupporterRingBrush = Brush.sweepGradient(
    0.00f to Color(0xFF4D94FF),
    0.18f to Color(0xFF006BFF),
    0.42f to Color(0xFF0B84FF),
    0.62f to Color(0xFF1EA7FF),
    0.82f to Color(0xFF8B98FF),
    1.00f to Color(0xFF4D94FF)
)

@Composable
fun SupporterAvatar(
    photoUri: String?,
    showSupporterRing: Boolean,
    size: Dp,
    contentDescription: String?,
    gapColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val strokeWidth = if (size >= 60.dp) 3.5.dp else 2.5.dp
    val innerGap = if (size >= 60.dp) 3.dp else 2.dp
    val stateLabel = if (showSupporterRing) "Supporter badge active" else "Standard avatar"

    val baseModifier = modifier
        .size(size)
        .semantics(mergeDescendants = true) {
            if (contentDescription != null) {
                this.contentDescription = contentDescription
            }
            stateDescription = stateLabel
        }
        .let { current ->
            if (onClick != null) {
                current.clip(CircleShape).clickable(onClick = onClick)
            } else {
                current
            }
        }

    if (showSupporterRing) {
        Box(
            modifier = baseModifier.drawBehind {
                val strokePx = strokeWidth.toPx()
                val radius = (this.size.minDimension - strokePx) / 2f
                drawCircle(
                    brush = SupporterRingBrush,
                    radius = radius,
                    style = Stroke(width = strokePx)
                )
            },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(strokeWidth)
                    .clip(CircleShape)
                    .background(gapColor)
                    .padding(innerGap),
                contentAlignment = Alignment.Center
            ) {
                AvatarInnerContent(
                    photoUri = photoUri,
                    iconSize = size * 0.48f
                )
            }
        }
    } else {
        Box(
            modifier = baseModifier.clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AvatarInnerContent(
                photoUri = photoUri,
                iconSize = size * 0.5f
            )
        }
    }
}

@Composable
private fun AvatarInnerContent(
    photoUri: String?,
    iconSize: Dp
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (photoUri != null) {
            AsyncImage(
                model = photoUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
