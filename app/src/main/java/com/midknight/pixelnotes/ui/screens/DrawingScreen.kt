package com.midknight.pixelnotes.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HighlightAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertPageBreak
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.domain.PdfBitmapCache
import com.midknight.pixelnotes.domain.TextData
import com.midknight.pixelnotes.domain.ZipSecurity
import com.midknight.pixelnotes.ui.components.AudioRecordingBar
import com.midknight.pixelnotes.ui.components.DrawingCanvas
import com.midknight.pixelnotes.ui.components.ExpressiveButton
import com.midknight.pixelnotes.ui.components.ExpressiveIconButton
import com.midknight.pixelnotes.ui.components.FloatingAudioPlayer
import com.midknight.pixelnotes.ui.viewmodels.DrawingTool
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingScreen(viewModel: NotesViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val coroutineScope = rememberCoroutineScope()
    val customFonts by viewModel.customFonts.collectAsState()
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val listState = rememberLazyListState()

    val backgroundPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            viewModel.updateActivePageBackground(it.toString())
        }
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
    var showExportMenu by remember { mutableStateOf(false) }
    var showCanvasColorMenu by remember { mutableStateOf(false) }
    var showPaperMenu by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showPagesPanel by remember { mutableStateOf(false) }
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

    val canvasColors = listOf(
        -1,
        0xFFFFFFFF.toInt(),
        0xFFF5F5DC.toInt(),
        0xFFE0F2F1.toInt(),
        0xFFFCE4EC.toInt(),
        0xFFFFF3E0.toInt()
    )

    val activePageAudios = viewModel.currentPages.getOrNull(viewModel.activePageIndex)?.audioData ?: emptyList()

    Scaffold(containerColor = MaterialTheme.colorScheme.surfaceContainer) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            val maxWidthPx = constraints.maxWidth.toFloat()
            val maxHeightPx = constraints.maxHeight.toFloat()
            var scale by remember { mutableFloatStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            var pointerCount by remember { mutableIntStateOf(0) }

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

            val onGesture = { centroid: Offset, panChange: Offset, zoomChange: Float ->
                if (!showPagesPanel) {
                    val oldScale = scale
                    scale = (scale * zoomChange).coerceIn(1f, 15f)
                    val zoomFactor = scale / oldScale
                    val newOffset = centroid + (offset - centroid) * zoomFactor + panChange
                    val maxX = (maxWidthPx * (scale - 1f)) / 2f
                    val maxY = (maxHeightPx * (scale - 1f)) / 2f
                    var finalOffsetY = newOffset.y
                    var overflowY = 0f
                    if (finalOffsetY > maxY) {
                        overflowY = finalOffsetY - maxY
                        finalOffsetY = maxY
                    } else if (finalOffsetY < -maxY) {
                        overflowY = finalOffsetY + maxY
                        finalOffsetY = -maxY
                    }
                    if (overflowY != 0f) {
                        coroutineScope.launch { listState.dispatchRawDelta(-overflowY) }
                    }
                    offset = Offset(
                        newOffset.x.coerceIn(if (maxX > 0) -maxX else 0f, if (maxX > 0) maxX else 0f),
                        finalOffsetY
                    )
                }
            }

            if (viewModel.isCurrentNoteInfinite) {
                val page = viewModel.currentPages.firstOrNull()
                if (page != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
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
                            currentStrokeWidth = if (viewModel.currentTool == DrawingTool.ERASER) viewModel.currentEraserWidth else viewModel.currentStrokeWidth,
                            currentTool = viewModel.currentTool,
                            eraserType = viewModel.eraserType,
                            fingerDrawingEnabled = viewModel.fingerDrawingEnabled,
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
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                val density = LocalDensity.current
                val baseHeightDp = with(density) { (maxHeightPx * 0.92f).toDp() }

                Row(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = showPagesPanel,
                        enter = slideInHorizontally(initialOffsetX = { -it }),
                        exit = slideOutHorizontally(targetOffsetX = { -it })
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxHeight().width(210.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Pages (${viewModel.currentPages.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(onClick = { showPagesPanel = false }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close pages panel")
                                    }
                                }
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
                                    items(viewModel.currentPages.size) { index ->
                                        val isSelected = viewModel.activePageIndex == index
                                        val pageItem = viewModel.currentPages[index]
                                        Card(
                                            onClick = {
                                                haptic.click()
                                                viewModel.activePageIndex = index
                                                coroutineScope.launch { listState.animateScrollToItem(index) }
                                            },
                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f / 1.414f),
                                            shape = MaterialTheme.shapes.medium,
                                            border = if (isSelected) {
                                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                            } else {
                                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            },
                                            colors = CardDefaults.cardColors(
                                                containerColor = if (isSelected) {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                                }
                                            )
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(MaterialTheme.shapes.extraSmall)
                                                        .background(if (pageItem.canvasColor == -1) Color.White else Color(pageItem.canvasColor))
                                                ) {
                                                    PaperTemplate(style = pageItem.paperStyle, modifier = Modifier.fillMaxSize().alpha(0.35f))
                                                }
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    modifier = Modifier.align(Alignment.BottomStart)
                                                ) {
                                                    Text(
                                                        text = "${index + 1}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.align(Alignment.TopEnd),
                                                    horizontalAlignment = Alignment.End
                                                ) {
                                                    IconButton(
                                                        onClick = { viewModel.deletePageAt(index) },
                                                        enabled = viewModel.currentPages.size > 1,
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Delete page ${index + 1}",
                                                            modifier = Modifier.size(16.dp),
                                                            tint = if (viewModel.currentPages.size > 1) {
                                                                MaterialTheme.colorScheme.error
                                                            } else {
                                                                MaterialTheme.colorScheme.outlineVariant
                                                            }
                                                        )
                                                    }
                                                    if (index > 0) {
                                                        IconButton(
                                                            onClick = { viewModel.movePage(index, index - 1) },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.ArrowUpward,
                                                                contentDescription = "Move page up",
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    if (index < viewModel.currentPages.lastIndex) {
                                                        IconButton(
                                                            onClick = { viewModel.movePage(index, index + 1) },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.ArrowDownward,
                                                                contentDescription = "Move page down",
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    item {
                                        FilledTonalButton(
                                            onClick = { viewModel.addNewPage() },
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add Page")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        pointerCount = event.changes.count { it.pressed && it.type == PointerType.Touch }
                                        if (event.changes.all { !it.pressed }) {
                                            pointerCount = 0
                                            break
                                        }
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    if (pointerCount >= 2) {
                                        onGesture(centroid - Offset(maxWidthPx / 2f, maxHeightPx / 2f), pan, zoom)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        LazyColumn(
                            state = listState,
                            userScrollEnabled = scale == 1f && pointerCount == 1,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            contentPadding = PaddingValues(top = 84.dp, bottom = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(28.dp)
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
                                            AsyncImage(
                                                model = uriStr,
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
                                        currentStrokeWidth = if (viewModel.currentTool == DrawingTool.ERASER) viewModel.currentEraserWidth else viewModel.currentStrokeWidth,
                                        currentTool = viewModel.currentTool,
                                        eraserType = viewModel.eraserType,
                                        fingerDrawingEnabled = viewModel.fingerDrawingEnabled,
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
                                        modifier = Modifier.fillMaxSize()
                                    )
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
                    .align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tooltip = "Back",
                            onClick = {
                                viewModel.saveCurrentNote(SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date()))
                                onBack()
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                        )
                        if (screenWidth >= 540) {
                            Surface(
                                onClick = {
                                    renameNoteInput = viewModel.currentTitle
                                    showRenameNoteDialog = true
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                            ) {
                                Text(
                                    text = viewModel.currentTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp).padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    val topBarScrollState = rememberScrollState()
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExpressiveIconButton(
                                icon = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tooltip = "Undo",
                                onClick = { viewModel.undo() },
                                enabled = viewModel.canUndo
                            )
                            ExpressiveIconButton(
                                icon = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tooltip = "Redo",
                                onClick = { viewModel.redo() },
                                enabled = viewModel.canRedo
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Box {
                                ExpressiveIconButton(
                                    icon = Icons.Filled.Add,
                                    contentDescription = "Insert",
                                    tooltip = "Insert",
                                    onClick = { showAddMenu = true }
                                )
                                DropdownMenu(expanded = showAddMenu, onDismissRequest = { showAddMenu = false }) {
                                    if (!viewModel.isCurrentNoteInfinite) {
                                        DropdownMenuItem(
                                            text = { Text("Add Page") },
                                            trailingIcon = { Icon(Icons.Filled.InsertPageBreak, contentDescription = null) },
                                            onClick = {
                                                viewModel.addNewPage()
                                                showAddMenu = false
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Import Image") },
                                        trailingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                                        onClick = {
                                            showAddMenu = false
                                            imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Take Photo") },
                                        trailingIcon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                                        onClick = {
                                            showAddMenu = false
                                            val uri = viewModel.createImageUri(context)
                                            if (uri != null) {
                                                viewModel.pendingCameraUri = uri
                                                cameraLauncher.launch(uri)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Record Audio") },
                                        trailingIcon = { Icon(Icons.Filled.Mic, contentDescription = null) },
                                        onClick = {
                                            showAddMenu = false
                                            startAudioRecording()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename Note") },
                                        trailingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                        onClick = {
                                            showAddMenu = false
                                            renameNoteInput = viewModel.currentTitle
                                            showRenameNoteDialog = true
                                        }
                                    )
                                }
                            }
                            Box {
                                ExpressiveIconButton(
                                    icon = Icons.Filled.IosShare,
                                    contentDescription = "Export and share",
                                    tooltip = "Export",
                                    onClick = { showExportMenu = true }
                                )
                                DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                                    val safeStem = ZipSecurity.sanitizeFileName(viewModel.currentTitle, "note")
                                    DropdownMenuItem(
                                        text = { Text("Save as PDF") },
                                        trailingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                                        onClick = {
                                            showExportMenu = false
                                            pdfExportLauncher.launch("$safeStem.pdf")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share as PDF") },
                                        trailingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                        onClick = {
                                            showExportMenu = false
                                            viewModel.shareCurrentNoteAsPdf(context) { intent ->
                                                if (intent != null) {
                                                    context.startActivity(Intent.createChooser(intent, "Share PDF"))
                                                } else {
                                                    Toast.makeText(context, "Unable to share PDF", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Save as .pxnote") },
                                        trailingIcon = { Icon(Icons.Filled.FileUpload, contentDescription = null) },
                                        onClick = {
                                            showExportMenu = false
                                            pxNoteExportLauncher.launch("$safeStem.pxnote")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share as .pxnote") },
                                        trailingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                        onClick = {
                                            showExportMenu = false
                                            viewModel.shareCurrentNoteAsPxNote(context) { intent ->
                                                if (intent != null) {
                                                    context.startActivity(Intent.createChooser(intent, "Share .pxnote"))
                                                } else {
                                                    Toast.makeText(context, "Unable to share .pxnote", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Row(
                                modifier = Modifier
                                    .widthIn(max = (screenWidth.dp / 2.6f))
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        val leftStrength = (topBarScrollState.value.toFloat() / 64f).coerceIn(0f, 1f)
                                        val rightStrength = ((topBarScrollState.maxValue - topBarScrollState.value).toFloat() / 64f).coerceIn(0f, 1f)
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                0f to Color.Black.copy(alpha = 1f - leftStrength),
                                                0.2f to Color.Black,
                                                startX = 0f,
                                                endX = size.width
                                            ),
                                            blendMode = BlendMode.DstIn
                                        )
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                0.8f to Color.Black,
                                                1f to Color.Black.copy(alpha = 1f - rightStrength),
                                                startX = 0f,
                                                endX = size.width
                                            ),
                                            blendMode = BlendMode.DstIn
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.horizontalScroll(topBarScrollState),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!viewModel.isCurrentNoteInfinite) {
                                        ExpressiveIconButton(
                                            icon = Icons.Filled.Layers,
                                            contentDescription = "Pages",
                                            tooltip = "Pages",
                                            onClick = { showPagesPanel = !showPagesPanel },
                                            selected = showPagesPanel
                                        )
                                    }
                                    ExpressiveIconButton(
                                        icon = if (showBottomBar) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        contentDescription = if (showBottomBar) "Hide toolbar" else "Show toolbar",
                                        tooltip = if (showBottomBar) "Hide toolbar" else "Show toolbar",
                                        onClick = { showBottomBar = !showBottomBar },
                                        selected = !showBottomBar
                                    )
                                    ExpressiveIconButton(
                                        icon = if (viewModel.fingerDrawingEnabled) Icons.Filled.TouchApp else Icons.Filled.PanTool,
                                        contentDescription = if (viewModel.fingerDrawingEnabled) "Finger drawing on" else "Stylus only",
                                        tooltip = if (viewModel.fingerDrawingEnabled) "Finger Drawing: On" else "Stylus Only",
                                        onClick = { viewModel.fingerDrawingEnabled = !viewModel.fingerDrawingEnabled },
                                        selected = viewModel.fingerDrawingEnabled
                                    )
                                    Box {
                                        val paperIcon = when (viewModel.currentPages.getOrNull(viewModel.activePageIndex)?.paperStyle ?: 0) {
                                            1 -> Icons.Filled.ViewHeadline
                                            2 -> Icons.Filled.GridOn
                                            3 -> Icons.Filled.Grain
                                            else -> Icons.Filled.CheckBoxOutlineBlank
                                        }
                                        ExpressiveIconButton(
                                            icon = paperIcon,
                                            contentDescription = "Paper style",
                                            tooltip = "Paper style",
                                            onClick = { showPaperMenu = true }
                                        )
                                        DropdownMenu(expanded = showPaperMenu, onDismissRequest = { showPaperMenu = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Blank") },
                                                trailingIcon = { Icon(Icons.Filled.CheckBoxOutlineBlank, contentDescription = null) },
                                                onClick = { viewModel.updateActivePagePaperStyle(0); showPaperMenu = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Lined") },
                                                trailingIcon = { Icon(Icons.Filled.ViewHeadline, contentDescription = null) },
                                                onClick = { viewModel.updateActivePagePaperStyle(1); showPaperMenu = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Grid") },
                                                trailingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null) },
                                                onClick = { viewModel.updateActivePagePaperStyle(2); showPaperMenu = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Dotted") },
                                                trailingIcon = { Icon(Icons.Filled.Grain, contentDescription = null) },
                                                onClick = { viewModel.updateActivePagePaperStyle(3); showPaperMenu = false }
                                            )
                                        }
                                    }
                                    Box {
                                        ExpressiveIconButton(
                                            icon = Icons.Filled.FormatColorFill,
                                            contentDescription = "Canvas color",
                                            tooltip = "Canvas color",
                                            onClick = { showCanvasColorMenu = true }
                                        )
                                        DropdownMenu(expanded = showCanvasColorMenu, onDismissRequest = { showCanvasColorMenu = false }) {
                                            canvasColors.forEach { colorArgb ->
                                                DropdownMenuItem(
                                                    text = { Text(if (colorArgb == -1) "Default White" else "Solid Color") },
                                                    trailingIcon = {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(22.dp)
                                                                .clip(CircleShape)
                                                                .background(if (colorArgb == -1) Color.White else Color(colorArgb))
                                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                        )
                                                    },
                                                    onClick = {
                                                        viewModel.updateActivePageCanvasColor(colorArgb)
                                                        showCanvasColorMenu = false
                                                    }
                                                )
                                            }
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                            DropdownMenuItem(
                                                text = { Text("Set Page Background") },
                                                trailingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null) },
                                                onClick = {
                                                    showCanvasColorMenu = false
                                                    backgroundPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (viewModel.isRecording) {
                    AudioRecordingBar(
                        recordingDurationMs = viewModel.recordingDuration,
                        recordingAmplitude = viewModel.recordingAmplitude,
                        onCancel = { viewModel.cancelRecording() },
                        onStopAndSave = {
                            haptic.heavyClick()
                            viewModel.stopRecording()
                        }
                    )
                }

                DropdownMenu(
                    expanded = showContextMenu,
                    onDismissRequest = { showContextMenu = false }
                ) {
                    if (!viewModel.isSelectionEmpty) {
                        DropdownMenuItem(
                            text = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                            onClick = {
                                viewModel.copySelection()
                                showContextMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            leadingIcon = { Icon(Icons.Filled.ContentPasteGo, contentDescription = null) },
                            onClick = {
                                viewModel.duplicateSelection()
                                showContextMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                viewModel.deleteSelection()
                                showContextMenu = false
                            }
                        )
                    }
                    if (!viewModel.isClipboardEmpty) {
                        DropdownMenuItem(
                            text = { Text("Paste") },
                            leadingIcon = { Icon(Icons.Filled.ContentPaste, contentDescription = null) },
                            onClick = {
                                viewModel.pasteSelection(viewModel.activePageIndex)
                                showContextMenu = false
                            }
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
                if (activePageAudios.isNotEmpty()) {
                    FloatingAudioPlayer(
                        audios = activePageAudios,
                        activeAudioId = viewModel.activeAudioId,
                        isPlaying = viewModel.isPlaying,
                        playbackProgress = viewModel.playbackProgress,
                        currentAudioDurationMs = viewModel.currentAudioDuration,
                        onTogglePlay = { audio ->
                            viewModel.playAudio(audio.uri, audio.id, viewModel.activePageIndex)
                        },
                        onSeek = { progress -> viewModel.seekAudio(progress) },
                        onStop = { viewModel.stopAudio() },
                        onDelete = { audio ->
                            viewModel.deleteAudioNote(viewModel.activePageIndex, audio.id)
                        }
                    )
                }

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
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = screenWidth.dp - 24.dp)
                                    .pointerInput(Unit) {},
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                                tonalElevation = 3.dp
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
                                                        ) { Icon(Icons.Filled.Edit, contentDescription = "Edit text") }
                                                    }
                                                    IconButton(onClick = { viewModel.copySelection() }) {
                                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy")
                                                    }
                                                    IconButton(onClick = { viewModel.duplicateSelection() }) {
                                                        Icon(Icons.Filled.ContentPasteGo, contentDescription = "Duplicate")
                                                    }
                                                    IconButton(onClick = { viewModel.deleteSelection() }) {
                                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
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
                                                    DropdownMenu(expanded = fontMenuExpanded, onDismissRequest = { fontMenuExpanded = false }) {
                                                        listOf("Default", "Serif", "Monospace", "Cursive").forEach { builtIn ->
                                                            DropdownMenuItem(
                                                                text = { Text(builtIn) },
                                                                onClick = {
                                                                    viewModel.currentFontName = builtIn
                                                                    selectedFontName = builtIn
                                                                    fontMenuExpanded = false
                                                                }
                                                            )
                                                        }
                                                        customFonts.forEach { font ->
                                                            DropdownMenuItem(
                                                                text = { Text(font.name) },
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
                                    IconButton(onClick = { showToolOptions = false }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close options")
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                            tonalElevation = 4.dp,
                            shadowElevation = 4.dp,
                            modifier = Modifier.pointerInput(Unit) {}
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tools = listOf(
                                    DrawingTool.PEN to (Icons.Filled.Edit to "Pen"),
                                    DrawingTool.HIGHLIGHTER to (Icons.Filled.BorderColor to "Highlighter"),
                                    DrawingTool.ERASER to (Icons.Filled.LayersClear to "Eraser"),
                                    DrawingTool.TEXT to (Icons.Filled.Title to "Text"),
                                    DrawingTool.SELECTION to (Icons.Filled.HighlightAlt to "Select")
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
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(24.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                                ExpressiveIconButton(
                                    icon = Icons.Filled.Mic,
                                    contentDescription = if (viewModel.isRecording) "Stop recording" else "Record audio",
                                    tooltip = "Audio",
                                    selected = viewModel.isRecording,
                                    containerColor = if (viewModel.isRecording) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
                                    contentColor = if (viewModel.isRecording) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        if (viewModel.isRecording) {
                                            viewModel.stopRecording()
                                        } else {
                                            startAudioRecording()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (viewModel.isCurrentNoteInfinite) {
                ExpressiveIconButton(
                    icon = Icons.Default.FilterCenterFocus,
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
                TextButton(onClick = { showRenameNoteDialog = false }) { Text("Cancel") }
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
                        DropdownMenu(expanded = fontMenuExpanded, onDismissRequest = { fontMenuExpanded = false }) {
                            listOf("Default", "Serif", "Monospace", "Cursive").forEach { builtIn ->
                                DropdownMenuItem(
                                    text = { Text(builtIn) },
                                    onClick = {
                                        selectedFontName = builtIn
                                        fontMenuExpanded = false
                                    }
                                )
                            }
                            customFonts.forEach { font ->
                                DropdownMenuItem(
                                    text = { Text(font.name) },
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
                TextButton(onClick = { isTextEditing = false }) { Text("Cancel") }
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
                Icons.Default.Palette,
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
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
