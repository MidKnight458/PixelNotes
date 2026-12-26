package com.midknight.pixelnotes.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteDao
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.domain.TextData
import com.midknight.pixelnotes.domain.isPointInPolygon
import com.midknight.pixelnotes.domain.isPointInRect
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DrawingTool { PEN, HIGHLIGHTER, ERASER, TEXT, SELECTION }

data class EditorAction(
    val pageIndex: Int, 
    val strokes: List<StrokeData> = emptyList(), 
    val texts: List<TextData> = emptyList(), 
    val images: List<com.midknight.pixelnotes.domain.ImageData> = emptyList(), 
    val audios: List<com.midknight.pixelnotes.domain.AudioData> = emptyList(), 
    val isAdd: Boolean
)
data class PendingRecordedAudio(
    val filePath: String,
    val pageIndex: Int,
    val durationMs: Long,
    val anchorX: Float,
    val anchorY: Float,
    val anchorWidth: Float,
    val anchorHeight: Float,
    val linkedObjectId: String?,
    val linkedObjectType: String?
)

data class AudioFocusTarget(
    val pageIndex: Int,
    val audioId: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val nonce: Long = System.nanoTime()
)

class NotesViewModel(private val dao: NoteDao, private val context: android.content.Context) : ViewModel() {
    val notes = dao.getAllNotesWithPages().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val folders = dao.getAllFolders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val customFonts = dao.getAllCustomFonts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val prefs = context.getSharedPreferences("pixel_notes_prefs", android.content.Context.MODE_PRIVATE)
    private val hapticManager = com.midknight.pixelnotes.domain.HapticManager(context)
    private val realtimeSync = com.midknight.pixelnotes.features.sync.FirebaseRealtimeSyncManager(
        context = context,
        dao = dao,
        onRemoteNoteUpdated = { syncId -> handleRemoteNoteUpdated(syncId) },
        onDriveAuthRequired = { intent ->
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                pendingSyncIntent = intent
            }
        }
    )
    val syncState = realtimeSync.state
    private var liveSyncJob: kotlinx.coroutines.Job? = null

    var currentFolderFilter by mutableStateOf("All Notes")
    var currentScreen by mutableIntStateOf(0)
    var selectedNoteWithPages by mutableStateOf<NoteWithPages?>(null)
    var isCurrentNoteInfinite by mutableStateOf(false)
    var cameraResetTrigger by mutableIntStateOf(0)
    var cameraPan by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    var cameraZoom by mutableFloatStateOf(1f)

    var currentTitle by mutableStateOf("New Note")
    var currentColor by mutableStateOf(Color.Black)
    var currentStrokeWidth by mutableFloatStateOf(8f)
    var currentEraserWidth by mutableFloatStateOf(20f)
    var eraserType by mutableIntStateOf(1)
    var fingerDrawingEnabled by mutableStateOf(true)
    val recentColors = mutableStateListOf<Color>()

    var currentTextSize by mutableFloatStateOf(40f)
    var currentFontName by mutableStateOf("Default")

    var currentTool by mutableStateOf(DrawingTool.PEN)
        private set
    var selectionMode by mutableIntStateOf(0)
    val selectedStrokes = mutableStateListOf<StrokeData>()
    val selectedTexts = mutableStateListOf<TextData>()
    val selectedImages = mutableStateListOf<com.midknight.pixelnotes.domain.ImageData>()
    var selectionPageIndex by mutableIntStateOf(-1)

    private val clipboardStrokes = mutableListOf<StrokeData>()
    private val clipboardTexts = mutableListOf<TextData>()
    private val clipboardImages = mutableListOf<com.midknight.pixelnotes.domain.ImageData>()

    val isSelectionEmpty get() = selectedStrokes.isEmpty() && selectedTexts.isEmpty() && selectedImages.isEmpty()
    val isClipboardEmpty get() = clipboardStrokes.isEmpty() && clipboardTexts.isEmpty() && clipboardImages.isEmpty()

    val currentPages = mutableStateListOf<PageEntity>()
    var activePageIndex by mutableIntStateOf(0)
    var copiedPage by mutableStateOf<PageEntity?>(null)
    val hasCopiedPage: Boolean get() = copiedPage != null

    private val undoStack = mutableStateListOf<EditorAction>()
    private val redoStack = mutableStateListOf<EditorAction>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val selectedNotes = mutableStateListOf<NoteWithPages>()
    val selectedFolders = mutableStateListOf<FolderEntity>()
    var showDeleteDialog by mutableStateOf(false)
    var showMoveDialog by mutableStateOf(false)
    var showShareDialog by mutableStateOf(false)
    var showEmptyTrashDialog by mutableStateOf(false)
    var showFabMenu by mutableStateOf(false)

    var isSaving by mutableStateOf(false)
    var isImportingPdf by mutableStateOf(false)
    private val saveMutex = Mutex()
    private var editorSessionId = 0L
    private val sessionSavedNoteIds = mutableMapOf<Long, Int>()
    private var isClosingCurrentSession = false
    private var lastSaveJob: kotlinx.coroutines.Job? = null
    var pendingCameraUri by mutableStateOf<android.net.Uri?>(null)
    var isRecording by mutableStateOf(false)
    var isRecordingPaused by mutableStateOf(false)
    var recordingDuration by mutableLongStateOf(0L)
    var recordingAmplitude by mutableFloatStateOf(0f)
    var pendingRecordedAudio by mutableStateOf<PendingRecordedAudio?>(null)
    var pendingAudioPinPlacementId by mutableStateOf<String?>(null)
    var pendingAudioFocusRequest by mutableStateOf<AudioFocusTarget?>(null)
    var focusedAudioHighlightId by mutableStateOf<String?>(null)
    private var mediaRecorder: android.media.MediaRecorder? = null
    private var currentRecordingFile: java.io.File? = null
    private var recordingJob: kotlinx.coroutines.Job? = null
    private var recordingAccumulatedMs = 0L
    private var recordingSegmentStartMs = 0L
    private var activeRecordingAnchor: PendingRecordedAudio? = null
    var isPlaying by mutableStateOf(false)
    var playbackProgress by mutableFloatStateOf(0f)
    var currentAudioDuration by mutableLongStateOf(0L)
    private var mediaPlayer: android.media.MediaPlayer? = null
    var activeAudioUri by mutableStateOf<String?>(null)
    var activeAudioId by mutableStateOf<String?>(null)
    var activeAudioPageIndex by mutableIntStateOf(-1)
    private var playbackJob: kotlinx.coroutines.Job? = null
    var isSyncing by mutableStateOf(false)
    var userEmail by mutableStateOf<String?>(null)
    var userName by mutableStateOf<String?>(null)
    var userPhotoUri by mutableStateOf<String?>(null)
    val isUserSignedIn get() = userEmail != null

    init {
        userEmail = prefs?.getString("user_email", null)
        userName = prefs?.getString("user_name", null)
        userPhotoUri = prefs?.getString("user_photo", null)

        val isTablet = context.resources.configuration.smallestScreenWidthDp >= 600
        fingerDrawingEnabled = !isTablet

        val savedEraserWidth = prefs?.getFloat("eraser_width", 20f) ?: 20f
        currentEraserWidth = savedEraserWidth

        val savedColors = prefs?.getString("recent_colors", null)
        if (!savedColors.isNullOrEmpty()) {
            savedColors.split(",").forEach { 
                try { recentColors.add(Color(it.toInt())) } catch(e: Exception) {}
            }
        }
        if (recentColors.isEmpty()) {
            recentColors.addAll(listOf(Color.Black, Color.Red, Color.Blue))
        }

        val existingEmail = userEmail
        if (!existingEmail.isNullOrBlank() && realtimeSync.hasActiveSession()) {
            realtimeSync.startListening(existingEmail)
        }
    }

    private fun handleRemoteNoteUpdated(syncId: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            if (currentScreen == 1 &&
                !isClosingCurrentSession &&
                selectedNoteWithPages?.note?.syncId == syncId &&
                !isRecording &&
                isSelectionEmpty
            ) {
                val refreshed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    dao.getNoteWithPagesBySyncId(syncId)
                }
                if (refreshed != null) {
                    selectedNoteWithPages = refreshed
                    currentTitle = refreshed.note.title
                    val pageIdx = activePageIndex
                    currentPages.clear()
                    currentPages.addAll(refreshed.pages.sortedBy { it.pageNumber })
                    activePageIndex = pageIdx.coerceIn(0, (currentPages.size - 1).coerceAtLeast(0))
                }
            }
        }
    }

    private fun scheduleLiveSync() {
        if (!realtimeSync.hasActiveSession()) return
        if (currentScreen != 1 || isClosingCurrentSession || isNoteBlank()) return
        val sessionId = editorSessionId
        liveSyncJob?.cancel()
        liveSyncJob = viewModelScope.launch {
            kotlinx.coroutines.delay(1800L)
            if (editorSessionId == sessionId && currentScreen == 1 && !isClosingCurrentSession && !isNoteBlank()) {
                val date = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
                saveCurrentNoteToDb(date = date, sessionId = sessionId, pushRealtime = true)
            }
        }
    }

    fun triggerRealtimeSyncNow() {
        val email = userEmail ?: return
        if (!realtimeSync.hasActiveSession()) return
        viewModelScope.launch {
            if (currentScreen == 1 && !isNoteBlank()) {
                val date = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
                saveCurrentNoteToDb(date = date, sessionId = editorSessionId, pushRealtime = false)
            }
            realtimeSync.syncAllNow(email)
        }
    }

    fun onDriveConsentGranted() {
        userEmail?.let { realtimeSync.onDriveConsentGranted(it) }
    }

    fun requestDriveMediaAuthorization() {
        val pending = realtimeSync.getPendingDriveConsentIntent()
        if (pending != null) {
            pendingSyncIntent = pending
        } else {
            userEmail?.let { realtimeSync.probeDriveMediaAccess(it) }
        }
    }

    fun setActivePageBackgroundFromUri(uri: String) {
        val targetSessionId = editorSessionId
        val targetPageIdx = activePageIndex
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val imagesDir = java.io.File(context.filesDir, "inserted_images")
                if (!imagesDir.exists()) imagesDir.mkdirs()
                val sourceUri = android.net.Uri.parse(uri)
                val tempRaw = java.io.File(context.cacheDir, "bg_raw_${System.nanoTime()}.tmp")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    java.io.FileOutputStream(tempRaw).use { out -> input.copyTo(out) }
                }
                val orientation = try {
                    android.media.ExifInterface(tempRaw.absolutePath).getAttributeInt(
                        android.media.ExifInterface.TAG_ORIENTATION,
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    )
                } catch (_: Exception) {
                    android.media.ExifInterface.ORIENTATION_NORMAL
                }
                val decoded = android.graphics.BitmapFactory.decodeFile(tempRaw.absolutePath)
                tempRaw.delete()
                if (decoded == null) return@launch

                val matrix = android.graphics.Matrix()
                when (orientation) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                    android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                    android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                }
                val oriented = if (!matrix.isIdentity) {
                    val rotated = android.graphics.Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                } else {
                    decoded
                }
                val maxDim = 2048f
                val scale = if (oriented.width > maxDim || oriented.height > maxDim) {
                    maxDim / maxOf(oriented.width, oriented.height).toFloat()
                } else {
                    1f
                }
                val finalBitmap = if (scale < 1f) {
                    val scaled = android.graphics.Bitmap.createScaledBitmap(
                        oriented,
                        (oriented.width * scale).toInt().coerceAtLeast(1),
                        (oriented.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                    if (scaled !== oriented) oriented.recycle()
                    scaled
                } else {
                    oriented
                }
                val fileName = "bg_${System.currentTimeMillis()}.jpg"
                val destFile = java.io.File(imagesDir, fileName)
                java.io.FileOutputStream(destFile).use { output ->
                    finalBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, output)
                }
                finalBitmap.recycle()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    if (editorSessionId == targetSessionId && currentScreen == 1 && !isClosingCurrentSession && targetPageIdx in currentPages.indices) {
                        currentPages[targetPageIdx] = currentPages[targetPageIdx].copy(backgroundUri = "internal://$fileName")
                        scheduleLiveSync()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun addToRecentColors(color: Color) {
        val list = recentColors.toMutableList()
        list.remove(color)
        list.add(0, color)
        if (list.size > 3) list.removeAt(3)
        recentColors.clear()
        recentColors.addAll(list)
        prefs?.edit()?.putString("recent_colors", recentColors.joinToString(",") { it.toArgb().toString() })?.apply()
        currentColor = color
    }

    fun createImageUri(context: android.content.Context): android.net.Uri? {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "pixel_note_${System.currentTimeMillis()}.jpg")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        return context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
    }

    fun addFloatingImageToPage(pageIndex: Int, uri: String) {
        val targetSessionId = editorSessionId
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val imagesDir = java.io.File(context.filesDir, "inserted_images")
                if (!imagesDir.exists()) imagesDir.mkdirs()

                val sourceUri = android.net.Uri.parse(uri)
                val tempRaw = java.io.File(context.cacheDir, "img_raw_${System.nanoTime()}.tmp")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    java.io.FileOutputStream(tempRaw).use { out -> input.copyTo(out) }
                }

                val orientation = try {
                    android.media.ExifInterface(tempRaw.absolutePath).getAttributeInt(
                        android.media.ExifInterface.TAG_ORIENTATION,
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    )
                } catch (_: Exception) {
                    android.media.ExifInterface.ORIENTATION_NORMAL
                }

                val decoded = android.graphics.BitmapFactory.decodeFile(tempRaw.absolutePath)
                tempRaw.delete()
                if (decoded == null) return@launch

                val matrix = android.graphics.Matrix()
                when (orientation) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                    android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                    android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                    android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                        matrix.postRotate(90f)
                        matrix.postScale(-1f, 1f)
                    }
                    android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                        matrix.postRotate(270f)
                        matrix.postScale(-1f, 1f)
                    }
                }

                val orientedBitmap = if (!matrix.isIdentity) {
                    val rotated = android.graphics.Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                } else {
                    decoded
                }

                val maxDim = 2048f
                val scale = if (orientedBitmap.width > maxDim || orientedBitmap.height > maxDim) {
                    maxDim / maxOf(orientedBitmap.width, orientedBitmap.height).toFloat()
                } else {
                    1f
                }

                val finalBitmap = if (scale < 1f) {
                    val scaled = android.graphics.Bitmap.createScaledBitmap(
                        orientedBitmap,
                        (orientedBitmap.width * scale).toInt().coerceAtLeast(1),
                        (orientedBitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                    if (scaled !== orientedBitmap) orientedBitmap.recycle()
                    scaled
                } else {
                    orientedBitmap
                }

                val hasAlpha = finalBitmap.hasAlpha()
                val ext = if (hasAlpha) "png" else "jpg"
                val fileName = "img_${System.currentTimeMillis()}.$ext"
                val destFile = java.io.File(imagesDir, fileName)
                java.io.FileOutputStream(destFile).use { output ->
                    if (hasAlpha) {
                        finalBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output)
                    } else {
                        finalBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, output)
                    }
                }

                val (targetW, targetH) = com.midknight.pixelnotes.domain.computeInsertedImageSize(
                    pixelWidth = finalBitmap.width,
                    pixelHeight = finalBitmap.height
                )
                finalBitmap.recycle()

                val internalUri = "internal://$fileName"
                val startX = ((1080f - targetW) / 2f).coerceAtLeast(40f)
                val startY = 200f

                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    if (editorSessionId == targetSessionId && currentScreen == 1 && !isClosingCurrentSession && pageIndex in currentPages.indices) {
                        setTool(DrawingTool.SELECTION)
                        val newImage = com.midknight.pixelnotes.domain.ImageData(
                            x = startX,
                            y = startY,
                            width = targetW,
                            height = targetH,
                            uri = internalUri
                        )
                        selectedImages.add(newImage)
                        selectionPageIndex = pageIndex
                        activePageIndex = pageIndex
                        scheduleLiveSync()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun addTextToPage(pageIndex: Int, text: TextData) {
        setTool(DrawingTool.SELECTION)
        selectedTexts.add(text)
        selectionPageIndex = pageIndex
        activePageIndex = pageIndex
    }

    fun setTool(tool: DrawingTool) { if (currentTool == DrawingTool.SELECTION && tool != DrawingTool.SELECTION) commitSelection(); currentTool = tool }

    fun processSelection(pageIndex: Int, pathPoints: List<PointData>) {
        commitSelection()
        if (pathPoints.size < 3) return
        val page = currentPages[pageIndex]

        val textPaint = android.text.TextPaint().apply { textSize = 40f } // Temporary paint for measurement

        val strokesToSelect = mutableListOf<StrokeData>()
        val remainingStrokes = mutableListOf<StrokeData>()
        page.drawingData.forEach { stroke ->
            val isSelected = stroke.points.any { p -> if (selectionMode == 0) isPointInPolygon(p, pathPoints) else isPointInRect(p, pathPoints.first(), pathPoints.last()) }
            if (isSelected && !stroke.isEraser) strokesToSelect.add(stroke) else remainingStrokes.add(stroke)
        }

        val textsToSelect = mutableListOf<TextData>()
        val remainingTexts = mutableListOf<TextData>()
        page.textData.forEach { text ->
            textPaint.textSize = text.fontSize
            val width = text.maxWidth.toInt().coerceAtLeast(1)
            val layout = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                android.text.StaticLayout.Builder.obtain(text.text, 0, text.text.length, textPaint, width).build()
            } else {
                @Suppress("DEPRECATION")
                android.text.StaticLayout(text.text, textPaint, width, android.text.Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false)
            }
            val textHeight = layout.height.toFloat()
            var actualMaxWidth = 0f
            for (i in 0 until layout.lineCount) {
                actualMaxWidth = maxOf(actualMaxWidth, layout.getLineWidth(i))
            }
            val corners = listOf(PointData(text.x, text.y), PointData(text.x + actualMaxWidth, text.y), PointData(text.x, text.y + textHeight), PointData(text.x + actualMaxWidth, text.y + textHeight))
            var isSelected = corners.any { p -> if (selectionMode == 0) isPointInPolygon(p, pathPoints) else isPointInRect(p, pathPoints.first(), pathPoints.last()) }
            if (!isSelected) { isSelected = pathPoints.any { p -> p.x >= text.x && p.x <= text.x + actualMaxWidth && p.y >= text.y && p.y <= text.y + textHeight } }
            if (isSelected) textsToSelect.add(text) else remainingTexts.add(text)
        }

        val imagesToSelect = mutableListOf<com.midknight.pixelnotes.domain.ImageData>()
        val remainingImages = mutableListOf<com.midknight.pixelnotes.domain.ImageData>()
        page.imageData.forEach { img ->
            val corners = listOf(PointData(img.x, img.y), PointData(img.x + img.width, img.y), PointData(img.x, img.y + img.height), PointData(img.x + img.width, img.y + img.height))
            var isSelected = corners.any { p -> if (selectionMode == 0) isPointInPolygon(p, pathPoints) else isPointInRect(p, pathPoints.first(), pathPoints.last()) }
            if (!isSelected) { isSelected = pathPoints.any { p -> p.x >= img.x && p.x <= img.x + img.width && p.y >= img.y && p.y <= img.y + img.height } }
            if (isSelected) imagesToSelect.add(img) else remainingImages.add(img)
        }

        if (strokesToSelect.isNotEmpty() || textsToSelect.isNotEmpty() || imagesToSelect.isNotEmpty()) {
            selectedStrokes.addAll(strokesToSelect); selectedTexts.addAll(textsToSelect); selectedImages.addAll(imagesToSelect)
            selectionPageIndex = pageIndex
            currentPages[pageIndex] = page.copy(drawingData = remainingStrokes, textData = remainingTexts, imageData = remainingImages)
        }
    }

    fun moveSelection(dx: Float, dy: Float) {
        val movedStrokes = selectedStrokes.map { it.translate(dx, dy) }
        val movedTexts = selectedTexts.map { it.copy(x = it.x + dx, y = it.y + dy) }
        val movedImages = selectedImages.map { it.copy(x = it.x + dx, y = it.y + dy) }
        selectedStrokes.clear(); selectedStrokes.addAll(movedStrokes)
        selectedTexts.clear(); selectedTexts.addAll(movedTexts)
        selectedImages.clear(); selectedImages.addAll(movedImages)
    }

    fun scaleSelection(scaleFactor: Float, pivotX: Float, pivotY: Float) {
        if (scaleFactor <= 0f || scaleFactor.isNaN()) return
        val scaledStrokes = selectedStrokes.map { stroke -> stroke.copy(strokeWidth = stroke.strokeWidth * scaleFactor, points = stroke.points.map { p -> PointData(pivotX + (p.x - pivotX) * scaleFactor, pivotY + (p.y - pivotY) * scaleFactor) }) }
        selectedStrokes.clear(); selectedStrokes.addAll(scaledStrokes)
        val scaledTexts = selectedTexts.map { text -> text.copy(x = pivotX + (text.x - pivotX) * scaleFactor, y = pivotY + (text.y - pivotY) * scaleFactor, fontSize = text.fontSize * scaleFactor, maxWidth = text.maxWidth * scaleFactor) }
        selectedTexts.clear(); selectedTexts.addAll(scaledTexts)
        val scaledImages = selectedImages.map { img -> img.copy(x = pivotX + (img.x - pivotX) * scaleFactor, y = pivotY + (img.y - pivotY) * scaleFactor, width = img.width * scaleFactor, height = img.height * scaleFactor) }
        selectedImages.clear(); selectedImages.addAll(scaledImages)
    }

    fun commitSelection() {
        if ((selectedStrokes.isNotEmpty() || selectedTexts.isNotEmpty() || selectedImages.isNotEmpty()) && selectionPageIndex != -1) {
            val page = currentPages[selectionPageIndex]
            currentPages[selectionPageIndex] = page.copy(drawingData = page.drawingData + selectedStrokes, textData = page.textData + selectedTexts, imageData = page.imageData + selectedImages)
            
            undoStack.add(EditorAction(
                pageIndex = selectionPageIndex,
                strokes = selectedStrokes.toList(),
                texts = selectedTexts.toList(),
                images = selectedImages.toList(),
                isAdd = true
            ))
            
            redoStack.clear(); selectedStrokes.clear(); selectedTexts.clear(); selectedImages.clear(); selectionPageIndex = -1
            scheduleLiveSync()
        }
    }

    fun dropSelectionToPage(targetPageIndex: Int) {
        if ((selectedStrokes.isNotEmpty() || selectedTexts.isNotEmpty() || selectedImages.isNotEmpty()) && selectionPageIndex != -1) {
            val targetPage = currentPages[targetPageIndex]
            currentPages[targetPageIndex] = targetPage.copy(
                drawingData = targetPage.drawingData + selectedStrokes,
                textData = targetPage.textData + selectedTexts,
                imageData = targetPage.imageData + selectedImages
            )
            
            undoStack.add(EditorAction(
                pageIndex = targetPageIndex,
                strokes = selectedStrokes.toList(),
                texts = selectedTexts.toList(),
                images = selectedImages.toList(),
                isAdd = true
            ))
            
            redoStack.clear(); selectedStrokes.clear(); selectedTexts.clear(); selectedImages.clear(); selectionPageIndex = -1
        }
    }

    fun deleteSelection() {
        if (selectionPageIndex != -1) {
            undoStack.add(EditorAction(
                pageIndex = selectionPageIndex,
                strokes = selectedStrokes.toList(),
                texts = selectedTexts.toList(),
                images = selectedImages.toList(),
                isAdd = false
            ))
            redoStack.clear()
        }
        selectedStrokes.clear(); selectedTexts.clear(); selectedImages.clear(); selectionPageIndex = -1
        scheduleLiveSync()
    }
    fun changeSelectionColor(newColorArgb: Int) {
        val coloredStrokes = selectedStrokes.map { it.copy(colorArgb = newColorArgb) }
        val coloredTexts = selectedTexts.map { it.copy(colorArgb = newColorArgb) }
        selectedStrokes.clear(); selectedStrokes.addAll(coloredStrokes)
        selectedTexts.clear(); selectedTexts.addAll(coloredTexts)
    }

    fun changeSelectionFont(newFontName: String) {
        val updatedTexts = selectedTexts.map { it.copy(fontName = newFontName) }
        selectedTexts.clear(); selectedTexts.addAll(updatedTexts)
    }

    fun copySelection() {
        if (selectedStrokes.isEmpty() && selectedTexts.isEmpty() && selectedImages.isEmpty()) return
        clipboardStrokes.clear(); clipboardStrokes.addAll(selectedStrokes.map { it.copy() })
        clipboardTexts.clear(); clipboardTexts.addAll(selectedTexts.map { it.copy() })
        clipboardImages.clear(); clipboardImages.addAll(selectedImages.map { it.copy() })
    }

    fun pasteSelection(pageIndex: Int, targetX: Float? = null, targetY: Float? = null) {
        if (clipboardStrokes.isEmpty() && clipboardTexts.isEmpty() && clipboardImages.isEmpty()) return
        if (pageIndex !in currentPages.indices) return
        
        // Commit current selection before pasting new one
        commitSelection()
        
        val offset = 50f
        val dx: Float
        val dy: Float
        
        if (targetX != null && targetY != null) {
            val strokeMinX = clipboardStrokes.flatMap { it.points }.minOfOrNull { it.x } ?: Float.MAX_VALUE
            val textMinX = clipboardTexts.minOfOrNull { it.x } ?: Float.MAX_VALUE
            val imageMinX = clipboardImages.minOfOrNull { it.x } ?: Float.MAX_VALUE
            val minX = minOf(strokeMinX, textMinX, imageMinX).let { if (it == Float.MAX_VALUE) 0f else it }

            val strokeMinY = clipboardStrokes.flatMap { it.points }.minOfOrNull { it.y } ?: Float.MAX_VALUE
            val textMinY = clipboardTexts.minOfOrNull { it.y } ?: Float.MAX_VALUE
            val imageMinY = clipboardImages.minOfOrNull { it.y } ?: Float.MAX_VALUE
            val minY = minOf(strokeMinY, textMinY, imageMinY).let { if (it == Float.MAX_VALUE) 0f else it }
            
            dx = targetX - minX
            dy = targetY - minY
        } else {
            dx = offset
            dy = offset
        }

        val pastedStrokes = clipboardStrokes.map { it.copy(points = it.points.map { p -> p.copy(x = p.x + dx, y = p.y + dy) }) }
        val pastedTexts = clipboardTexts.map { it.copy(id = java.util.UUID.randomUUID().toString(), x = it.x + dx, y = it.y + dy) }
        val pastedImages = clipboardImages.map { it.copy(id = java.util.UUID.randomUUID().toString(), x = it.x + dx, y = it.y + dy) }

        // Auto-select pasted items
        selectedStrokes.addAll(pastedStrokes)
        selectedTexts.addAll(pastedTexts)
        selectedImages.addAll(pastedImages)
        selectionPageIndex = pageIndex
        activePageIndex = pageIndex
    }

    fun duplicateSelection() {
        if (selectionPageIndex == -1) return
        copySelection()
        pasteSelection(selectionPageIndex)
    }

    private fun clonePageEntity(source: PageEntity, targetPageNumber: Int): PageEntity {
        val clonedStrokes = source.drawingData.map { stroke ->
            stroke.copy(points = stroke.points.map { it.copy() })
        }
        val clonedTexts = source.textData.map { text ->
            text.copy(id = java.util.UUID.randomUUID().toString())
        }
        val clonedImages = source.imageData.map { img ->
            img.copy(id = java.util.UUID.randomUUID().toString())
        }
        return PageEntity(
            pageId = 0,
            noteId = selectedNoteWithPages?.note?.id ?: 0,
            pageNumber = targetPageNumber,
            drawingData = clonedStrokes,
            textData = clonedTexts,
            imageData = clonedImages,
            audioData = emptyList(),
            paperStyle = source.paperStyle,
            canvasColor = source.canvasColor,
            backgroundUri = source.backgroundUri
        )
    }

    private fun normalizePageNumbers() {
        for (i in currentPages.indices) {
            if (currentPages[i].pageNumber != i) {
                currentPages[i] = currentPages[i].copy(pageNumber = i)
            }
        }
    }

    private fun remapStacksForInsert(insertIndex: Int) {
        val remappedUndo = undoStack.map { action ->
            if (action.pageIndex >= insertIndex) action.copy(pageIndex = action.pageIndex + 1) else action
        }
        undoStack.clear()
        undoStack.addAll(remappedUndo)
        val remappedRedo = redoStack.map { action ->
            if (action.pageIndex >= insertIndex) action.copy(pageIndex = action.pageIndex + 1) else action
        }
        redoStack.clear()
        redoStack.addAll(remappedRedo)
        if (activeAudioPageIndex >= insertIndex) {
            activeAudioPageIndex += 1
        }
    }

    private fun remapStacksForDelete(removedIndex: Int) {
        val remappedUndo = undoStack.mapNotNull { action ->
            when {
                action.pageIndex == removedIndex -> null
                action.pageIndex > removedIndex -> action.copy(pageIndex = action.pageIndex - 1)
                else -> action
            }
        }
        undoStack.clear()
        undoStack.addAll(remappedUndo)
        val remappedRedo = redoStack.mapNotNull { action ->
            when {
                action.pageIndex == removedIndex -> null
                action.pageIndex > removedIndex -> action.copy(pageIndex = action.pageIndex - 1)
                else -> action
            }
        }
        redoStack.clear()
        redoStack.addAll(remappedRedo)
        when {
            activeAudioPageIndex == removedIndex -> stopAudio()
            activeAudioPageIndex > removedIndex -> activeAudioPageIndex -= 1
        }
    }

    private fun remapPageIndexForMove(index: Int, fromIndex: Int, toIndex: Int): Int {
        if (index == fromIndex) return toIndex
        return if (fromIndex < toIndex) {
            if (index in (fromIndex + 1)..toIndex) index - 1 else index
        } else {
            if (index in toIndex until fromIndex) index + 1 else index
        }
    }

    fun addNewPage() {
        insertPageAt(currentPages.size, activePageIndex)
    }

    fun insertPageAt(index: Int, inheritFromIndex: Int = activePageIndex) {
        commitSelection()
        val insertIndex = index.coerceIn(0, currentPages.size)
        val templatePage = currentPages.getOrNull(inheritFromIndex)
        val newPage = PageEntity(
            noteId = selectedNoteWithPages?.note?.id ?: 0,
            pageNumber = insertIndex,
            paperStyle = templatePage?.paperStyle ?: 0,
            canvasColor = templatePage?.canvasColor ?: -1
        )
        remapStacksForInsert(insertIndex)
        currentPages.add(insertIndex, newPage)
        normalizePageNumbers()
        activePageIndex = insertIndex
        scheduleLiveSync()
    }

    fun copyPageAt(index: Int) {
        val source = currentPages.getOrNull(index) ?: return
        copiedPage = clonePageEntity(source, 0)
    }

    fun pastePageAfter(index: Int): Boolean {
        val template = copiedPage ?: return false
        commitSelection()
        val insertIndex = (index + 1).coerceIn(0, currentPages.size)
        val pasted = clonePageEntity(template, insertIndex)
        remapStacksForInsert(insertIndex)
        currentPages.add(insertIndex, pasted)
        normalizePageNumbers()
        activePageIndex = insertIndex
        scheduleLiveSync()
        return true
    }

    fun duplicatePageAt(index: Int) {
        val source = currentPages.getOrNull(index) ?: return
        commitSelection()
        val insertIndex = (index + 1).coerceIn(0, currentPages.size)
        val duplicated = clonePageEntity(source, insertIndex)
        remapStacksForInsert(insertIndex)
        currentPages.add(insertIndex, duplicated)
        normalizePageNumbers()
        activePageIndex = insertIndex
        scheduleLiveSync()
    }

    fun clearPageAt(index: Int) {
        val page = currentPages.getOrNull(index) ?: return
        commitSelection()
        if (page.drawingData.isEmpty() && page.textData.isEmpty() && page.imageData.isEmpty()) return
        undoStack.add(
            EditorAction(
                pageIndex = index,
                strokes = page.drawingData,
                texts = page.textData,
                images = page.imageData,
                isAdd = false
            )
        )
        redoStack.clear()
        currentPages[index] = page.copy(
            drawingData = emptyList(),
            textData = emptyList(),
            imageData = emptyList()
        )
        activePageIndex = index
        scheduleLiveSync()
    }

    fun deletePageAt(index: Int) {
        commitSelection()
        if (currentPages.size <= 1 || index !in currentPages.indices) return
        currentPages.removeAt(index)
        remapStacksForDelete(index)
        normalizePageNumbers()
        if (activePageIndex >= currentPages.size) {
            activePageIndex = currentPages.lastIndex
        } else if (activePageIndex > index) {
            activePageIndex -= 1
        }
        scheduleLiveSync()
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        commitSelection()
        if (fromIndex == toIndex || fromIndex !in currentPages.indices || toIndex !in currentPages.indices) return
        val page = currentPages.removeAt(fromIndex)
        currentPages.add(toIndex, page)
        val remappedUndo = undoStack.map { it.copy(pageIndex = remapPageIndexForMove(it.pageIndex, fromIndex, toIndex)) }
        undoStack.clear()
        undoStack.addAll(remappedUndo)
        val remappedRedo = redoStack.map { it.copy(pageIndex = remapPageIndexForMove(it.pageIndex, fromIndex, toIndex)) }
        redoStack.clear()
        redoStack.addAll(remappedRedo)
        if (activeAudioPageIndex in 0..currentPages.lastIndex) {
            activeAudioPageIndex = remapPageIndexForMove(activeAudioPageIndex, fromIndex, toIndex)
        }
        activePageIndex = remapPageIndexForMove(activePageIndex, fromIndex, toIndex)
        normalizePageNumbers()
        scheduleLiveSync()
    }

    fun updatePagePaperStyle(index: Int, style: Int) {
        if (index in currentPages.indices) {
            currentPages[index] = currentPages[index].copy(paperStyle = style)
            scheduleLiveSync()
        }
    }

    fun updatePageCanvasColor(index: Int, color: Int) {
        if (index in currentPages.indices) {
            currentPages[index] = currentPages[index].copy(canvasColor = color)
            scheduleLiveSync()
        }
    }

    fun updateActivePageBackground(uri: String?) { if (currentPages.isNotEmpty()) { currentPages[activePageIndex] = currentPages[activePageIndex].copy(backgroundUri = uri); scheduleLiveSync() } }
    fun updateActivePagePaperStyle(style: Int) { updatePagePaperStyle(activePageIndex, style) }
    fun updateActivePageCanvasColor(color: Int) { updatePageCanvasColor(activePageIndex, color) }

    fun updateEraserWidth(width: Float) {
        currentEraserWidth = width
        prefs?.edit()?.putFloat("eraser_width", width)?.apply()
    }

    fun addStrokeToPage(pageIndex: Int, stroke: StrokeData) { val page = currentPages[pageIndex]; currentPages[pageIndex] = page.copy(drawingData = page.drawingData + stroke); undoStack.add(EditorAction(pageIndex, strokes = listOf(stroke), isAdd = true)); redoStack.clear(); activePageIndex = pageIndex; scheduleLiveSync() }
    fun removeStrokeFromPage(pageIndex: Int, stroke: StrokeData) { val page = currentPages[pageIndex]; currentPages[pageIndex] = page.copy(drawingData = page.drawingData.filter { it !== stroke }); undoStack.add(EditorAction(pageIndex, strokes = listOf(stroke), isAdd = false)); redoStack.clear(); activePageIndex = pageIndex; scheduleLiveSync() }
    fun removeStrokesFromPage(pageIndex: Int, strokesToRemove: List<StrokeData>) {
        if (pageIndex !in currentPages.indices || strokesToRemove.isEmpty()) return
        val page = currentPages[pageIndex]
        currentPages[pageIndex] = page.copy(drawingData = page.drawingData.filter { s -> strokesToRemove.none { it === s } })
        undoStack.add(EditorAction(pageIndex, strokes = strokesToRemove, isAdd = false))
        redoStack.clear()
        activePageIndex = pageIndex
        scheduleLiveSync()
    }
    fun undo() {
        commitSelection()
        val action = undoStack.removeLastOrNull() ?: return
        redoStack.add(action)
        val page = currentPages[action.pageIndex]
        
        var newDrawingData = page.drawingData
        var newTextData = page.textData
        var newImageData = page.imageData
        var newAudioData = page.audioData

        if (action.isAdd) {
            newDrawingData = newDrawingData.filter { s -> action.strokes.none { it === s } }
            newTextData = newTextData.filter { t -> action.texts.none { it.id == t.id } }
            newImageData = newImageData.filter { i -> action.images.none { it.id == i.id } }
            newAudioData = newAudioData.filter { a -> action.audios.none { it.id == a.id } }
        } else {
            newDrawingData = newDrawingData + action.strokes
            newTextData = newTextData + action.texts
            newImageData = newImageData + action.images
            newAudioData = newAudioData + action.audios
        }

        currentPages[action.pageIndex] = page.copy(
            drawingData = newDrawingData,
            textData = newTextData,
            imageData = newImageData,
            audioData = newAudioData
        )
        activePageIndex = action.pageIndex
        scheduleLiveSync()
    }

    fun redo() {
        commitSelection()
        val action = redoStack.removeLastOrNull() ?: return
        undoStack.add(action)
        val page = currentPages[action.pageIndex]

        var newDrawingData = page.drawingData
        var newTextData = page.textData
        var newImageData = page.imageData
        var newAudioData = page.audioData

        if (action.isAdd) {
            newDrawingData = newDrawingData + action.strokes
            newTextData = newTextData + action.texts
            newImageData = newImageData + action.images
            newAudioData = newAudioData + action.audios
        } else {
            newDrawingData = newDrawingData.filter { s -> action.strokes.none { it === s } }
            newTextData = newTextData.filter { t -> action.texts.none { it.id == t.id } }
            newImageData = newImageData.filter { i -> action.images.none { it.id == i.id } }
            newAudioData = newAudioData.filter { a -> action.audios.none { it.id == a.id } }
        }

        currentPages[action.pageIndex] = page.copy(
            drawingData = newDrawingData,
            textData = newTextData,
            imageData = newImageData,
            audioData = newAudioData
        )
        activePageIndex = action.pageIndex
        scheduleLiveSync()
    }
    fun isNoteBlank(): Boolean {
        if (currentTitle != "New Note" || currentPages.size > 1) return false
        val p = currentPages.firstOrNull() ?: return true
        return p.drawingData.isEmpty() &&
            p.textData.isEmpty() &&
            p.imageData.isEmpty() &&
            p.audioData.isEmpty() &&
            p.backgroundUri == null &&
            p.paperStyle == 0 &&
            p.canvasColor == -1
    }

    fun navigateBack(): Boolean {
        if (currentScreen == 1) {
            closeEditing()
            return true
        }
        if (currentScreen == 2) {
            currentScreen = 0
            return true
        }
        if (currentScreen == 0) {
            if (currentFolderFilter == "Trash") {
                currentFolderFilter = "All Notes"
                return true
            }
            if (currentFolderFilter != "All Notes") {
                if (currentFolderFilter.contains("/")) {
                    currentFolderFilter = currentFolderFilter.substringBeforeLast("/")
                } else {
                    currentFolderFilter = "All Notes"
                }
                return true
            }
        }
        return false
    }

    fun navigateHome() {
        currentScreen = 0
        currentFolderFilter = "All Notes"
    }

    fun openNoteForEditing(noteWP: NoteWithPages?, isInfinite: Boolean = false) {
        editorSessionId += 1L
        isClosingCurrentSession = false
        if (noteWP != null && noteWP.note.id > 0) {
            sessionSavedNoteIds[editorSessionId] = noteWP.note.id
        }
        selectedNoteWithPages = noteWP; undoStack.clear(); redoStack.clear(); copiedPage = null; currentColor = Color.Black; currentStrokeWidth = 8f; currentEraserWidth = 20f; currentTextSize = 40f; currentFontName = "Default"; setTool(DrawingTool.PEN); currentPages.clear()
        isCurrentNoteInfinite = noteWP?.note?.isInfinite ?: isInfinite
        cameraResetTrigger++
        cameraPan = androidx.compose.ui.geometry.Offset.Zero
        cameraZoom = 1f
        
        if (noteWP != null) {
            currentTitle = noteWP.note.title
            
            if (noteWP.note.pdfPath != null && noteWP.note.pdfPageCount > 0) {
                // VIRTUAL PAGINATION: Build a full list of 3000 pages in memory instantly
                val pdfPath = noteWP.note.pdfPath
                val count = noteWP.note.pdfPageCount
                val existingPages = noteWP.pages.associateBy { it.pageNumber }
                
                // Find the maximum page number to handle appended pages
                val maxPageNum = maxOf(count - 1, noteWP.pages.maxOfOrNull { it.pageNumber } ?: 0)
                
                val fullPages = (0..maxPageNum).map { i ->
                    existingPages[i] ?: PageEntity(
                        noteId = noteWP.note.id,
                        pageNumber = i,
                        backgroundUri = if (i < count) "$pdfPath?pdfPage=$i" else null
                    )
                }
                currentPages.addAll(fullPages)
            } else if (noteWP.pages.isNotEmpty()) {
                currentPages.addAll(noteWP.pages)
            } else {
                currentPages.add(PageEntity(noteId = noteWP.note.id, pageNumber = 0))
            }
            activePageIndex = 0
        } else {
            currentTitle = "New Note"
            currentPages.add(PageEntity(noteId = 0, pageNumber = 0))
            activePageIndex = 0
        }
        currentScreen = 1
    }

    fun closeEditing() {
        if (currentScreen != 1 || isClosingCurrentSession) return
        isClosingCurrentSession = true
        liveSyncJob?.cancel()
        commitSelection()
        cancelRecording()
        discardPendingAudio()
        pendingAudioPinPlacementId = null
        pendingAudioFocusRequest = null
        focusedAudioHighlightId = null
        stopAudio()
        copiedPage = null
        val sessionId = editorSessionId
        val shouldSave = !isNoteBlank()
        val date = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
        val capturedNote = selectedNoteWithPages?.note
        val capturedPages = currentPages.toList()
        val capturedTitle = currentTitle
        val capturedIsInfinite = isCurrentNoteInfinite
        val capturedFolder = capturedNote?.folder ?: if (currentFolderFilter == "All Notes" || currentFolderFilter == "Trash") "General" else currentFolderFilter
        selectedNoteWithPages = null
        currentScreen = 0
        if (shouldSave) {
            lastSaveJob = viewModelScope.launch {
                saveCurrentNoteToDb(
                    date = date,
                    noteOverride = capturedNote,
                    pagesOverride = capturedPages,
                    titleOverride = capturedTitle,
                    isInfiniteOverride = capturedIsInfinite,
                    folderOverride = capturedFolder,
                    sessionId = sessionId,
                    pushRealtime = true
                )
            }
        }
    }

    fun saveCurrentNote(date: String) {
        val sessionId = editorSessionId
        lastSaveJob = viewModelScope.launch {
            isSaving = true
            try {
                saveCurrentNoteToDb(date = date, sessionId = sessionId, pushRealtime = true)
            } finally {
                isSaving = false
            }
        }
    }

    internal suspend fun awaitPendingSave() {
        lastSaveJob?.join()
    }

    internal fun hasActiveSaveJob(): Boolean = lastSaveJob?.isActive == true

    private suspend fun saveCurrentNoteToDb(
        date: String,
        noteOverride: Note? = null,
        pagesOverride: List<PageEntity>? = null,
        titleOverride: String? = null,
        isInfiniteOverride: Boolean? = null,
        folderOverride: String? = null,
        sessionId: Long = editorSessionId,
        pushRealtime: Boolean = false
    ) {
        saveMutex.withLock {
            commitSelection()
            val timestamp = System.currentTimeMillis()
            val existingId = (noteOverride?.id ?: selectedNoteWithPages?.note?.id ?: 0)
                .takeIf { it > 0 }
                ?: sessionSavedNoteIds[sessionId]
                ?: 0
            val baseNote = noteOverride ?: selectedNoteWithPages?.note
            val resolvedFolder = folderOverride
                ?: baseNote?.folder
                ?: if (currentFolderFilter == "All Notes" || currentFolderFilter == "Trash") "General" else currentFolderFilter
            val noteToSave = if (baseNote != null) {
                baseNote.copy(
                    id = existingId,
                    title = titleOverride ?: currentTitle,
                    date = date,
                    folder = resolvedFolder,
                    isInfinite = isInfiniteOverride ?: isCurrentNoteInfinite,
                    updatedAt = timestamp,
                    pdfPageCount = if (noteOverride == null && baseNote.pdfPath != null) {
                        currentPages.size
                    } else {
                        baseNote.pdfPageCount
                    }
                )
            } else {
                Note(
                    id = existingId,
                    title = titleOverride ?: currentTitle,
                    content = "",
                    date = date,
                    folder = resolvedFolder,
                    isInfinite = isInfiniteOverride ?: isCurrentNoteInfinite,
                    updatedAt = timestamp
                )
            }

            val pagesSnapshot = pagesOverride ?: currentPages.toList()
            var persistedNoteId = 0

            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val noteId = if (noteToSave.id == 0) {
                    val newId = dao.insertNote(noteToSave).toInt()
                    sessionSavedNoteIds[sessionId] = newId
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        if (editorSessionId == sessionId && currentScreen == 1 && !isClosingCurrentSession) {
                            selectedNoteWithPages = NoteWithPages(noteToSave.copy(id = newId), pagesSnapshot)
                        }
                    }
                    newId
                } else {
                    dao.updateNote(noteToSave)
                    noteToSave.id
                }
                persistedNoteId = noteId

                val pagesToPersist = pagesSnapshot.filter { page ->
                    val isModified = page.drawingData.isNotEmpty() ||
                        page.textData.isNotEmpty() ||
                        page.imageData.isNotEmpty() ||
                        page.audioData.isNotEmpty() ||
                        page.paperStyle != 0 ||
                        page.canvasColor != -1
                    val isPdfPage = noteToSave.pdfPath != null && page.backgroundUri?.startsWith(noteToSave.pdfPath) == true
                    if (isPdfPage) isModified else true
                }.map { page ->
                    page.copy(pageId = 0, noteId = noteId)
                }

                dao.updatePagesAtomic(noteId, pagesToPersist)

                if (pushRealtime && realtimeSync.hasActiveSession()) {
                    realtimeSync.pushNote(
                        NoteWithPages(noteToSave.copy(id = persistedNoteId), pagesToPersist),
                        userEmail
                    )
                }
            }
        }
    }

    fun importFont(context: android.content.Context, uri: android.net.Uri, fontName: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val fontsDir = java.io.File(context.filesDir, "custom_fonts"); if (!fontsDir.exists()) fontsDir.mkdirs()
                var ext = ".ttf"
                val cursor = context.contentResolver.query(uri, null, null, null, null); cursor?.use { if (it.moveToFirst()) { val name = it.getString(it.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)); if (name.endsWith(".otf", true)) ext = ".otf" } }
                val fileName = "font_${System.currentTimeMillis()}$ext"; val destFile = java.io.File(fontsDir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input -> java.io.FileOutputStream(destFile).use { output -> input.copyTo(output) } }
                val customFont = com.midknight.pixelnotes.data.CustomFont(name = fontName, fileName = fileName)
                dao.insertCustomFont(customFont)
                realtimeSync.pushCustomFont(customFont, userEmail)
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun deleteFont(context: android.content.Context, font: com.midknight.pixelnotes.data.CustomFont) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val file = java.io.File(java.io.File(context.filesDir, "custom_fonts"), font.fileName)
                if (file.exists()) file.delete()
                dao.deleteCustomFont(font)
                realtimeSync.pushCustomFontDeleted(font.name)
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun recoverStorageSpace(context: android.content.Context, onComplete: (String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val freedBytes = pruneOrphanFiles()
            val mbRecovered = freedBytes / (1024 * 1024)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { 
                onComplete("Freed $mbRecovered MB of ghost files.") 
            }
        }
    }

    private suspend fun pruneOrphanFiles(): Long {
        var deletedBytes = 0L
        try {
            val allNotesWP: List<com.midknight.pixelnotes.data.NoteWithPages> = dao.getNotesWithPagesSync()
            val activeFiles = mutableSetOf<String>()
            
            allNotesWP.forEach { noteWP ->
                noteWP.pages.forEach { page ->
                    // 1. Collect PDFs and Background Images
                    page.backgroundUri?.let { uri ->
                        if (uri.contains("imported_pdfs/")) {
                            val path = uri.split("?pdfPage=")[0]
                            activeFiles.add(java.io.File(path).name)
                        } else if (uri.contains("inserted_images/")) {
                            activeFiles.add(uri.substringAfterLast("/"))
                        }
                    }
                    // 2. Collect Images
                    page.imageData.forEach { img ->
                        if (img.uri.startsWith("internal://")) {
                            activeFiles.add(img.uri.removePrefix("internal://"))
                        } else if (img.uri.contains("inserted_images/")) {
                            activeFiles.add(img.uri.substringAfterLast("/"))
                        }
                    }
                    // 3. Collect Audio
                    page.audioData.forEach { audio ->
                        activeFiles.add(java.io.File(audio.uri).name)
                    }
                }
            }

            // Prune folders
            val dirs = listOf("inserted_images", "audio_notes", "imported_pdfs")
            dirs.forEach { dirName ->
                val dir = java.io.File(context.filesDir, dirName)
                if (dir.exists()) {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile && !activeFiles.contains(file.name)) {
                            deletedBytes += file.length()
                            file.delete()
                            android.util.Log.d("NotesViewModel", "Pruned orphan: ${file.name}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return deletedBytes
    }

    fun importPdfDocument(context: android.content.Context, uri: android.net.Uri) {
        isImportingPdf = true
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            var pdfName = "Imported Document"
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use { if (it.moveToFirst()) pdfName = it.getString(it.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)).removeSuffix(".pdf") }

            val importer = com.midknight.pixelnotes.domain.PdfImporter(context)
            val result = importer.importPdfRealTime(uri)

            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (result != null) {
                    val pdfPath = result.first
                    val pageCount = result.second
                    
                    if (currentScreen == 0) {
                        editorSessionId += 1L
                        isClosingCurrentSession = false
                        val importSessionId = editorSessionId
                        commitSelection()
                        selectedNoteWithPages = null
                        currentTitle = pdfName

                        val newPages = (0 until pageCount).map { i ->
                            PageEntity(noteId = 0, pageNumber = i, backgroundUri = "$pdfPath?pdfPage=$i")
                        }
                        currentPages.clear()
                        currentPages.addAll(newPages)
                        activePageIndex = 0
                        isCurrentNoteInfinite = false
                        currentScreen = 1

                        saveCurrentNoteToDb(
                            date = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date()),
                            titleOverride = pdfName,
                            noteOverride = Note(
                                title = pdfName,
                                content = "",
                                date = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date()),
                                pdfPath = pdfPath,
                                pdfPageCount = pageCount
                            ),
                            sessionId = importSessionId,
                            pushRealtime = true
                        )
                    } else {
                        // Still support appending to existing notes (this might be slower but consistent)
                        commitSelection()
                        val startIdx = currentPages.size
                        val newPages = (0 until pageCount).map { i ->
                            PageEntity(noteId = selectedNoteWithPages?.note?.id ?: 0, pageNumber = startIdx + i, backgroundUri = "$pdfPath?pdfPage=$i")
                        }
                        currentPages.addAll(newPages)
                        activePageIndex = currentPages.lastIndex
                    }
                }
                isImportingPdf = false
            }
        }
    }

    fun moveToTrash() {
        val notesSnapshot = selectedNotes.toList()
        val foldersSnapshot = selectedFolders.toList()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            notesSnapshot.forEach {
                val updated = it.note.copy(inTrash = true, updatedAt = System.currentTimeMillis())
                dao.updateNote(updated)
                realtimeSync.pushNote(it.copy(note = updated), userEmail)
            }
            foldersSnapshot.forEach {
                dao.trashNotesInFolderCascade(it.path)
                realtimeSync.pushFolderDeleted(it.path)
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { clearSelection() }
        }
    }

    fun restoreFromTrash() {
        val notesSnapshot = selectedNotes.toList()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            notesSnapshot.forEach {
                val updated = it.note.copy(inTrash = false, updatedAt = System.currentTimeMillis())
                dao.updateNote(updated)
                realtimeSync.pushNote(it.copy(note = updated), userEmail)
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { clearSelection() }
        }
    }

    fun permanentlyDeleteSelected() {
        val notesSnapshot = selectedNotes.toList()
        val foldersSnapshot = selectedFolders.toList()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            notesSnapshot.forEach { noteWP ->
                noteWP.pages.forEach { page -> page.backgroundUri?.let { uri -> if (uri.contains("?pdfPage=")) { val path = uri.split("?pdfPage=")[0]; val file = java.io.File(path); if (file.exists()) file.delete() } } }
                dao.deleteNote(noteWP.note)
                dao.deletePagesByNoteId(noteWP.note.id)
                realtimeSync.pushNoteDeleted(noteWP.note.syncId)
            }
            foldersSnapshot.forEach { folder ->
                dao.deleteFolderCascade(folder.path)
                realtimeSync.pushFolderDeleted(folder.path)
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { clearSelection() }
        }
    }

    fun deleteFolder(path: String) {
        viewModelScope.launch {
            dao.trashNotesInFolderCascade(path)
            dao.deleteFolderCascade(path)
            realtimeSync.pushFolderDeleted(path)
            if (currentFolderFilter == path || currentFolderFilter.startsWith("$path/")) currentFolderFilter = "All Notes"
        }
    }

    fun emptyTrash() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val trashedNotes = dao.getTrashedNotesSync()
            trashedNotes.forEach { noteWP ->
                noteWP.pages.forEach { page -> page.backgroundUri?.let { uri -> if (uri.contains("?pdfPage=")) { val path = uri.split("?pdfPage=")[0]; val file = java.io.File(path); if (file.exists()) file.delete() } } }
                dao.deleteNote(noteWP.note)
                dao.deletePagesByNoteId(noteWP.note.id)
                realtimeSync.pushNoteDeleted(noteWP.note.syncId)
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { showEmptyTrashDialog = false }
        }
    }

    fun toggleSelection(note: NoteWithPages) { 
        if (selectedNotes.any { it.note.id == note.note.id }) selectedNotes.removeAll { it.note.id == note.note.id } 
        else selectedNotes.add(note) 
    }

    fun toggleFolderSelection(folder: FolderEntity) {
        if (selectedFolders.any { it.path == folder.path }) selectedFolders.removeAll { it.path == folder.path }
        else selectedFolders.add(folder)
    }

    fun clearSelection() { 
        selectedNotes.clear() 
        selectedFolders.clear()
    }

    fun moveNoteToFolder(noteId: Int, folderPath: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val noteWP = notes.value.find { it.note.id == noteId }
            if (noteWP != null) {
                val updated = noteWP.note.copy(folder = folderPath, updatedAt = System.currentTimeMillis())
                dao.updateNote(updated)
                realtimeSync.pushNote(noteWP.copy(note = updated), userEmail)
            }
        }
    }

    fun clickHaptic() {
        hapticManager.click()
    }
    
    fun hydrateNoteWithPages(noteWP: NoteWithPages): NoteWithPages {
        if (noteWP.note.pdfPath == null || noteWP.note.pdfPageCount <= 0) return noteWP
        
        val pdfPath = noteWP.note.pdfPath
        val count = noteWP.note.pdfPageCount
        val existingPages = noteWP.pages.associateBy { it.pageNumber }
        
        // Find the maximum page number to handle appended pages
        val maxPageNum = maxOf(count - 1, noteWP.pages.maxOfOrNull { it.pageNumber } ?: 0)
        
        val fullPages = (0..maxPageNum).map { i ->
            existingPages[i] ?: PageEntity(
                noteId = noteWP.note.id,
                pageNumber = i,
                backgroundUri = if (i < count) "$pdfPath?pdfPage=$i" else null
            )
        }
        return noteWP.copy(pages = fullPages)
    }

    fun moveSelectedNotes(newFolder: String) {
        val snapshot = selectedNotes.toList()
        viewModelScope.launch {
            snapshot.forEach {
                val updated = it.note.copy(folder = newFolder, updatedAt = System.currentTimeMillis())
                dao.updateNote(updated)
                realtimeSync.pushNote(it.copy(note = updated), userEmail)
            }
            clearSelection()
        }
    }
    fun createFolder(name: String, parentPath: String?) {
        val path = if (parentPath == null) name else "$parentPath/$name"
        val entity = FolderEntity(path = path, name = name, parentPath = parentPath)
        viewModelScope.launch {
            dao.insertFolder(entity)
            realtimeSync.pushFolder(entity)
        }
    }
    fun renameFolder(oldPath: String, newName: String) {
        val parentPath = oldPath.substringBeforeLast('/', "")
        val newPath = if (parentPath.isEmpty()) newName else "$parentPath/$newName"
        viewModelScope.launch {
            dao.renameFoldersCascade(oldPath, newPath, newName)
            dao.renameNotesFolderCascade(oldPath, newPath)
            realtimeSync.pushFolderDeleted(oldPath)
            realtimeSync.pushFolder(FolderEntity(path = newPath, name = newName, parentPath = parentPath.ifEmpty { null }))
            if (currentFolderFilter == oldPath || currentFolderFilter.startsWith("$oldPath/")) currentFolderFilter = newPath + currentFolderFilter.removePrefix(oldPath)
        }
    }

    fun startRecording(context: android.content.Context) {
        discardPendingAudio()
        val audioDir = java.io.File(context.filesDir, "audio_notes")
        if (!audioDir.exists()) audioDir.mkdirs()

        val anchorBounds = if (!isSelectionEmpty && selectionPageIndex == activePageIndex) {
            val b = com.midknight.pixelnotes.ui.components.getSelectionBounds(
                selectedStrokes.toList(),
                selectedTexts.toList(),
                selectedImages.toList()
            )
            val linkedId = selectedImages.firstOrNull()?.id
                ?: selectedTexts.firstOrNull()?.id
                ?: selectedStrokes.firstOrNull()?.id
            val linkedType = when {
                selectedImages.isNotEmpty() -> "image"
                selectedTexts.isNotEmpty() -> "text"
                selectedStrokes.isNotEmpty() -> "stroke"
                else -> null
            }
            PendingRecordedAudio(
                filePath = "",
                pageIndex = activePageIndex,
                durationMs = 0L,
                anchorX = b.center.x,
                anchorY = b.center.y,
                anchorWidth = b.width,
                anchorHeight = b.height,
                linkedObjectId = linkedId,
                linkedObjectType = linkedType
            )
        } else {
            PendingRecordedAudio(
                filePath = "",
                pageIndex = activePageIndex,
                durationMs = 0L,
                anchorX = 540f,
                anchorY = 300f,
                anchorWidth = 0f,
                anchorHeight = 0f,
                linkedObjectId = null,
                linkedObjectType = null
            )
        }
        activeRecordingAnchor = anchorBounds

        val fileName = "audio_${System.currentTimeMillis()}.m4a"
        currentRecordingFile = java.io.File(audioDir, fileName)
        recordingAccumulatedMs = 0L
        recordingSegmentStartMs = System.currentTimeMillis()
        recordingDuration = 0L
        recordingAmplitude = 0f
        isRecordingPaused = false

        mediaRecorder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            android.media.MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            android.media.MediaRecorder()
        }.apply {
            setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
            setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
            setOutputFile(currentRecordingFile?.absolutePath)
            try {
                prepare()
                start()
                isRecording = true
                startRecordingTimer()
            } catch (e: Exception) {
                e.printStackTrace()
                activeRecordingAnchor = null
                currentRecordingFile?.delete()
                currentRecordingFile = null
            }
        }
    }

    fun pauseRecording() {
        if (!isRecording || isRecordingPaused) return
        try {
            mediaRecorder?.pause()
            recordingAccumulatedMs += (System.currentTimeMillis() - recordingSegmentStartMs).coerceAtLeast(0L)
            recordingDuration = recordingAccumulatedMs
            recordingAmplitude = 0f
            isRecordingPaused = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun resumeRecording() {
        if (!isRecording || !isRecordingPaused) return
        try {
            mediaRecorder?.resume()
            recordingSegmentStartMs = System.currentTimeMillis()
            isRecordingPaused = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun startRecordingTimer() {
        recordingJob?.cancel()
        recordingJob = viewModelScope.launch {
            while (isRecording) {
                if (!isRecordingPaused) {
                    recordingDuration = recordingAccumulatedMs + (System.currentTimeMillis() - recordingSegmentStartMs).coerceAtLeast(0L)
                    recordingAmplitude = try { mediaRecorder?.maxAmplitude?.toFloat() ?: 0f } catch (_: Exception) { 0f }
                }
                kotlinx.coroutines.delay(90)
            }
        }
    }

    fun finishRecordingToReview() {
        if (!isRecording) return
        val finalDuration = if (isRecordingPaused) {
            recordingAccumulatedMs
        } else {
            recordingAccumulatedMs + (System.currentTimeMillis() - recordingSegmentStartMs).coerceAtLeast(0L)
        }
        isRecording = false
        isRecordingPaused = false
        recordingJob?.cancel()
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaRecorder = null

        val file = currentRecordingFile
        val anchor = activeRecordingAnchor
        currentRecordingFile = null
        activeRecordingAnchor = null
        if (file != null && file.exists() && file.length() > 0L) {
            pendingRecordedAudio = PendingRecordedAudio(
                filePath = file.absolutePath,
                pageIndex = anchor?.pageIndex ?: activePageIndex,
                durationMs = finalDuration.coerceAtLeast(recordingDuration),
                anchorX = anchor?.anchorX ?: 540f,
                anchorY = anchor?.anchorY ?: 300f,
                anchorWidth = anchor?.anchorWidth ?: 0f,
                anchorHeight = anchor?.anchorHeight ?: 0f,
                linkedObjectId = anchor?.linkedObjectId,
                linkedObjectType = anchor?.linkedObjectType
            )
        } else {
            file?.delete()
        }
        recordingDuration = 0L
        recordingAmplitude = 0f
    }

    fun stopRecording() {
        finishRecordingToReview()
    }

    fun commitPendingAudio(title: String, startPinPlacement: Boolean) {
        val draft = pendingRecordedAudio ?: return
        pendingRecordedAudio = null
        val newId = java.util.UUID.randomUUID().toString()
        val audioData = com.midknight.pixelnotes.domain.AudioData(
            id = newId,
            uri = draft.filePath,
            x = draft.anchorX,
            y = draft.anchorY,
            durationMs = draft.durationMs,
            title = title.trim(),
            createdAt = System.currentTimeMillis(),
            anchorWidth = draft.anchorWidth,
            anchorHeight = draft.anchorHeight,
            linkedObjectId = if (startPinPlacement) null else draft.linkedObjectId,
            linkedObjectType = if (startPinPlacement) null else draft.linkedObjectType
        )
        addAudioToPage(draft.pageIndex, audioData)
        if (startPinPlacement) {
            pendingAudioPinPlacementId = newId
        }
        scheduleLiveSync()
    }

    fun discardPendingAudio() {
        val draft = pendingRecordedAudio ?: return
        pendingRecordedAudio = null
        try {
            java.io.File(draft.filePath).delete()
        } catch (_: Exception) {
        }
    }

    fun renameAudioNote(pageIndex: Int, audioId: String, newTitle: String) {
        if (pageIndex !in currentPages.indices) return
        val page = currentPages[pageIndex]
        currentPages[pageIndex] = page.copy(
            audioData = page.audioData.map { audio ->
                if (audio.id == audioId) audio.copy(title = newTitle.trim()) else audio
            }
        )
        scheduleLiveSync()
    }

    fun linkAudioToLocation(pageIndex: Int, audioId: String, x: Float, y: Float) {
        if (pageIndex !in currentPages.indices) return
        val page = currentPages[pageIndex]
        val hitImage = page.imageData.firstOrNull { x in it.x..(it.x + it.width) && y in it.y..(it.y + it.height) }
        val hitText = if (hitImage == null) {
            page.textData.firstOrNull { x in it.x..(it.x + it.maxWidth) && y in it.y..(it.y + it.fontSize * 3f) }
        } else {
            null
        }
        currentPages[pageIndex] = page.copy(
            audioData = page.audioData.map { audio ->
                if (audio.id == audioId) {
                    when {
                        hitImage != null -> audio.copy(
                            x = hitImage.x + hitImage.width / 2f,
                            y = hitImage.y + hitImage.height / 2f,
                            anchorWidth = hitImage.width,
                            anchorHeight = hitImage.height,
                            linkedObjectId = hitImage.id,
                            linkedObjectType = "image"
                        )
                        hitText != null -> audio.copy(
                            x = hitText.x + hitText.maxWidth * 0.4f,
                            y = hitText.y + hitText.fontSize,
                            anchorWidth = hitText.maxWidth * 0.8f,
                            anchorHeight = hitText.fontSize * 2.5f,
                            linkedObjectId = hitText.id,
                            linkedObjectType = "text"
                        )
                        else -> audio.copy(
                            x = x,
                            y = y,
                            anchorWidth = 220f,
                            anchorHeight = 220f,
                            linkedObjectId = null,
                            linkedObjectType = null
                        )
                    }
                } else {
                    audio
                }
            }
        )
        pendingAudioPinPlacementId = null
        scheduleLiveSync()
    }

    fun requestFocusOnAudio(pageIndex: Int, audio: com.midknight.pixelnotes.domain.AudioData) {
        focusedAudioHighlightId = audio.id
        pendingAudioFocusRequest = AudioFocusTarget(
            pageIndex = pageIndex,
            audioId = audio.id,
            x = audio.x,
            y = audio.y,
            width = audio.anchorWidth.coerceAtLeast(180f),
            height = audio.anchorHeight.coerceAtLeast(180f)
        )
    }

    fun cancelRecording() {
        if (!isRecording) return
        isRecording = false
        isRecordingPaused = false
        recordingJob?.cancel()
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
        currentRecordingFile?.delete()
        currentRecordingFile = null
        activeRecordingAnchor = null
        recordingDuration = 0L
        recordingAmplitude = 0f
    }

    fun playAudio(uri: String, id: String, pageIndex: Int) {
        if (activeAudioUri == uri && activeAudioId == id) {
            if (isPlaying) {
                pauseAudio()
            } else {
                resumeAudio()
            }
            return
        }
        stopAudio()
        activeAudioUri = uri
        activeAudioId = id
        activeAudioPageIndex = pageIndex
        isPlaying = true
        mediaPlayer = android.media.MediaPlayer().apply {
            try {
                setDataSource(uri)
                prepare()
                currentAudioDuration = duration.toLong()
                start()
                startPlaybackTimer()
                setOnCompletionListener { stopAudio() }
            } catch (e: java.io.IOException) {
                e.printStackTrace()
                stopAudio()
            }
        }
    }

    private fun startPlaybackTimer() {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            while (isPlaying) {
                mediaPlayer?.let {
                    val duration = it.duration
                    if (duration > 0) {
                        playbackProgress = (it.currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    }
                }
                kotlinx.coroutines.delay(50)
            }
        }
    }

    fun pauseAudio() {
        isPlaying = false
        playbackJob?.cancel()
        mediaPlayer?.pause()
    }

    fun resumeAudio() {
        isPlaying = true
        mediaPlayer?.start()
        startPlaybackTimer()
    }

    fun seekAudio(progress: Float) {
        mediaPlayer?.let {
            val seekTo = (progress * it.duration).toInt()
            it.seekTo(seekTo)
            playbackProgress = progress
        }
    }

    fun stopAudio() {
        isPlaying = false
        playbackProgress = 0f
        activeAudioUri = null
        activeAudioId = null
        activeAudioPageIndex = -1
        playbackJob?.cancel()
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaPlayer = null
    }

    fun updateAudioPosition(pageIndex: Int, audioId: String, newX: Float, newY: Float) {
        if (pageIndex !in currentPages.indices) return
        val page = currentPages[pageIndex]
        currentPages[pageIndex] = page.copy(audioData = page.audioData.map {
            if (it.id == audioId) it.copy(x = newX, y = newY) else it
        })
    }

    fun deleteAudioNote(pageIndex: Int, audioId: String) {
        if (pageIndex !in currentPages.indices) return
        val page = currentPages[pageIndex]
        val audioToDelete = page.audioData.find { it.id == audioId } ?: return
        currentPages[pageIndex] = page.copy(audioData = page.audioData.filter { it.id != audioId })
        undoStack.add(EditorAction(pageIndex, audios = listOf(audioToDelete), isAdd = false))
        redoStack.clear()
        if (activeAudioUri == audioToDelete.uri) stopAudio()
        scheduleLiveSync()
    }

    fun updateTextOnPage(pageIndex: Int, oldText: TextData, newText: String, newFontName: String? = null) {
        val updatedText = oldText.copy(text = newText, fontName = newFontName ?: oldText.fontName)
        
        // 1. Check if the text is in the main page list
        val page = currentPages[pageIndex]
        if (page.textData.any { it.id == oldText.id }) {
            currentPages[pageIndex] = page.copy(textData = page.textData.map { if (it.id == oldText.id) updatedText else it })
        }
        
        // 2. Check if the text is in the current selection
        val selectedIdx = selectedTexts.indexOfFirst { it.id == oldText.id }
        if (selectedIdx != -1) {
            selectedTexts[selectedIdx] = updatedText
        }

        undoStack.add(EditorAction(pageIndex, texts = listOf(oldText), isAdd = false))
        undoStack.add(EditorAction(pageIndex, texts = listOf(updatedText), isAdd = true))
        redoStack.clear()
        scheduleLiveSync()
    }

    private fun addAudioToPage(pageIndex: Int, audio: com.midknight.pixelnotes.domain.AudioData) {
        if (pageIndex !in currentPages.indices) return
        val page = currentPages[pageIndex]
        currentPages[pageIndex] = page.copy(audioData = page.audioData + audio)
        undoStack.add(EditorAction(pageIndex, audios = listOf(audio), isAdd = true))
        redoStack.clear()
    }

    fun signIn(context: android.content.Context) {
        viewModelScope.launch {
            try {
                val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                val serverClientId = if (resId != 0) {
                    context.getString(resId).takeIf { it.isNotBlank() }
                } else {
                    null
                } ?: com.midknight.pixelnotes.BuildConfig.GOOGLE_WEB_CLIENT_ID

                val credentialManager = androidx.credentials.CredentialManager.create(context)
                val googleIdOption = com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(serverClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = androidx.credentials.GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(context, request)
                val credential = result.credential

                if (credential is androidx.credentials.CustomCredential &&
                    credential.type == com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {

                    val googleIdTokenCredential = com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(credential.data)

                    val capturedEmail = googleIdTokenCredential.id
                    val capturedName = googleIdTokenCredential.displayName
                    val capturedPhoto = googleIdTokenCredential.profilePictureUri?.toString()
                    val idToken = googleIdTokenCredential.idToken

                    if (!capturedEmail.isNullOrEmpty()) {
                        userEmail = capturedEmail
                        userName = capturedName
                        userPhotoUri = capturedPhoto

                        prefs.edit()
                            .putString("user_email", userEmail)
                            .putString("user_name", userName)
                            .putString("user_photo", userPhotoUri)
                            .apply()

                        val firebaseResult = realtimeSync.signInWithGoogleIdToken(idToken)
                        if (firebaseResult.isSuccess) {
                            realtimeSync.startListening(capturedEmail)
                        } else {
                            val message = firebaseResult.exceptionOrNull()?.message ?: "Firebase sign-in failed"
                            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                        }
                    } else {
                        throw Exception("Google account has no associated email.")
                    }
                }
            } catch (e: androidx.credentials.exceptions.NoCredentialException) {
                android.widget.Toast.makeText(context, "Initializing Google Sign-In... please try again", android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                e.printStackTrace()
                android.widget.Toast.makeText(context, "Sign in failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun performInitialSync(context: android.content.Context, email: String) {
        isSyncing = true
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                android.util.Log.d("HandshakeMerge", "Starting initial sync for $email")
                val syncManager = com.midknight.pixelnotes.domain.CloudSyncManager(context)
                
                // 1. Download cloud backup to a "waiting room" (temp ZIP)
                val cloudZip = syncManager.downloadBackupToTemp(email)
                
                if (cloudZip != null && cloudZip.exists()) {
                    android.util.Log.d("HandshakeMerge", "Cloud backup found (${cloudZip.length()} bytes). Starting merge.")
                    // 2. Perform a "Handshake Merge"
                    // This combines cloud notes with local ones record-by-record
                    val mergedCount = mergeCloudData(context, cloudZip)
                    android.util.Log.d("HandshakeMerge", "Merge finished. Imported $mergedCount notes from cloud.")
                    cloudZip.delete()
                } else {
                    android.util.Log.d("HandshakeMerge", "No cloud backup found to merge.")
                }
                
                // 3. Final Backup: Push the unified family to the cloud
                // This ensures the cloud now has Note A + (B, C, D)
                android.util.Log.d("HandshakeMerge", "Uploading unified backup to cloud...")
                syncManager.backupToDrive(email, force = true)
                android.util.Log.d("HandshakeMerge", "Unified backup upload complete.")
                
            } catch (e: Exception) {
                android.util.Log.e("HandshakeMerge", "Initial sync/merge failed", e)
            } finally {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isSyncing = false
                }
            }
        }
    }

    private suspend fun mergeCloudData(context: android.content.Context, zipFile: java.io.File): Int {
        var importCount = 0
        val tempDir = java.io.File(context.cacheDir, "merge_extract_${System.nanoTime()}")
        try {
            if (!tempDir.mkdirs()) return 0

            val allowedMediaDirs = setOf("inserted_images", "audio_notes", "imported_pdfs", "custom_fonts")
            com.midknight.pixelnotes.domain.ZipSecurity.validateZipArchiveEntries(zipFile) { entryName ->
                if (entryName == "database/pixel_notes_database") {
                    true
                } else {
                    val parts = entryName.split('/')
                    parts.size == 3 && parts[0] == "files" && parts[1] in allowedMediaDirs &&
                        parts[2].isNotBlank() && parts[2] != "." && parts[2] != ".."
                }
            }

            var remainingBytes = com.midknight.pixelnotes.domain.ZipSecurity.MAX_TOTAL_BYTES
            var entryCount = 0
            java.util.zip.ZipInputStream(java.io.FileInputStream(zipFile)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount += 1
                    if (entryCount > com.midknight.pixelnotes.domain.ZipSecurity.MAX_ENTRY_COUNT) {
                        throw SecurityException("Merge archive exceeds maximum entry count")
                    }
                    if (!entry.isDirectory) {
                        val destFile = com.midknight.pixelnotes.domain.ZipSecurity.resolveSafeZipEntry(tempDir, entry.name)
                        destFile.parentFile?.mkdirs()
                        java.io.FileOutputStream(destFile).use { out ->
                            val copied = com.midknight.pixelnotes.domain.ZipSecurity.copyBounded(
                                input = zis,
                                output = out,
                                maxEntryBytes = com.midknight.pixelnotes.domain.ZipSecurity.MAX_ENTRY_BYTES,
                                remainingTotalBytes = remainingBytes
                            )
                            remainingBytes -= copied
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val cloudDbFile = java.io.File(tempDir, "database/pixel_notes_database")
            if (cloudDbFile.exists()) {
                val cloudDb = android.database.sqlite.SQLiteDatabase.openDatabase(cloudDbFile.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
                try {
                    val cursor = cloudDb.rawQuery("SELECT * FROM notes", null)
                    val localNotes = dao.getNotesWithPagesSync()
                    val localTitles = localNotes.map { it.note.title }.toSet()

                    cursor.use {
                        if (cursor.moveToFirst()) {
                            do {
                                var title = cursor.getString(cursor.getColumnIndexOrThrow("title"))
                                if (localTitles.contains(title)) {
                                    title = "$title (Cloud)"
                                }

                                val cloudId = cursor.getInt(cursor.getColumnIndexOrThrow("id"))
                                val content = cursor.getString(cursor.getColumnIndexOrThrow("content")) ?: ""
                                val date = cursor.getString(cursor.getColumnIndexOrThrow("date")) ?: ""
                                val folder = cursor.getString(cursor.getColumnIndexOrThrow("folder")) ?: "General"
                                val inTrash = cursor.getInt(cursor.getColumnIndexOrThrow("inTrash")) == 1
                                val isInfinite = cursor.getInt(cursor.getColumnIndexOrThrow("isInfinite")) == 1
                                val updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow("updatedAt"))
                                val syncIdIdx = cursor.getColumnIndex("syncId")
                                val syncId = if (syncIdIdx != -1) {
                                    cursor.getString(syncIdIdx)?.takeIf { it.isNotBlank() }
                                        ?: java.util.UUID.randomUUID().toString()
                                } else {
                                    java.util.UUID.randomUUID().toString()
                                }

                                val newNote = Note(title = title, content = content, date = date, folder = folder, inTrash = inTrash, isInfinite = isInfinite, updatedAt = updatedAt, syncId = syncId)
                                val newId = dao.insertNote(newNote).toInt()

                                val pageCursor = cloudDb.rawQuery("SELECT * FROM pages WHERE noteId = ?", arrayOf(cloudId.toString()))
                                pageCursor.use {
                                    if (pageCursor.moveToFirst()) {
                                        val pages = mutableListOf<PageEntity>()
                                        val converters = com.midknight.pixelnotes.data.Converters()
                                        do {
                                            val pageNumber = pageCursor.getInt(pageCursor.getColumnIndexOrThrow("pageNumber"))
                                            val drawingData = pageCursor.getString(pageCursor.getColumnIndexOrThrow("drawingData")) ?: "[]"
                                            val textData = pageCursor.getString(pageCursor.getColumnIndexOrThrow("textData")) ?: "[]"
                                            val imageData = pageCursor.getString(pageCursor.getColumnIndexOrThrow("imageData")) ?: "[]"
                                            val audioData = pageCursor.getString(pageCursor.getColumnIndexOrThrow("audioData")) ?: "[]"
                                            val bgUri = pageCursor.getString(pageCursor.getColumnIndexOrThrow("backgroundUri"))
                                            val style = pageCursor.getInt(pageCursor.getColumnIndexOrThrow("paperStyle"))
                                            val color = pageCursor.getInt(pageCursor.getColumnIndexOrThrow("canvasColor"))

                                            var finalBgUri = bgUri
                                            if (bgUri != null && bgUri.contains("imported_pdfs/")) {
                                                val fileName = com.midknight.pixelnotes.domain.ZipSecurity.sanitizeFileName(
                                                    java.io.File(bgUri.split("?pdfPage=")[0]).name,
                                                    "document.pdf"
                                                )
                                                val suffix = if (bgUri.contains("?pdfPage=")) "?pdfPage=" + bgUri.split("?pdfPage=")[1] else ""
                                                finalBgUri = java.io.File(java.io.File(context.filesDir, "imported_pdfs"), fileName).absolutePath + suffix
                                            }

                                            val rawImageList = converters.toImageList(imageData)
                                            val normalizedImages = rawImageList.map { img ->
                                                if (img.uri.contains("inserted_images/")) {
                                                    val fileName = com.midknight.pixelnotes.domain.ZipSecurity.sanitizeFileName(
                                                        img.uri.substringAfterLast("/"),
                                                        "image.jpg"
                                                    )
                                                    img.copy(uri = "internal://$fileName")
                                                } else img
                                            }

                                            pages.add(PageEntity(
                                                noteId = newId,
                                                pageNumber = pageNumber,
                                                drawingData = converters.toStrokeList(drawingData),
                                                textData = converters.toTextList(textData),
                                                imageData = normalizedImages,
                                                audioData = converters.toAudioList(audioData),
                                                backgroundUri = finalBgUri,
                                                paperStyle = style,
                                                canvasColor = color
                                            ))
                                        } while (pageCursor.moveToNext())
                                        dao.insertPages(pages)
                                    }
                                }
                                importCount++
                            } while (cursor.moveToNext())
                        }
                    }
                } finally {
                    cloudDb.close()
                }
            }

            listOf("inserted_images", "audio_notes", "imported_pdfs").forEach { dirName ->
                val srcDir = java.io.File(tempDir, "files/$dirName")
                if (srcDir.exists()) {
                    val destDir = java.io.File(context.filesDir, dirName)
                    if (!destDir.exists()) destDir.mkdirs()
                    srcDir.listFiles()?.forEach { file ->
                        if (file.isFile) {
                            try {
                                val safeName = com.midknight.pixelnotes.domain.ZipSecurity.sanitizeFileName(file.name, "media.bin")
                                val destFile = com.midknight.pixelnotes.domain.ZipSecurity.resolveSafeZipEntry(destDir, safeName)
                                file.copyTo(destFile, overwrite = true)
                            } catch (e: Exception) {
                                android.util.Log.e("HandshakeMerge", "Failed to copy media file: ${file.name}", e)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("HandshakeMerge", "Error during record-level merge", e)
        } finally {
            tempDir.deleteRecursively()
        }
        return importCount
    }

    fun signOut(context: android.content.Context) { 
        val email = userEmail
        isSyncing = true
        viewModelScope.launch {
            if (email != null && realtimeSync.hasActiveSession()) {
                runCatching { realtimeSync.syncAllNow(email) }
            }
            liveSyncJob?.cancel()
            realtimeSync.signOut()
            userEmail = null
            userName = null
            userPhotoUri = null
            prefs.edit().clear().commit()
            try {
                val credentialManager = androidx.credentials.CredentialManager.create(context)
                credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
            } catch (e: Exception) {
                e.printStackTrace()
            }
            com.midknight.pixelnotes.domain.CloudSyncManager(context).clearLocalData()
            isSyncing = false
            restartApp(context, "")
        }
    }

    private fun restartApp(context: android.content.Context, message: String) {
        if (message.isNotBlank()) android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        
        // 1. Fully close and nullify the database instance
        com.midknight.pixelnotes.data.NoteDatabase.closeDatabase()
        
        // 2. Prepare a "Warm Restart" intent
        val packageManager = context.packageManager
        val intent = packageManager.getLaunchIntentForPackage(context.packageName)
        
        // 3. Clear the entire Activity task stack
        intent?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        
        // 4. Launch fresh MainActivity (this destroys the current ViewModel and UI state)
        context.startActivity(intent)
        
        // 5. Finish the current instance (foreground stays active, satisfying Android 14 security)
        (context as? android.app.Activity)?.finish()
    }

    var pendingSyncIntent by mutableStateOf<android.content.Intent?>(null)

    fun backupToCloud(context: android.content.Context) {
        val email = userEmail ?: return
        val haptic = com.midknight.pixelnotes.domain.HapticManager(context)
        
        isSyncing = true
        viewModelScope.launch {
            if (currentScreen == 1) {
                saveCurrentNoteToDb(SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date()))
            }

            pruneOrphanFiles()

            val syncManager = com.midknight.pixelnotes.domain.CloudSyncManager(context)
            
            val result = syncManager.backupToDrive(email, force = true)
            isSyncing = false

            val exception = result.exceptionOrNull()
            if (exception is com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
                pendingSyncIntent = exception.intent
            } else if (result.isSuccess) {
                haptic.heavyClick()
                android.widget.Toast.makeText(context, "Backup successful!", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                android.widget.Toast.makeText(context, "Backup failed: ${exception?.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun restoreFromCloudManual(context: android.content.Context) {
        val email = userEmail ?: return
        val haptic = com.midknight.pixelnotes.domain.HapticManager(context)
        isSyncing = true
        viewModelScope.launch {
            com.midknight.pixelnotes.data.NoteDatabase.closeDatabase()
            val result = com.midknight.pixelnotes.domain.CloudSyncManager(context).restoreFromDrive(email)
            isSyncing = false
            if (result.isSuccess) {
                haptic.heavyClick()
                restartApp(context, "Restore successful! Restarting...")
            } else {
                android.widget.Toast.makeText(context, "Restore failed: ${result.exceptionOrNull()?.message}", android.widget.Toast.LENGTH_LONG).show()
                com.midknight.pixelnotes.data.NoteDatabase.getDatabase(context)
            }
        }
    }

    fun purgeCloudData(context: android.content.Context) {
        val email = userEmail ?: return
        isSyncing = true
        viewModelScope.launch {
            val result = realtimeSync.purgeAllCloudData(email)
            isSyncing = false
            if (result.isSuccess) {
                android.widget.Toast.makeText(context, "Cloud data purged successfully", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                android.widget.Toast.makeText(context, "Purge failed: ${result.exceptionOrNull()?.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun createLocalBackup(context: android.content.Context, uri: android.net.Uri) {
        val haptic = com.midknight.pixelnotes.domain.HapticManager(context)
        isSyncing = true
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                if (currentScreen == 1) {
                    saveCurrentNoteToDb(SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date()))
                }
                
                pruneOrphanFiles()
                
                val snapshotFile = java.io.File(context.cacheDir, "local_db_snapshot.db")
                com.midknight.pixelnotes.data.NoteDatabase.createBackupSnapshot(context, snapshotFile)
                
                val syncManager = com.midknight.pixelnotes.domain.CloudSyncManager(context)
                val zipFile = syncManager.createBackupZip(snapshotFile)
                
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    java.io.FileInputStream(zipFile).use { input ->
                        input.copyTo(output)
                    }
                }
                
                zipFile.delete()
                snapshotFile.delete()
                
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isSyncing = false
                    haptic.heavyClick()
                    android.widget.Toast.makeText(context, "Local backup created!", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isSyncing = false
                    android.widget.Toast.makeText(context, "Backup failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun restoreLocalBackup(context: android.content.Context, uri: android.net.Uri) {
        isSyncing = true
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val tempZip = java.io.File(context.cacheDir, "local_restore_temp.zip")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(tempZip).use { output ->
                        input.copyTo(output)
                    }
                }
                
                com.midknight.pixelnotes.data.NoteDatabase.closeDatabase()
                
                val syncManager = com.midknight.pixelnotes.domain.CloudSyncManager(context)
                syncManager.extractBackupZip(tempZip)
                tempZip.delete()
                
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isSyncing = false
                    restartApp(context, "Local backup restored! Restarting...")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isSyncing = false
                    android.widget.Toast.makeText(context, "Restore failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                    com.midknight.pixelnotes.data.NoteDatabase.getDatabase(context)
                }
            }
        }
    }

    fun exportSingleNote(context: android.content.Context, noteWP: NoteWithPages, uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val packager = com.midknight.pixelnotes.domain.SingleNotePackage(context)
                val file = packager.exportNote(noteWP)
                file?.let {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        java.io.FileInputStream(it).use { input ->
                            input.copyTo(output)
                        }
                    }
                    it.delete()
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Note exported successfully!", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun importSingleNote(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val tempZip = java.io.File(context.cacheDir, "import_target.pxnote")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(tempZip).use { output ->
                        input.copyTo(output)
                    }
                }
                
                val packager = com.midknight.pixelnotes.domain.SingleNotePackage(context)
                val importedNote = packager.importNote(tempZip)
                tempZip.delete()

                if (importedNote != null) {
                    val noteId = dao.insertNote(importedNote.note).toInt()
                    val pages = importedNote.pages.map { it.copy(noteId = noteId) }
                    dao.insertPages(pages)
                    
                    val finalNoteWP = NoteWithPages(importedNote.note.copy(id = noteId), pages)
                    
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Note imported: ${importedNote.note.title}", android.widget.Toast.LENGTH_SHORT).show()
                        openNoteForEditing(finalNoteWP)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    fun buildCurrentNoteSnapshot(): NoteWithPages {
        commitSelection()
        val date = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
        val baseNote = selectedNoteWithPages?.note?.copy(
            title = currentTitle,
            date = date,
            isInfinite = isCurrentNoteInfinite,
            updatedAt = System.currentTimeMillis()
        ) ?: Note(
            title = currentTitle,
            content = "",
            date = date,
            folder = if (currentFolderFilter == "All Notes" || currentFolderFilter == "Trash") "General" else currentFolderFilter,
            isInfinite = isCurrentNoteInfinite,
            updatedAt = System.currentTimeMillis()
        )
        return NoteWithPages(baseNote, currentPages.toList())
    }

    fun exportCurrentNoteAsPdf(
        context: android.content.Context,
        uri: android.net.Uri,
        onComplete: (Boolean, String) -> Unit
    ) {
        val snapshot = buildCurrentNoteSnapshot()
        viewModelScope.launch {
            isSaving = true
            try {
                com.midknight.pixelnotes.domain.PdfExporter(context).exportToPdf(listOf(snapshot), uri)
                onComplete(true, "PDF exported successfully")
            } catch (e: Exception) {
                onComplete(false, e.message ?: "PDF export failed")
            } finally {
                isSaving = false
            }
        }
    }

    fun shareCurrentNoteAsPdf(
        context: android.content.Context,
        onReady: (android.content.Intent?) -> Unit
    ) {
        val snapshot = buildCurrentNoteSnapshot()
        viewModelScope.launch {
            isSaving = true
            try {
                val safeTitle = com.midknight.pixelnotes.domain.ZipSecurity.sanitizeFileName(snapshot.note.title, "note")
                val file = com.midknight.pixelnotes.domain.PdfExporter(context).exportToSharedFile(listOf(snapshot), "$safeTitle.pdf")
                val intent = file?.let {
                    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
                    android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                onReady(intent)
            } catch (_: Exception) {
                onReady(null)
            } finally {
                isSaving = false
            }
        }
    }

    fun exportCurrentNoteAsPxNote(
        context: android.content.Context,
        uri: android.net.Uri,
        onComplete: (Boolean, String) -> Unit
    ) {
        val snapshot = buildCurrentNoteSnapshot()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { isSaving = true }
            try {
                val exported = com.midknight.pixelnotes.domain.SingleNotePackage(context).exportNote(snapshot)
                if (exported != null) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        java.io.FileInputStream(exported).use { input ->
                            input.copyTo(output)
                        }
                    }
                    exported.delete()
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onComplete(true, "Exported .pxnote package")
                    }
                } else {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onComplete(false, "Failed to create .pxnote package")
                    }
                }
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(false, e.message ?: "Failed to export .pxnote")
                }
            } finally {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { isSaving = false }
            }
        }
    }

    fun shareCurrentNoteAsPxNote(
        context: android.content.Context,
        onReady: (android.content.Intent?) -> Unit
    ) {
        val snapshot = buildCurrentNoteSnapshot()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { isSaving = true }
            try {
                val exported = com.midknight.pixelnotes.domain.SingleNotePackage(context).exportNote(snapshot)
                val intent = exported?.let {
                    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
                    android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/octet-stream"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onReady(intent)
                }
            } catch (_: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onReady(null)
                }
            } finally {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { isSaving = false }
            }
        }
    }

    override fun onCleared() {
        liveSyncJob?.cancel()
        realtimeSync.stopListening()
        cancelRecording()
        stopAudio()
        super.onCleared()
    }
}

class NotesViewModelFactory(private val dao: NoteDao, private val context: android.content.Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NotesViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return NotesViewModel(dao, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}