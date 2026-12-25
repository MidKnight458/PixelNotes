package com.midknight.pixelnotes.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.domain.formatAudioDuration
import com.midknight.pixelnotes.ui.viewmodels.PendingRecordedAudio

@Composable
fun AudioRecordingBar(
    recordingDurationMs: Long,
    recordingAmplitude: Float,
    isPaused: Boolean,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    onStopAndSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val bars = remember { mutableStateListOf(*Array(12) { 0.14f }) }
    LaunchedEffect(recordingAmplitude, isPaused) {
        if (!isPaused) {
            val normalized = (recordingAmplitude / 14000f).coerceIn(0.12f, 1f)
            bars.removeAt(0)
            bars.add(normalized)
        }
    }

    val pulseAlpha = if (!isPaused) {
        val transition = rememberInfiniteTransition(label = "recPulse")
        val value by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(650),
                repeatMode = RepeatMode.Reverse
            ),
            label = "recPulseAlpha"
        )
        value
    } else {
        0.5f
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard recording?") },
            text = { Text("This voice note (${formatAudioDuration(recordingDurationMs)}) will be permanently deleted.") },
            confirmButton = {
                ExpressiveButton(
                    text = "Discard",
                    onClick = {
                        showDiscardConfirm = false
                        onCancel()
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); showDiscardConfirm = false }) {
                    Text("Keep recording")
                }
            }
        )
    }

    Surface(
        modifier = modifier
            .widthIn(max = 460.dp)
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        color = if (isPaused) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.errorContainer
        },
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(
                        if (isPaused) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error
                    )
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isPaused) {
                        "Paused · ${formatAudioDuration(recordingDurationMs)}"
                    } else {
                        "Recording · ${formatAudioDuration(recordingDurationMs)}"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isPaused) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .semantics { contentDescription = "Microphone input level" },
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bars.forEach { level ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((4f + level * 12f).dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPaused) {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                                    }
                                )
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    haptic.click()
                    onPauseResume()
                }
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPaused) "Resume recording" else "Pause recording",
                    tint = if (isPaused) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    }
                )
            }
            IconButton(
                onClick = {
                    haptic.click()
                    if (recordingDurationMs >= 1500L) {
                        showDiscardConfirm = true
                    } else {
                        onCancel()
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancel recording",
                    tint = if (isPaused) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    }
                )
            }
            Button(
                onClick = {
                    haptic.heavyClick()
                    onStopAndSave()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Done", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun AudioSaveReviewDialog(
    draft: PendingRecordedAudio,
    defaultTitle: String,
    onSave: (title: String, startPinPlacement: Boolean) -> Unit,
    onDiscard: () -> Unit
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var titleInput by remember(draft.filePath) { mutableStateOf(defaultTitle) }
    val hasAutoSelectionLink = draft.linkedObjectId != null

    AlertDialog(
        onDismissRequest = {},
        icon = {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Save voice note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Duration: ${formatAudioDuration(draft.durationMs)}" +
                        if (hasAutoSelectionLink) " · Linked to selected object" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Voice note name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        haptic.click()
                        onSave(titleInput.ifBlank { defaultTitle }, true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save & link to page object")
                }
            }
        },
        confirmButton = {
            ExpressiveButton(
                text = "Save",
                onClick = {
                    onSave(titleInput.ifBlank { defaultTitle }, false)
                },
                isSquareEdge = true
            )
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptic.heavyClick()
                    onDiscard()
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Discard")
            }
        }
    )
}

@Composable
fun FloatingAudioMiniPlayer(
    audios: List<AudioData>,
    activeAudioId: String?,
    isPlaying: Boolean,
    playbackProgress: Float,
    currentAudioDurationMs: Long,
    onTogglePlay: (AudioData) -> Unit,
    onSeek: (Float) -> Unit,
    onFocus: (AudioData) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeIndex = audios.indexOfFirst { it.id == activeAudioId }
    val activeAudio = if (activeIndex >= 0) audios[activeIndex] else null

    AnimatedVisibility(
        visible = activeAudio != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        activeAudio?.let { audio ->
            val effectiveDuration = if (currentAudioDurationMs > 0L) currentAudioDurationMs else audio.durationMs
            val elapsedMs = (playbackProgress.coerceIn(0f, 1f) * effectiveDuration).toLong()
            val context = LocalContext.current
            val haptic = remember { HapticManager(context) }

            Surface(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            haptic.click()
                            onTogglePlay(audio)
                        }
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause audio" else "Play audio"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = audio.displayTitle(activeIndex),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = "${formatAudioDuration(elapsedMs)} / ${formatAudioDuration(effectiveDuration)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AudioPlayerSlider(
                            progress = playbackProgress.coerceIn(0f, 1f),
                            isPlaying = isPlaying,
                            onProgressChange = onSeek,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.click()
                            onFocus(audio)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Focus linked object",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.click()
                            onStop()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close audio player"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioNotesBottomSheet(
    audios: List<Pair<Int, AudioData>>,
    activeAudioId: String?,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onRecordNew: () -> Unit,
    onTogglePlay: (pageIndex: Int, AudioData) -> Unit,
    onFocusAudio: (pageIndex: Int, AudioData) -> Unit,
    onRelinkAudio: (pageIndex: Int, AudioData) -> Unit,
    onRenameAudio: (pageIndex: Int, AudioData, String) -> Unit,
    onDeleteAudio: (pageIndex: Int, AudioData) -> Unit
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renamingTarget by remember { mutableStateOf<Pair<Int, AudioData>?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteConfirmTarget by remember { mutableStateOf<Pair<Int, AudioData>?>(null) }

    renamingTarget?.let { (pageIdx, audio) ->
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            title = { Text("Rename voice note") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Save",
                    onClick = {
                        onRenameAudio(pageIdx, audio, renameText)
                        renamingTarget = null
                    },
                    enabled = renameText.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); renamingTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteConfirmTarget?.let { (pageIdx, audio) ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete voice note?") },
            text = { Text("This voice note will be removed from page ${pageIdx + 1}.") },
            confirmButton = {
                ExpressiveButton(
                    text = "Delete",
                    onClick = {
                        onDeleteAudio(pageIdx, audio)
                        deleteConfirmTarget = null
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Voice notes",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (audios.isEmpty()) "No recordings in this note yet" else "${audios.size} recording${if (audios.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = {
                        haptic.click()
                        onDismiss()
                        onRecordNew()
                    },
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Record")
                }
            }

            if (audios.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Link audio to any sketch or text",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap Record, then pin the clip to an object to zoom right to it later.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(audios, key = { _, item -> item.second.id }) { index, (pageIdx, audio) ->
                        val isActive = audio.id == activeAudioId
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalIconButton(
                                    onClick = {
                                        haptic.click()
                                        onTogglePlay(pageIdx, audio)
                                        onFocusAudio(pageIdx, audio)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isActive && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isActive && isPlaying) "Pause" else "Play"
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = audio.displayTitle(index),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val linkLabel = if (audio.linkedObjectType != null) " · Linked" else ""
                                    Text(
                                        text = "Page ${pageIdx + 1} · ${formatAudioDuration(audio.durationMs)}$linkLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.click()
                                        onFocusAudio(pageIdx, audio)
                                        onDismiss()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MyLocation,
                                        contentDescription = "Zoom to voice note",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.click()
                                        onRelinkAudio(pageIdx, audio)
                                        onDismiss()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = "Pin to object",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.click()
                                        renameText = audio.displayTitle(index)
                                        renamingTarget = pageIdx to audio
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Rename voice note",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.heavyClick()
                                        deleteConfirmTarget = pageIdx to audio
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete voice note",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        }
    }
}
