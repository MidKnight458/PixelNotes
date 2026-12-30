package com.midknight.pixelnotes.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HighlightAlt
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertPageBreak
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.domain.PdfBitmapCache
import com.midknight.pixelnotes.domain.TextData
import com.midknight.pixelnotes.domain.ZipSecurity
import com.midknight.pixelnotes.domain.computeInfiniteFocusTransform
import com.midknight.pixelnotes.domain.computePaginatedFocusTransform
import com.midknight.pixelnotes.domain.computePaginatedPinchTransform
import com.midknight.pixelnotes.domain.isPalmRejectedByStylus
import com.midknight.pixelnotes.domain.settlePaginatedScale
import com.midknight.pixelnotes.ui.components.AudioNotesBottomSheet
import com.midknight.pixelnotes.ui.components.AudioRecordingBar
import com.midknight.pixelnotes.ui.components.AudioSaveReviewDialog
import com.midknight.pixelnotes.ui.components.DrawingCanvas
import com.midknight.pixelnotes.ui.components.ExpressiveButton
import com.midknight.pixelnotes.ui.components.ExpressiveDropdownMenu
import com.midknight.pixelnotes.ui.components.ExpressiveIconButton
import com.midknight.pixelnotes.ui.components.ExpressiveMenuItem
import com.midknight.pixelnotes.ui.components.ExpressiveMenuSectionHeader
import com.midknight.pixelnotes.ui.components.FloatingAudioMiniPlayer
import com.midknight.pixelnotes.ui.components.FrostedGlassSurface
import com.midknight.pixelnotes.ui.components.GlassSurfaceTone
import com.midknight.pixelnotes.ui.components.PagesSidebar
import com.midknight.pixelnotes.ui.theme.PixelNotesMotion
import com.midknight.pixelnotes.ui.viewmodels.DrawingTool
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
fun PdfPageBackground(pdfPath: String, pageIndex: Int) {
    var bitmap by remember(pdfPath, pageIndex) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(pdfPath, pageIndex) { mutableStateOf(false) }

    LaunchedEffect(pdfPath, pageIndex) {
        failed = false
        val rendered = withContext(Dispatchers.IO) {
            PdfBitmapCache.getOrRender(pdfPath, pageIndex)
        }
        if (rendered != null) {
            bitmap = rendered.asImageBitmap()
        } else {
            failed = true
        }
    }

    when {
        bitmap != null -> Image(
            bitmap = bitmap!!,
            contentDescription = "PDF page ${pageIndex + 1}",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        failed -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Unable to render page",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        else -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
fun PaperTemplate(style: Int, modifier: Modifier = Modifier) {
    if (style == 0) return
    Canvas(modifier = modifier) {
        val spacing = 30.dp.toPx()
        val color = Color.LightGray.copy(alpha = 0.5f)
        when (style) {
            1 -> {
                var y = spacing
                while (y < size.height) {
                    drawLine(color, Offset(0f, y), Offset(size.width, y), 2f)
                    y += spacing
                }
            }
            2 -> {
                var x = spacing
                while (x < size.width) {
                    drawLine(color, Offset(x, 0f), Offset(x, size.height), 2f)
                    x += spacing
                }
                var y = spacing
                while (y < size.height) {
                    drawLine(color, Offset(0f, y), Offset(size.width, y), 2f)
                    y += spacing
                }
            }
            3 -> {
                var y = spacing
                while (y < size.height) {
                    var x = spacing
                    while (x < size.width) {
                        drawCircle(color, 2f, Offset(x, y))
                        x += spacing
                    }
                    y += spacing
                }
            }
        }
    }
}

@Composable
fun DrawingTopBar(
    title: String,
    screenWidthDp: Int,
    isInfiniteCanvas: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    fingerDrawingEnabled: Boolean,
    showPagesPanel: Boolean,
    showBottomBar: Boolean,
    activePaperStyle: Int,
    canvasColors: List<Int>,
    activeCanvasColor: Int = -1,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleFingerDrawing: () -> Unit,
    onTogglePagesPanel: () -> Unit,
    onResetView: () -> Unit,
    onToggleBottomBar: () -> Unit,
    onOpenRenameDialog: () -> Unit,
    onAddPage: () -> Unit,
    onImportImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordAudio: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePxNote: () -> Unit,
    onSharePxNote: () -> Unit,
    onSelectPaperStyle: (Int) -> Unit,
    onSelectCanvasColor: (Int) -> Unit,
    onPickBackgroundImage: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val isCompactPhone = screenWidthDp < 600
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var showInsertMenu by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showPaperMenu by remember { mutableStateOf(false) }
    var showCanvasColorMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showCanvasStyleDialog by remember { mutableStateOf(false) }

    if (showCanvasStyleDialog) {
        AlertDialog(
            onDismissRequest = { showCanvasStyleDialog = false },
            title = { Text("Page style") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Paper template",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Blank", "Lined", "Grid", "Dots").forEachIndexed { styleIdx, label ->
                            SegmentedButton(
                                selected = activePaperStyle == styleIdx,
                                onClick = { haptic.tick(); onSelectPaperStyle(styleIdx) },
                                shape = SegmentedButtonDefaults.itemShape(index = styleIdx, count = 4),
                                icon = {}
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                    Text(
                        text = "Canvas color",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        canvasColors.forEach { colorArgb ->
                            val isSelectedColor = activeCanvasColor == colorArgb
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (colorArgb == -1) Color.White else Color(colorArgb))
                                    .border(
                                        width = if (isSelectedColor) 2.5.dp else 1.5.dp,
                                        color = if (isSelectedColor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        haptic.click()
                                        onSelectCanvasColor(colorArgb)
                                        showCanvasStyleDialog = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelectedColor) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected color",
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            haptic.click()
                            showCanvasStyleDialog = false
                            onPickBackgroundImage()
                        }
                    ) {
                        Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set page background image")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { haptic.click(); showCanvasStyleDialog = false }) { Text("Done") }
            }
        )
    }

    val insertMenu: @Composable () -> Unit = {
        ExpressiveDropdownMenu(expanded = showInsertMenu, onDismissRequest = { showInsertMenu = false }) {
            ExpressiveMenuSectionHeader(title = "Insert")
            if (!isInfiniteCanvas) {
                ExpressiveMenuItem(
                    text = "Add Page",
                    leadingIcon = Icons.Rounded.InsertPageBreak,
                    onClick = {
                        showInsertMenu = false
                        onAddPage()
                    }
                )
            }
            ExpressiveMenuItem(
                text = "Import Image",
                leadingIcon = Icons.Rounded.Image,
                onClick = {
                    showInsertMenu = false
                    onImportImage()
                }
            )
            ExpressiveMenuItem(
                text = "Take Photo",
                leadingIcon = Icons.Rounded.PhotoCamera,
                onClick = {
                    showInsertMenu = false
                    onTakePhoto()
                }
            )
            ExpressiveMenuItem(
                text = "Record Audio",
                leadingIcon = Icons.Rounded.Mic,
                onClick = {
                    showInsertMenu = false
                    onRecordAudio()
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            ExpressiveMenuItem(
                text = "Rename Note",
                leadingIcon = Icons.Rounded.Edit,
                onClick = {
                    showInsertMenu = false
                    onOpenRenameDialog()
                }
            )
        }
    }

    val exportMenu: @Composable () -> Unit = {
        ExpressiveDropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
            ExpressiveMenuSectionHeader(title = "Export")
            ExpressiveMenuItem(
                text = "Save as PDF",
                leadingIcon = Icons.Rounded.PictureAsPdf,
                onClick = {
                    showExportMenu = false
                    onSavePdf()
                }
            )
            ExpressiveMenuItem(
                text = "Share as PDF",
                leadingIcon = Icons.Rounded.Share,
                onClick = {
                    showExportMenu = false
                    onSharePdf()
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            ExpressiveMenuItem(
                text = "Save as .pxnote",
                leadingIcon = Icons.Rounded.FileUpload,
                onClick = {
                    showExportMenu = false
                    onSavePxNote()
                }
            )
            ExpressiveMenuItem(
                text = "Share as .pxnote",
                leadingIcon = Icons.Rounded.Share,
                onClick = {
                    showExportMenu = false
                    onSharePxNote()
                }
            )
        }
    }

    if (isCompactPhone) {
        FrostedGlassSurface(
            hazeState = hazeState,
            shape = CircleShape,
            tone = GlassSurfaceTone.STANDARD,
            blurRadius = 22.dp,
            shadowElevation = 4.dp,
            modifier = modifier.pointerInput(Unit) {}
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ExpressiveIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tooltip = "Back",
                    onClick = onBack,
                    size = 40.dp
                )
                CapsuleDivider()
                ExpressiveIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    tooltip = "Undo",
                    onClick = onUndo,
                    enabled = canUndo,
                    size = 40.dp
                )
                ExpressiveIconButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Redo",
                    tooltip = "Redo",
                    onClick = onRedo,
                    enabled = canRedo,
                    size = 40.dp
                )
                CapsuleDivider()
                ExpressiveIconButton(
                    icon = if (fingerDrawingEnabled) Icons.Rounded.TouchApp else Icons.Rounded.PanTool,
                    contentDescription = if (fingerDrawingEnabled) "Finger drawing on" else "Stylus only",
                    tooltip = if (fingerDrawingEnabled) "Finger drawing on" else "Stylus only",
                    onClick = onToggleFingerDrawing,
                    selected = fingerDrawingEnabled,
                    size = 40.dp
                )
                if (!isInfiniteCanvas) {
                    ExpressiveIconButton(
                        icon = Icons.Rounded.Layers,
                        contentDescription = "Pages",
                        tooltip = "Pages",
                        onClick = onTogglePagesPanel,
                        selected = showPagesPanel,
                        size = 40.dp
                    )
                } else {
                    ExpressiveIconButton(
                        icon = Icons.Rounded.FilterCenterFocus,
                        contentDescription = "Reset view",
                        tooltip = "Reset view",
                        onClick = onResetView,
                        size = 40.dp
                    )
                }
                Box {
                    ExpressiveIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Insert",
                        tooltip = "Insert",
                        onClick = { showInsertMenu = true },
                        size = 40.dp
                    )
                    insertMenu()
                }
                Box {
                    ExpressiveIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tooltip = "More options",
                        onClick = { showMoreMenu = true },
                        size = 40.dp
                    )
                    ExpressiveDropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        ExpressiveMenuItem(
                            text = "Rename: $title",
                            leadingIcon = Icons.Rounded.Edit,
                            onClick = {
                                showMoreMenu = false
                                onOpenRenameDialog()
                            }
                        )
                        ExpressiveMenuItem(
                            text = "Page style & background",
                            leadingIcon = Icons.Rounded.Tune,
                            onClick = {
                                showMoreMenu = false
                                showCanvasStyleDialog = true
                            }
                        )
                        ExpressiveMenuItem(
                            text = if (showBottomBar) "Hide toolbar" else "Show toolbar",
                            leadingIcon = if (showBottomBar) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            onClick = {
                                showMoreMenu = false
                                onToggleBottomBar()
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        ExpressiveMenuItem(
                            text = "Save as PDF",
                            leadingIcon = Icons.Rounded.PictureAsPdf,
                            onClick = {
                                showMoreMenu = false
                                onSavePdf()
                            }
                        )
                        ExpressiveMenuItem(
                            text = "Share as PDF",
                            leadingIcon = Icons.Rounded.Share,
                            onClick = {
                                showMoreMenu = false
                                onSharePdf()
                            }
                        )
                        ExpressiveMenuItem(
                            text = "Save as .pxnote",
                            leadingIcon = Icons.Rounded.FileUpload,
                            onClick = {
                                showMoreMenu = false
                                onSavePxNote()
                            }
                        )
                        ExpressiveMenuItem(
                            text = "Share as .pxnote",
                            leadingIcon = Icons.Rounded.Share,
                            onClick = {
                                showMoreMenu = false
                                onSharePxNote()
                            }
                        )
                    }
                }
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FrostedGlassSurface(
                    hazeState = hazeState,
                    shape = CircleShape,
                    tone = GlassSurfaceTone.STANDARD,
                    blurRadius = 22.dp,
                    shadowElevation = 4.dp
                ) {
                    ExpressiveIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tooltip = "Back",
                        onClick = onBack
                    )
                }
                FrostedGlassSurface(
                    onClick = { haptic.click(); onOpenRenameDialog() },
                    hazeState = hazeState,
                    shape = CircleShape,
                    tone = GlassSurfaceTone.STANDARD,
                    blurRadius = 22.dp,
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                    )
                }
            }

            FrostedGlassSurface(
                hazeState = hazeState,
                shape = CircleShape,
                tone = GlassSurfaceTone.STANDARD,
                blurRadius = 22.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.pointerInput(Unit) {}
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ExpressiveIconButton(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tooltip = "Undo",
                        onClick = onUndo,
                        enabled = canUndo
                    )
                    ExpressiveIconButton(
                        icon = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tooltip = "Redo",
                        onClick = onRedo,
                        enabled = canRedo
                    )
                    CapsuleDivider()
                    Box {
                        ExpressiveIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Insert",
                            tooltip = "Insert",
                            onClick = { showInsertMenu = true }
                        )
                        insertMenu()
                    }
                    Box {
                        ExpressiveIconButton(
                            icon = Icons.Rounded.IosShare,
                            contentDescription = "Export and share",
                            tooltip = "Export",
                            onClick = { showExportMenu = true }
                        )
                        exportMenu()
                    }
                    CapsuleDivider()
                    if (!isInfiniteCanvas) {
                        ExpressiveIconButton(
                            icon = Icons.Rounded.Layers,
                            contentDescription = "Pages",
                            tooltip = "Pages",
                            onClick = onTogglePagesPanel,
                            selected = showPagesPanel
                        )
                    }
                    ExpressiveIconButton(
                        icon = if (showBottomBar) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (showBottomBar) "Hide toolbar" else "Show toolbar",
                        tooltip = if (showBottomBar) "Hide toolbar" else "Show toolbar",
                        onClick = onToggleBottomBar,
                        selected = !showBottomBar
                    )
                    ExpressiveIconButton(
                        icon = if (fingerDrawingEnabled) Icons.Rounded.TouchApp else Icons.Rounded.PanTool,
                        contentDescription = if (fingerDrawingEnabled) "Finger drawing on" else "Stylus only",
                        tooltip = if (fingerDrawingEnabled) "Finger Drawing: On" else "Stylus Only",
                        onClick = onToggleFingerDrawing,
                        selected = fingerDrawingEnabled
                    )
                    Box {
                        val paperIcon = when (activePaperStyle) {
                            1 -> Icons.Rounded.ViewHeadline
                            2 -> Icons.Rounded.GridOn
                            3 -> Icons.Rounded.Grain
                            else -> Icons.Rounded.CheckBoxOutlineBlank
                        }
                        ExpressiveIconButton(
                            icon = paperIcon,
                            contentDescription = "Paper style",
                            tooltip = "Paper style",
                            onClick = { showPaperMenu = true }
                        )
                        ExpressiveDropdownMenu(expanded = showPaperMenu, onDismissRequest = { showPaperMenu = false }) {
                            ExpressiveMenuSectionHeader(title = "Paper template")
                            ExpressiveMenuItem(
                                text = "Blank",
                                leadingIcon = Icons.Rounded.CheckBoxOutlineBlank,
                                selected = activePaperStyle == 0,
                                onClick = { onSelectPaperStyle(0); showPaperMenu = false }
                            )
                            ExpressiveMenuItem(
                                text = "Lined",
                                leadingIcon = Icons.Rounded.ViewHeadline,
                                selected = activePaperStyle == 1,
                                onClick = { onSelectPaperStyle(1); showPaperMenu = false }
                            )
                            ExpressiveMenuItem(
                                text = "Grid",
                                leadingIcon = Icons.Rounded.GridOn,
                                selected = activePaperStyle == 2,
                                onClick = { onSelectPaperStyle(2); showPaperMenu = false }
                            )
                            ExpressiveMenuItem(
                                text = "Dotted",
                                leadingIcon = Icons.Rounded.Grain,
                                selected = activePaperStyle == 3,
                                onClick = { onSelectPaperStyle(3); showPaperMenu = false }
                            )
                        }
                    }
                    Box {
                        ExpressiveIconButton(
                            icon = Icons.Rounded.FormatColorFill,
                            contentDescription = "Canvas color",
                            tooltip = "Canvas color",
                            onClick = { showCanvasColorMenu = true }
                        )
                        ExpressiveDropdownMenu(expanded = showCanvasColorMenu, onDismissRequest = { showCanvasColorMenu = false }) {
                            ExpressiveMenuSectionHeader(title = "Canvas color")
                            canvasColors.forEach { colorArgb ->
                                val isSelectedColor = activeCanvasColor == colorArgb
                                ExpressiveMenuItem(
                                    text = if (colorArgb == -1) "Default White" else "Solid Color",
                                    selected = isSelectedColor,
                                    trailingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(if (colorArgb == -1) Color.White else Color(colorArgb))
                                                .border(
                                                    if (isSelectedColor) 2.dp else 1.dp,
                                                    if (isSelectedColor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                    CircleShape
                                                )
                                        )
                                    },
                                    onClick = {
                                        onSelectCanvasColor(colorArgb)
                                        showCanvasColorMenu = false
                                    }
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ExpressiveMenuItem(
                                text = "Set Page Background",
                                leadingIcon = Icons.Rounded.Wallpaper,
                                onClick = {
                                    showCanvasColorMenu = false
                                    onPickBackgroundImage()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapsuleDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(22.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingScreen(viewModel: NotesViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val coroutineScope = rememberCoroutineScope()
    val customFonts by viewModel.customFonts.collectAsState()
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val isCompactPhone = screenWidth < 600
    val listState = rememberLazyListState()

    val backgroundPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.setActivePageBackgroundFromUri(it.toString()) }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.addFloatingImageToPage(viewModel.activePageIndex, it.toString()) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) viewModel.pendingCameraUri?.let {
            viewModel.addFloatingImageToPage(viewModel.activePageIndex, it.toString())
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startRecording(context)
        } else {
            Toast.makeText(context, "Microphone permission is required to record audio", Toast.LENGTH_SHORT).show()
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            viewModel.exportCurrentNoteAsPdf(context, it) { _, message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val pxNoteExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let {
            viewModel.exportCurrentNoteAsPxNote(context, it) { _, message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val startAudioRecording = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startRecording(context)
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    var showToolOptions by remember { mutableStateOf(false) }
    var showPagesPanel by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showBottomBar by remember { mutableStateOf(true) }
    var showContextMenu by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showRenameNoteDialog by remember { mutableStateOf(false) }
    var renameNoteInput by remember { mutableStateOf("") }

    var isTextEditing by remember { mutableStateOf(false) }
    var editingTextData by remember { mutableStateOf<TextData?>(null) }
    var currentTextInput by remember { mutableStateOf("") }
    var selectedFontName by remember { mutableStateOf("Default") }
    var fontMenuExpanded by remember { mutableStateOf(false) }
    var textEditPageIndex by remember { mutableIntStateOf(-1) }
    var textEditVirtualPos by remember { mutableStateOf(Offset.Zero) }

    var isMultiTouchActive by remember { mutableStateOf(false) }
    var lastMultiTouchEndTimeMs by remember { mutableLongStateOf(0L) }
    var lastStylusActiveTimeMs by remember { mutableLongStateOf(0L) }

    val canvasColors = listOf(
        -1,
        0xFFFFFFFF.toInt(),
        0xFFF5F5DC.toInt(),
        0xFFE0F2F1.toInt(),
        0xFFFCE4EC.toInt(),
        0xFFFFF3E0.toInt()
    )

    val allNoteAudios = viewModel.currentPages.flatMapIndexed { pIdx, page ->
        page.audioData.map { pIdx to it }
    }
    val activePageAudios = viewModel.currentPages.getOrNull(viewModel.activePageIndex)?.audioData ?: emptyList()
    val safeStem = ZipSecurity.sanitizeFileName(viewModel.currentTitle, "note")
    val sidebarContent: @Composable () -> Unit = {
        PagesSidebar(
            pages = viewModel.currentPages,
            activePageIndex = viewModel.activePageIndex,
            hasCopiedPage = viewModel.hasCopiedPage,
            onSelectPage = { index ->
                viewModel.activePageIndex = index
                coroutineScope.launch { listState.animateScrollToItem(index) }
            },
            onAddPage = { viewModel.addNewPage() },
            onInsertPageBefore = { index -> viewModel.insertPageAt(index) },
            onInsertPageAfter = { index -> viewModel.insertPageAt(index + 1) },
            onCopyPage = { index ->
                viewModel.copyPageAt(index)
                Toast.makeText(context, "Page ${index + 1} copied", Toast.LENGTH_SHORT).show()
            },
            onPastePageAfter = { index ->
                if (viewModel.pastePageAfter(index)) {
                    Toast.makeText(context, "Page pasted", Toast.LENGTH_SHORT).show()
                }
            },
            onDuplicatePage = { index -> viewModel.duplicatePageAt(index) },
            onMovePage = { from, to -> viewModel.movePage(from, to) },
            onUpdatePagePaperStyle = { index, style -> viewModel.updatePagePaperStyle(index, style) },
            onClearPage = { index -> viewModel.clearPageAt(index) },
            onDeletePage = { index -> viewModel.deletePageAt(index) },
            onCollapse = { showPagesPanel = false },
            sidebarWidth = if (isCompactPhone) 156.dp else 172.dp,
            hazeState = null
        )
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.surfaceContainer) { paddingValues ->
        Row(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            if (!isCompactPhone && !viewModel.isCurrentNoteInfinite) {
                AnimatedVisibility(
                    visible = showPagesPanel,
                    enter = expandHorizontally(
                        expandFrom = Alignment.Start,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + slideInHorizontally(initialOffsetX = { -it }),
                    exit = shrinkHorizontally(
                        shrinkTowards = Alignment.Start,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + slideOutHorizontally(targetOffsetX = { -it })
                ) {
                    sidebarContent()
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
            val maxHeightPx = constraints.maxHeight.toFloat()
            val scaleAnim = remember { Animatable(1f) }
            val offsetAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
            var viewportSize by remember { mutableStateOf(IntSize.Zero) }
            val canvasHazeState = rememberHazeState()

            val currentScale = scaleAnim.value
            val currentOffset = offsetAnim.value
            val focusRequest = viewModel.pendingAudioFocusRequest

            LaunchedEffect(focusRequest) {
                val target = focusRequest ?: return@LaunchedEffect
                if (viewModel.isCurrentNoteInfinite) {
                    val vp = if (viewportSize.width > 0 && viewportSize.height > 0) {
                        Size(viewportSize.width.toFloat(), viewportSize.height.toFloat())
                    } else {
                        Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
                    }
                    val (pan, zoom) = computeInfiniteFocusTransform(
                        anchorX = target.x,
                        anchorY = target.y,
                        anchorWidth = target.width,
                        anchorHeight = target.height,
                        viewportSize = vp
                    )
                    viewModel.cameraPan = pan
                    viewModel.cameraZoom = zoom
                } else {
                    if (target.pageIndex in viewModel.currentPages.indices) {
                        viewModel.activePageIndex = target.pageIndex
                        listState.animateScrollToItem(target.pageIndex)
                    }
                    val vp = Size(
                        viewportSize.width.coerceAtLeast(constraints.maxWidth).toFloat(),
                        viewportSize.height.coerceAtLeast(constraints.maxHeight).toFloat()
                    )
                    val (scale, offset) = computePaginatedFocusTransform(
                        anchorX = target.x,
                        anchorY = target.y,
                        anchorWidth = target.width,
                        anchorHeight = target.height,
                        viewportSize = vp
                    )
                    launch { scaleAnim.animateTo(scale, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) }
                    launch { offsetAnim.animateTo(offset, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) }
                }
                viewModel.pendingAudioFocusRequest = null
            }

            LaunchedEffect(viewModel.focusedAudioHighlightId) {
                if (viewModel.focusedAudioHighlightId != null) {
                    kotlinx.coroutines.delay(2400L)
                    viewModel.focusedAudioHighlightId = null
                }
            }

            LaunchedEffect(listState) {
                snapshotFlow { listState.layoutInfo }.collect { layoutInfo ->
                    val visibleItems = layoutInfo.visibleItemsInfo
                    if (visibleItems.isNotEmpty()) {
                        val viewportCenter = layoutInfo.viewportStartOffset + (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) / 2
                        val mostVisible = visibleItems.minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                        mostVisible?.let { viewModel.activePageIndex = it.index }
                    }
                }
            }

            val resetPaginatedZoom: () -> Unit = {
                coroutineScope.launch {
                    launch { scaleAnim.animateTo(1f, PixelNotesMotion.defaultSpatialFloat()) }
                    launch {
                        offsetAnim.animateTo(
                            Offset.Zero,
                            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                }
            }

            if (viewModel.isCurrentNoteInfinite) {
                val page = viewModel.currentPages.firstOrNull()
                if (page != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = canvasHazeState)
                            .background(if (page.canvasColor == -1) Color(0xFFF5F5F5) else Color(page.canvasColor))
                            .clipToBounds()
                    ) {
                        DrawingCanvas(
                            pageIndex = 0,
                            isInfiniteCanvas = true,
                            cameraResetTrigger = viewModel.cameraResetTrigger,
                            cameraPan = viewModel.cameraPan,
                            cameraZoom = viewModel.cameraZoom,
                            strokes = page.drawingData,
                            selectedStrokes = if (viewModel.selectionPageIndex == 0) viewModel.selectedStrokes else emptyList(),
                            texts = page.textData,
                            selectedTexts = if (viewModel.selectionPageIndex == 0) viewModel.selectedTexts else emptyList(),
                            images = page.imageData,
                            selectedImages = if (viewModel.selectionPageIndex == 0) viewModel.selectedImages else emptyList(),
                            customFonts = customFonts,
                            isSelectionActiveOnPage = viewModel.selectionPageIndex == 0,
                            isClipboardEmpty = viewModel.isClipboardEmpty,
                            selectionMode = viewModel.selectionMode,
                            currentColor = viewModel.currentColor,
                            currentStrokeWidth = viewModel.currentStrokeWidth,
                            currentEraserWidth = viewModel.currentEraserWidth,
                            currentTool = viewModel.currentTool,
                            eraserType = viewModel.eraserType,
                            fingerDrawingEnabled = viewModel.fingerDrawingEnabled,
                            isMultiTouchActive = isMultiTouchActive,
                            lastMultiTouchEndTimeMs = lastMultiTouchEndTimeMs,
                            onStylusActivity = { active ->
                                if (active) lastStylusActiveTimeMs = System.currentTimeMillis()
                            },
                            onMultiTouchStateChange = { active ->
                                isMultiTouchActive = active
                                if (!active) lastMultiTouchEndTimeMs = System.currentTimeMillis()
                            },
                            onStrokeAdd = { viewModel.addStrokeToPage(0, it) },
                            onStrokeRemove = { viewModel.removeStrokeFromPage(0, it) },
                            onStrokesRemove = { viewModel.removeStrokesFromPage(0, it) },
                            onTextToolTap = { x, y ->
                                textEditPageIndex = 0
                                editingTextData = null
                                currentTextInput = ""
                                selectedFontName = viewModel.currentFontName
                                isTextEditing = true
                                textEditVirtualPos = Offset(x, y)
                            },
                            onTextEdit = { textData ->
                                textEditPageIndex = 0
                                editingTextData = textData
                                currentTextInput = textData.text
                                selectedFontName = textData.fontName
                                isTextEditing = true
                            },
                            onProcessSelection = { points -> viewModel.processSelection(0, points) },
                            onMoveSelection = { dx, dy -> viewModel.moveSelection(dx, dy) },
                            onScaleSelection = { s, px, py -> viewModel.scaleSelection(s, px, py) },
                            onCommitSelection = { viewModel.commitSelection() },
                            onSelectionLongPress = { showContextMenu = true },
                            onCameraChange = { p, z ->
                                viewModel.cameraPan = p
                                viewModel.cameraZoom = z
                            },
                            audios = page.audioData,
                            focusedAudioHighlightId = viewModel.focusedAudioHighlightId,
                            isPinPlacementMode = viewModel.pendingAudioPinPlacementId != null,
                            onAudioPinPlace = { x, y ->
                                viewModel.pendingAudioPinPlacementId?.let { id ->
                                    viewModel.linkAudioToLocation(0, id, x, y)
                                }
                            },
                            onAudioPinTap = { audio ->
                                viewModel.playAudio(audio.uri, audio.id, 0)
                                viewModel.requestFocusOnAudio(0, audio)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                val density = LocalDensity.current
                val baseHeightDp = with(density) { (maxHeightPx * 0.90f).toDp() }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = canvasHazeState)
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .onSizeChanged { viewportSize = it }
                                .pointerInput(showPagesPanel) {
                                    if (showPagesPanel) return@pointerInput
                                    awaitPointerEventScope {
                                        while (true) {
                                            val initial = awaitPointerEvent(PointerEventPass.Initial)
                                            val touches = initial.changes.filter { it.pressed && it.type == PointerType.Touch }
                                            if (touches.size >= 2) {
                                                isMultiTouchActive = true
                                                var prevCount = touches.size
                                                var stillDown = true
                                                try {
                                                    while (stillDown) {
                                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                                        val currentTouches = ev.changes.filter { it.pressed && it.type == PointerType.Touch }
                                                        val touchCount = currentTouches.size
                                                        if (touchCount >= 2 && prevCount >= 2 && viewportSize.width > 0 && viewportSize.height > 0) {
                                                            val zoomChange = ev.calculateZoom()
                                                            val panChange = ev.calculatePan()
                                                            val centroid = ev.calculateCentroid(useCurrent = false)
                                                            val result = computePaginatedPinchTransform(
                                                                currentScale = scaleAnim.value,
                                                                currentOffset = offsetAnim.value,
                                                                zoomChange = zoomChange,
                                                                panChange = panChange,
                                                                centroid = centroid,
                                                                viewportSize = Size(
                                                                    viewportSize.width.toFloat(),
                                                                    viewportSize.height.toFloat()
                                                                )
                                                            )
                                                            coroutineScope.launch {
                                                                scaleAnim.snapTo(result.scale)
                                                                offsetAnim.snapTo(result.offset)
                                                                if (result.verticalScrollDelta != 0f) {
                                                                    listState.dispatchRawDelta(result.verticalScrollDelta)
                                                                }
                                                            }
                                                            ev.changes.forEach { it.consume() }
                                                        } else if (touchCount >= 2) {
                                                            ev.changes.forEach { it.consume() }
                                                        }
                                                        prevCount = touchCount
                                                        stillDown = ev.changes.any { it.pressed && it.type == PointerType.Touch }
                                                    }
                                                } finally {
                                                    lastMultiTouchEndTimeMs = System.currentTimeMillis()
                                                    isMultiTouchActive = false
                                                    val targetScale = settlePaginatedScale(scaleAnim.value)
                                                    val shouldRecenter = targetScale <= 1f && offsetAnim.value != Offset.Zero
                                                    if (abs(targetScale - scaleAnim.value) > 0.001f || shouldRecenter) {
                                                        coroutineScope.launch {
                                                            if (abs(targetScale - scaleAnim.value) > 0.001f) {
                                                                launch { scaleAnim.animateTo(targetScale, PixelNotesMotion.defaultSpatialFloat()) }
                                                            }
                                                            if (shouldRecenter) {
                                                                launch {
                                                                    offsetAnim.animateTo(
                                                                        Offset.Zero,
                                                                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val allowSingleFingerScroll = !viewModel.fingerDrawingEnabled &&
                                currentScale <= 1.02f &&
                                !isMultiTouchActive &&
                                !isPalmRejectedByStylus(System.currentTimeMillis(), lastStylusActiveTimeMs)

                            LazyColumn(
                                state = listState,
                                userScrollEnabled = allowSingleFingerScroll,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = currentScale,
                                        scaleY = currentScale,
                                        translationX = currentOffset.x,
                                        translationY = currentOffset.y
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                contentPadding = PaddingValues(top = 84.dp, bottom = 140.dp),
                                verticalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                items(viewModel.currentPages.size) { index ->
                                    val page = viewModel.currentPages[index]
                                    Box(
                                        modifier = Modifier
                                            .height(baseHeightDp)
                                            .aspectRatio(1f / 1.414f)
                                            .shadow(6.dp)
                                            .background(if (page.canvasColor == -1) Color.White else Color(page.canvasColor))
                                    ) {
                                        PaperTemplate(style = page.paperStyle, modifier = Modifier.fillMaxSize())
                                        page.backgroundUri?.let { uriStr ->
                                            if (uriStr.contains("?pdfPage=")) {
                                                val parts = uriStr.split("?pdfPage=")
                                                PdfPageBackground(pdfPath = parts[0], pageIndex = parts[1].toInt())
                                            } else {
                                                val resolvedBg = if (uriStr.startsWith("internal://")) {
                                                    val fileName = ZipSecurity.sanitizeFileName(uriStr.removePrefix("internal://"), "bg.jpg")
                                                    java.io.File(context.filesDir, "inserted_images/$fileName").absolutePath
                                                } else {
                                                    uriStr
                                                }
                                                AsyncImage(
                                                    model = resolvedBg,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                        DrawingCanvas(
                                            pageIndex = index,
                                            isInfiniteCanvas = false,
                                            cameraResetTrigger = viewModel.cameraResetTrigger,
                                            cameraPan = viewModel.cameraPan,
                                            cameraZoom = viewModel.cameraZoom,
                                            strokes = page.drawingData,
                                            selectedStrokes = if (viewModel.selectionPageIndex == index) viewModel.selectedStrokes else emptyList(),
                                            texts = page.textData,
                                            selectedTexts = if (viewModel.selectionPageIndex == index) viewModel.selectedTexts else emptyList(),
                                            images = page.imageData,
                                            selectedImages = if (viewModel.selectionPageIndex == index) viewModel.selectedImages else emptyList(),
                                            customFonts = customFonts,
                                            isSelectionActiveOnPage = viewModel.selectionPageIndex == index,
                                            isClipboardEmpty = viewModel.isClipboardEmpty,
                                            selectionMode = viewModel.selectionMode,
                                            currentColor = viewModel.currentColor,
                                            currentStrokeWidth = viewModel.currentStrokeWidth,
                                            currentEraserWidth = viewModel.currentEraserWidth,
                                            currentTool = viewModel.currentTool,
                                            eraserType = viewModel.eraserType,
                                            fingerDrawingEnabled = viewModel.fingerDrawingEnabled,
                                            isMultiTouchActive = isMultiTouchActive,
                                            lastMultiTouchEndTimeMs = lastMultiTouchEndTimeMs,
                                            onStylusActivity = { active ->
                                                if (active) lastStylusActiveTimeMs = System.currentTimeMillis()
                                            },
                                            onStrokeAdd = { viewModel.addStrokeToPage(index, it) },
                                            onStrokeRemove = { viewModel.removeStrokeFromPage(index, it) },
                                            onStrokesRemove = { viewModel.removeStrokesFromPage(index, it) },
                                            onTextToolTap = { x, y ->
                                                textEditPageIndex = index
                                                editingTextData = null
                                                currentTextInput = ""
                                                selectedFontName = viewModel.currentFontName
                                                isTextEditing = true
                                                textEditVirtualPos = Offset(x, y)
                                            },
                                            onTextEdit = { textData ->
                                                textEditPageIndex = index
                                                editingTextData = textData
                                                currentTextInput = textData.text
                                                selectedFontName = textData.fontName
                                                isTextEditing = true
                                            },
                                            onProcessSelection = { points -> viewModel.processSelection(index, points) },
                                            onMoveSelection = { dx, dy -> viewModel.moveSelection(dx, dy) },
                                            onScaleSelection = { s, px, py -> viewModel.scaleSelection(s, px, py) },
                                            onCommitSelection = { viewModel.commitSelection() },
                                            onSelectionLongPress = { showContextMenu = true },
                                            onCameraChange = { _, _ -> },
                                            audios = page.audioData,
                                            focusedAudioHighlightId = viewModel.focusedAudioHighlightId,
                                            isPinPlacementMode = viewModel.pendingAudioPinPlacementId != null,
                                            onAudioPinPlace = { x, y ->
                                                viewModel.pendingAudioPinPlacementId?.let { id ->
                                                    viewModel.linkAudioToLocation(index, id, x, y)
                                                }
                                            },
                                            onAudioPinTap = { audio ->
                                                viewModel.playAudio(audio.uri, audio.id, index)
                                                viewModel.requestFocusOnAudio(index, audio)
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 12.dp, end = 12.dp)
                    .align(Alignment.TopCenter)
                    .zIndex(8f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawingTopBar(
                    title = viewModel.currentTitle,
                    screenWidthDp = screenWidth,
                    isInfiniteCanvas = viewModel.isCurrentNoteInfinite,
                    canUndo = viewModel.canUndo,
                    canRedo = viewModel.canRedo,
                    fingerDrawingEnabled = viewModel.fingerDrawingEnabled,
                    showPagesPanel = showPagesPanel,
                    showBottomBar = showBottomBar,
                    activePaperStyle = viewModel.currentPages.getOrNull(viewModel.activePageIndex)?.paperStyle ?: 0,
                    canvasColors = canvasColors,
                    activeCanvasColor = viewModel.currentPages.getOrNull(viewModel.activePageIndex)?.canvasColor ?: -1,
                    onBack = onBack,
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onToggleFingerDrawing = { viewModel.fingerDrawingEnabled = !viewModel.fingerDrawingEnabled },
                    onTogglePagesPanel = { showPagesPanel = !showPagesPanel },
                    onResetView = { viewModel.cameraResetTrigger++ },
                    onToggleBottomBar = { showBottomBar = !showBottomBar },
                    onOpenRenameDialog = {
                        renameNoteInput = viewModel.currentTitle
                        showRenameNoteDialog = true
                    },
                    onAddPage = { viewModel.addNewPage() },
                    onImportImage = {
                        imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onTakePhoto = {
                        val uri = viewModel.createImageUri(context)
                        if (uri != null) {
                            viewModel.pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        }
                    },
                    onRecordAudio = { startAudioRecording() },
                    onSavePdf = { pdfExportLauncher.launch("$safeStem.pdf") },
                    onSharePdf = {
                        viewModel.shareCurrentNoteAsPdf(context) { intent ->
                            if (intent != null) {
                                context.startActivity(Intent.createChooser(intent, "Share PDF"))
                            } else {
                                Toast.makeText(context, "Unable to share PDF", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onSavePxNote = { pxNoteExportLauncher.launch("$safeStem.pxnote") },
                    onSharePxNote = {
                        viewModel.shareCurrentNoteAsPxNote(context) { intent ->
                            if (intent != null) {
                                context.startActivity(Intent.createChooser(intent, "Share .pxnote"))
                            } else {
                                Toast.makeText(context, "Unable to share .pxnote", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onSelectPaperStyle = { viewModel.updateActivePagePaperStyle(it) },
                    onSelectCanvasColor = { viewModel.updateActivePageCanvasColor(it) },
                    onPickBackgroundImage = {
                        backgroundPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    hazeState = canvasHazeState
                )

                val displayZoom = if (viewModel.isCurrentNoteInfinite) viewModel.cameraZoom else currentScale
                AnimatedVisibility(visible = abs(displayZoom - 1f) > 0.03f) {
                    FrostedGlassSurface(
                        onClick = {
                            haptic.click()
                            if (viewModel.isCurrentNoteInfinite) {
                                viewModel.cameraResetTrigger++
                            } else {
                                resetPaginatedZoom()
                            }
                        },
                        hazeState = canvasHazeState,
                        shape = CircleShape,
                        tone = GlassSurfaceTone.SECONDARY_TINT,
                        blurRadius = 18.dp,
                        shadowElevation = 3.dp
                    ) {
                        Text(
                            text = "${(displayZoom * 100).toInt()}% · Reset",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (viewModel.pendingAudioPinPlacementId != null) {
                    FrostedGlassSurface(
                        hazeState = canvasHazeState,
                        shape = CircleShape,
                        tone = GlassSurfaceTone.PRIMARY_TINT,
                        blurRadius = 18.dp,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Tap page to link voice note",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            TextButton(
                                onClick = {
                                    haptic.click()
                                    viewModel.pendingAudioPinPlacementId = null
                                }
                            ) {
                                Text("Cancel")
                            }
                        }
                    }
                }

                if (viewModel.isRecording) {
                    AudioRecordingBar(
                        recordingDurationMs = viewModel.recordingDuration,
                        recordingAmplitude = viewModel.recordingAmplitude,
                        isPaused = viewModel.isRecordingPaused,
                        onPauseResume = {
                            if (viewModel.isRecordingPaused) viewModel.resumeRecording() else viewModel.pauseRecording()
                        },
                        onCancel = { viewModel.cancelRecording() },
                        onStopAndSave = { viewModel.finishRecordingToReview() },
                        hazeState = canvasHazeState
                    )
                }

                ExpressiveDropdownMenu(
                    expanded = showContextMenu,
                    onDismissRequest = { showContextMenu = false }
                ) {
                    if (!viewModel.isSelectionEmpty) {
                        ExpressiveMenuItem(
                            text = "Copy",
                            leadingIcon = Icons.Rounded.ContentCopy,
                            onClick = {
                                viewModel.copySelection()
                                showContextMenu = false
                            }
                        )
                        ExpressiveMenuItem(
                            text = "Duplicate",
                            leadingIcon = Icons.Rounded.ContentPasteGo,
                            onClick = {
                                viewModel.duplicateSelection()
                                showContextMenu = false
                            }
                        )
                        ExpressiveMenuItem(
                            text = "Delete",
                            leadingIcon = Icons.Rounded.DeleteOutline,
                            destructive = true,
                            onClick = {
                                viewModel.deleteSelection()
                                showContextMenu = false
                            }
                        )
                    }
                    if (!viewModel.isClipboardEmpty) {
                        ExpressiveMenuItem(
                            text = "Paste",
                            leadingIcon = Icons.Rounded.ContentPaste,
                            onClick = {
                                viewModel.pasteSelection(viewModel.activePageIndex)
                                showContextMenu = false
                            }
                        )
                    }
                }
            }

            if (isCompactPhone && !viewModel.isCurrentNoteInfinite) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showPagesPanel,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.zIndex(19f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                            .clickable {
                                haptic.click()
                                showPagesPanel = false
                            }
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showPagesPanel,
                    enter = slideInHorizontally(initialOffsetX = { -it }),
                    exit = slideOutHorizontally(targetOffsetX = { -it }),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .zIndex(20f)
                ) {
                    PagesSidebar(
                        pages = viewModel.currentPages,
                        activePageIndex = viewModel.activePageIndex,
                        hasCopiedPage = viewModel.hasCopiedPage,
                        onSelectPage = { index ->
                            viewModel.activePageIndex = index
                            coroutineScope.launch { listState.animateScrollToItem(index) }
                        },
                        onAddPage = { viewModel.addNewPage() },
                        onInsertPageBefore = { index -> viewModel.insertPageAt(index) },
                        onInsertPageAfter = { index -> viewModel.insertPageAt(index + 1) },
                        onCopyPage = { index ->
                            viewModel.copyPageAt(index)
                            Toast.makeText(context, "Page ${index + 1} copied", Toast.LENGTH_SHORT).show()
                        },
                        onPastePageAfter = { index ->
                            if (viewModel.pastePageAfter(index)) {
                                Toast.makeText(context, "Page pasted", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDuplicatePage = { index -> viewModel.duplicatePageAt(index) },
                        onMovePage = { from, to -> viewModel.movePage(from, to) },
                        onUpdatePagePaperStyle = { index, style -> viewModel.updatePagePaperStyle(index, style) },
                        onClearPage = { index -> viewModel.clearPageAt(index) },
                        onDeletePage = { index -> viewModel.deletePageAt(index) },
                        onCollapse = { showPagesPanel = false },
                        sidebarWidth = 156.dp,
                        hazeState = canvasHazeState
                    )
                }
            }

            if (!showBottomBar) {
                FrostedGlassSurface(
                    onClick = { haptic.click(); showBottomBar = true },
                    hazeState = canvasHazeState,
                    shape = CircleShape,
                    tone = GlassSurfaceTone.PRIMARY_TINT,
                    blurRadius = 18.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 22.dp)
                        .zIndex(6f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Show tools",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
                    .zIndex(5f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FloatingAudioMiniPlayer(
                    audios = activePageAudios,
                    activeAudioId = viewModel.activeAudioId,
                    isPlaying = viewModel.isPlaying,
                    playbackProgress = viewModel.playbackProgress,
                    currentAudioDurationMs = viewModel.currentAudioDuration,
                    onTogglePlay = { audio ->
                        viewModel.playAudio(audio.uri, audio.id, viewModel.activePageIndex)
                    },
                    onSeek = { progress -> viewModel.seekAudio(progress) },
                    onFocus = { audio ->
                        viewModel.requestFocusOnAudio(viewModel.activePageIndex, audio)
                    },
                    onStop = { viewModel.stopAudio() },
                    hazeState = canvasHazeState
                )

                AnimatedVisibility(
                    visible = showBottomBar,
                    enter = expandVertically(expandFrom = Alignment.Bottom) + slideInVertically(initialOffsetY = { it }),
                    exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + slideOutVertically(targetOffsetY = { it })
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(
                            visible = showToolOptions,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            val optionsScrollState = rememberScrollState()
                            FrostedGlassSurface(
                                hazeState = canvasHazeState,
                                shape = MaterialTheme.shapes.extraLarge,
                                tone = GlassSurfaceTone.STANDARD,
                                blurRadius = 22.dp,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .widthIn(max = screenWidth.dp - 24.dp)
                                    .pointerInput(Unit) {}
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .horizontalScroll(optionsScrollState)
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        when (viewModel.currentTool) {
                                            DrawingTool.PEN, DrawingTool.HIGHLIGHTER -> {
                                                ColorSelectionRow(
                                                    selectedColor = viewModel.currentColor,
                                                    recentColors = viewModel.recentColors,
                                                    onColorPickRequest = { showColorPicker = true },
                                                    onColorSelected = { viewModel.addToRecentColors(it) },
                                                    haptic = haptic
                                                )
                                                Text(
                                                    text = "${(viewModel.currentStrokeWidth / 40f * 100).toInt()}%",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Slider(
                                                    value = viewModel.currentStrokeWidth,
                                                    onValueChange = {
                                                        if (it.toInt() != viewModel.currentStrokeWidth.toInt()) haptic.tick()
                                                        viewModel.currentStrokeWidth = it
                                                    },
                                                    valueRange = 1f..40f,
                                                    modifier = Modifier.width(110.dp)
                                                )
                                            }
                                            DrawingTool.ERASER -> {
                                                SingleChoiceSegmentedButtonRow {
                                                    SegmentedButton(
                                                        selected = viewModel.eraserType == 0,
                                                        onClick = { haptic.click(); viewModel.eraserType = 0 },
                                                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                                                    ) { Text("Normal") }
                                                    SegmentedButton(
                                                        selected = viewModel.eraserType == 1,
                                                        onClick = { haptic.click(); viewModel.eraserType = 1 },
                                                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                                                    ) { Text("Stroke") }
                                                }
                                                Text(
                                                    text = "${viewModel.currentEraserWidth.toInt()}%",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Slider(
                                                    value = viewModel.currentEraserWidth,
                                                    onValueChange = {
                                                        if (it.toInt() != viewModel.currentEraserWidth.toInt()) haptic.tick()
                                                        viewModel.updateEraserWidth(it)
                                                    },
                                                    valueRange = 1f..100f,
                                                    modifier = Modifier.width(110.dp)
                                                )
                                            }
                                            DrawingTool.SELECTION -> {
                                                SingleChoiceSegmentedButtonRow {
                                                    SegmentedButton(
                                                        selected = viewModel.selectionMode == 0,
                                                        onClick = { haptic.click(); viewModel.selectionMode = 0 },
                                                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                                                    ) { Text("Lasso") }
                                                    SegmentedButton(
                                                        selected = viewModel.selectionMode == 1,
                                                        onClick = { haptic.click(); viewModel.selectionMode = 1 },
                                                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                                                    ) { Text("Rect") }
                                                }
                                                if (!viewModel.isSelectionEmpty) {
                                                    ColorSelectionRow(
                                                        selectedColor = viewModel.currentColor,
                                                        recentColors = viewModel.recentColors,
                                                        onColorPickRequest = { showColorPicker = true },
                                                        onColorSelected = {
                                                            viewModel.addToRecentColors(it)
                                                            viewModel.changeSelectionColor(it.toArgb())
                                                        },
                                                        haptic = haptic
                                                    )
                                                    if (viewModel.selectedTexts.isNotEmpty()) {
                                                        IconButton(
                                                            onClick = {
                                                                val textToEdit = viewModel.selectedTexts.first()
                                                                textEditPageIndex = viewModel.selectionPageIndex
                                                                editingTextData = textToEdit
                                                                currentTextInput = textToEdit.text
                                                                selectedFontName = textToEdit.fontName
                                                                isTextEditing = true
                                                            }
                                                        ) { Icon(Icons.Rounded.Edit, contentDescription = "Edit text") }
                                                    }
                                                    IconButton(onClick = { haptic.click(); viewModel.copySelection() }) {
                                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                                                    }
                                                    IconButton(onClick = { haptic.click(); viewModel.duplicateSelection() }) {
                                                        Icon(Icons.Rounded.ContentPasteGo, contentDescription = "Duplicate")
                                                    }
                                                    IconButton(onClick = { haptic.heavyClick(); viewModel.deleteSelection() }) {
                                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            }
                                            DrawingTool.TEXT -> {
                                                Box {
                                                    ExpressiveButton(
                                                        text = selectedFontName,
                                                        onClick = { fontMenuExpanded = true },
                                                        isSquareEdge = true
                                                    )
                                                    ExpressiveDropdownMenu(expanded = fontMenuExpanded, onDismissRequest = { fontMenuExpanded = false }) {
                                                        ExpressiveMenuSectionHeader(title = "Font")
                                                        listOf("Default", "Serif", "Monospace", "Cursive").forEach { builtIn ->
                                                            ExpressiveMenuItem(
                                                                text = builtIn,
                                                                selected = selectedFontName == builtIn,
                                                                onClick = {
                                                                    viewModel.currentFontName = builtIn
                                                                    selectedFontName = builtIn
                                                                    fontMenuExpanded = false
                                                                }
                                                            )
                                                        }
                                                        customFonts.forEach { font ->
                                                            ExpressiveMenuItem(
                                                                text = font.name,
                                                                selected = selectedFontName == font.name,
                                                                onClick = {
                                                                    viewModel.currentFontName = font.name
                                                                    selectedFontName = font.name
                                                                    fontMenuExpanded = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                                ColorSelectionRow(
                                                    selectedColor = viewModel.currentColor,
                                                    recentColors = viewModel.recentColors,
                                                    onColorPickRequest = { showColorPicker = true },
                                                    onColorSelected = { viewModel.addToRecentColors(it) },
                                                    haptic = haptic
                                                )
                                                Text(
                                                    text = "${viewModel.currentTextSize.toInt()}px",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Slider(
                                                    value = viewModel.currentTextSize,
                                                    onValueChange = {
                                                        if (it.toInt() != viewModel.currentTextSize.toInt()) haptic.tick()
                                                        viewModel.currentTextSize = it
                                                    },
                                                    valueRange = 10f..150f,
                                                    modifier = Modifier.width(110.dp)
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { haptic.click(); showToolOptions = false }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close options")
                                    }
                                }
                            }
                        }

                        FrostedGlassSurface(
                            hazeState = canvasHazeState,
                            shape = CircleShape,
                            tone = GlassSurfaceTone.STANDARD,
                            blurRadius = 22.dp,
                            shadowElevation = 4.dp,
                            modifier = Modifier.pointerInput(Unit) {}
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tools = listOf(
                                    DrawingTool.PEN to (Icons.Rounded.Draw to "Pen"),
                                    DrawingTool.HIGHLIGHTER to (Icons.Rounded.BorderColor to "Highlighter"),
                                    DrawingTool.ERASER to (Icons.Rounded.AutoFixNormal to "Eraser"),
                                    DrawingTool.TEXT to (Icons.Rounded.Title to "Text"),
                                    DrawingTool.SELECTION to (Icons.Rounded.HighlightAlt to "Select")
                                )
                                tools.forEach { (tool, iconInfo) ->
                                    val (icon, label) = iconInfo
                                    val isSelected = viewModel.currentTool == tool
                                    ExpressiveIconButton(
                                        icon = icon,
                                        contentDescription = label,
                                        tooltip = label,
                                        selected = isSelected,
                                        onClick = {
                                            if (isSelected) {
                                                showToolOptions = !showToolOptions
                                            } else {
                                                viewModel.setTool(tool)
                                                showToolOptions = true
                                            }
                                        }
                                    )
                                }
                                CapsuleDivider()
                                BadgedBox(
                                    badge = {
                                        if (allNoteAudios.isNotEmpty() && !viewModel.isRecording) {
                                            Badge {
                                                Text(allNoteAudios.size.toString())
                                            }
                                        }
                                    }
                                ) {
                                    ExpressiveIconButton(
                                        icon = Icons.Rounded.Mic,
                                        contentDescription = if (viewModel.isRecording) "Stop recording" else "Voice notes",
                                        tooltip = "Voice notes",
                                        selected = viewModel.isRecording || showAudioSheet,
                                        containerColor = if (viewModel.isRecording) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
                                        contentColor = if (viewModel.isRecording) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                                        onClick = {
                                            if (viewModel.isRecording) {
                                                viewModel.finishRecordingToReview()
                                            } else {
                                                showAudioSheet = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (viewModel.isCurrentNoteInfinite && !isCompactPhone) {
                ExpressiveIconButton(
                    icon = Icons.Rounded.FilterCenterFocus,
                    contentDescription = "Reset View",
                    tooltip = "Reset View",
                    onClick = { viewModel.cameraResetTrigger++ },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    size = 52.dp,
                    iconSize = 26.dp,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp)
                )
            }
            }
        }
    }

    if (showAudioSheet) {
        AudioNotesBottomSheet(
            audios = allNoteAudios,
            activeAudioId = viewModel.activeAudioId,
            isPlaying = viewModel.isPlaying,
            onDismiss = { showAudioSheet = false },
            onRecordNew = { startAudioRecording() },
            onTogglePlay = { pageIdx, audio ->
                viewModel.playAudio(audio.uri, audio.id, pageIdx)
            },
            onFocusAudio = { pageIdx, audio ->
                viewModel.requestFocusOnAudio(pageIdx, audio)
            },
            onRelinkAudio = { _, audio ->
                viewModel.pendingAudioPinPlacementId = audio.id
            },
            onRenameAudio = { pageIdx, audio, newTitle ->
                viewModel.renameAudioNote(pageIdx, audio.id, newTitle)
            },
            onDeleteAudio = { pageIdx, audio ->
                viewModel.deleteAudioNote(pageIdx, audio.id)
            }
        )
    }

    viewModel.pendingRecordedAudio?.let { draft ->
        val defaultName = "Voice note ${allNoteAudios.size + 1}"
        AudioSaveReviewDialog(
            draft = draft,
            defaultTitle = defaultName,
            onSave = { title, startPinPlacement ->
                viewModel.commitPendingAudio(title, startPinPlacement)
            },
            onDiscard = {
                viewModel.discardPendingAudio()
            }
        )
    }

    if (showRenameNoteDialog) {
        AlertDialog(
            onDismissRequest = { showRenameNoteDialog = false },
            title = { Text("Rename Note") },
            text = {
                OutlinedTextField(
                    value = renameNoteInput,
                    onValueChange = { renameNoteInput = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Save",
                    onClick = {
                        if (renameNoteInput.isNotBlank()) {
                            viewModel.currentTitle = renameNoteInput.trim()
                        }
                        showRenameNoteDialog = false
                    },
                    enabled = renameNoteInput.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); showRenameNoteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showColorPicker) {
        ColorPickerDialog(
            initialColor = viewModel.currentColor,
            onColorSelected = { viewModel.addToRecentColors(it) },
            onDismiss = { showColorPicker = false }
        )
    }

    if (isTextEditing) {
        AlertDialog(
            onDismissRequest = { isTextEditing = false },
            title = { Text(if (editingTextData == null) "Add Text" else "Edit Text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = currentTextInput,
                        onValueChange = { currentTextInput = it },
                        label = { Text("Text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box {
                        ExpressiveButton(
                            text = selectedFontName,
                            onClick = { fontMenuExpanded = true },
                            isSquareEdge = true
                        )
                        ExpressiveDropdownMenu(expanded = fontMenuExpanded, onDismissRequest = { fontMenuExpanded = false }) {
                            ExpressiveMenuSectionHeader(title = "Font")
                            listOf("Default", "Serif", "Monospace", "Cursive").forEach { builtIn ->
                                ExpressiveMenuItem(
                                    text = builtIn,
                                    selected = selectedFontName == builtIn,
                                    onClick = {
                                        selectedFontName = builtIn
                                        fontMenuExpanded = false
                                    }
                                )
                            }
                            customFonts.forEach { font ->
                                ExpressiveMenuItem(
                                    text = font.name,
                                    selected = selectedFontName == font.name,
                                    onClick = {
                                        selectedFontName = font.name
                                        fontMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Save",
                    onClick = {
                        if (editingTextData == null) {
                            viewModel.addTextToPage(
                                textEditPageIndex,
                                TextData(
                                    x = textEditVirtualPos.x,
                                    y = textEditVirtualPos.y,
                                    text = currentTextInput,
                                    fontSize = viewModel.currentTextSize,
                                    colorArgb = viewModel.currentColor.toArgb(),
                                    fontName = selectedFontName
                                )
                            )
                        } else {
                            viewModel.updateTextOnPage(
                                textEditPageIndex,
                                editingTextData!!,
                                currentTextInput,
                                selectedFontName
                            )
                        }
                        isTextEditing = false
                    },
                    enabled = currentTextInput.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); isTextEditing = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ColorSelectionRow(
    selectedColor: Color,
    recentColors: List<Color>,
    onColorPickRequest: () -> Unit,
    onColorSelected: (Color) -> Unit,
    haptic: HapticManager
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(Color.Red, Color.Magenta, Color.Blue, Color.Cyan, Color.Green, Color.Yellow, Color.Red)
                    )
                )
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable {
                    haptic.click()
                    onColorPickRequest()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Palette,
                contentDescription = "Custom color picker",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        recentColors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (selectedColor == color) 2.dp else 1.dp,
                        color = if (selectedColor == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    )
                    .clickable {
                        haptic.click()
                        onColorSelected(color)
                    }
            )
        }
    }
}

@Composable
fun ColorPickerDialog(
    initialColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var h by remember { mutableFloatStateOf(0f) }
    var s by remember { mutableFloatStateOf(0f) }
    var v by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(initialColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColor.toArgb(), hsv)
        h = hsv[0]
        s = hsv[1]
        v = hsv[2]
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick Color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))))
                )
                Text("Hue: ${h.toInt()}°", style = MaterialTheme.typography.labelLarge)
                Slider(value = h, onValueChange = { h = it }, valueRange = 0f..360f)
                Text("Saturation: ${(s * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(value = s, onValueChange = { s = it }, valueRange = 0f..1f)
                Text("Value: ${(v * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(value = v, onValueChange = { v = it }, valueRange = 0f..1f)
            }
        },
        confirmButton = {
            ExpressiveButton(
                text = "Select",
                onClick = {
                    onColorSelected(Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))))
                    onDismiss()
                },
                isSquareEdge = true
            )
        },
        dismissButton = {
            TextButton(onClick = { haptic.click(); onDismiss() }) { Text("Cancel") }
        }
    )
}
