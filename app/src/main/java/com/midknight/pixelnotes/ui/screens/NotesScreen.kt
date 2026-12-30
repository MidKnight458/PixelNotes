package com.midknight.pixelnotes.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllOut
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.domain.countNotesInFolder
import com.midknight.pixelnotes.domain.filterDisplayedNotes
import com.midknight.pixelnotes.domain.folderBadgeLabelForAllNotes
import com.midknight.pixelnotes.features.appearance.NotesViewMode
import com.midknight.pixelnotes.features.sync.DriveMediaStatus
import com.midknight.pixelnotes.features.sync.RealtimeSyncStatus
import com.midknight.pixelnotes.features.sync.RealtimeSyncUiState
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.features.updates.ui.AppUpdateBanner
import com.midknight.pixelnotes.ui.components.ApplyDialogWindowBlur
import com.midknight.pixelnotes.ui.components.ExpressiveButton
import com.midknight.pixelnotes.ui.components.ExpressiveDropdownMenu
import com.midknight.pixelnotes.ui.components.ExpressiveFAB
import com.midknight.pixelnotes.ui.components.ExpressiveIconButton
import com.midknight.pixelnotes.ui.components.ExpressiveMenuItem
import com.midknight.pixelnotes.ui.components.ExpressiveMenuSectionHeader
import com.midknight.pixelnotes.ui.components.FolderCard
import com.midknight.pixelnotes.ui.components.FrostedGlassSurface
import com.midknight.pixelnotes.ui.components.GlassSurfaceTone
import com.midknight.pixelnotes.ui.components.NoteCard
import com.midknight.pixelnotes.ui.components.SupporterAvatar
import com.midknight.pixelnotes.ui.theme.PixelNotesMotion
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    notes: List<NoteWithPages>,
    folders: List<FolderEntity>,
    currentFolder: String,
    selectedNotes: List<NoteWithPages>,
    userEmail: String?,
    userName: String?,
    userPhotoUri: String?,
    onNoteClick: (NoteWithPages) -> Unit,
    onNoteLongClick: (NoteWithPages) -> Unit,
    onCreateNewNote: (Boolean) -> Unit,
    onFolderSelected: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onMenuClick: () -> Unit,
    onClearSelection: () -> Unit,
    onActionMove: () -> Unit,
    onActionExport: () -> Unit,
    onActionShare: () -> Unit,
    onActionDelete: () -> Unit,
    onActionRestore: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onLocalBackup: () -> Unit,
    onLocalRestore: () -> Unit,
    onExportPxNote: (NoteWithPages) -> Unit,
    onImportPxNote: () -> Unit,
    onImportPdf: () -> Unit,
    updateState: AppUpdateState = AppUpdateState(),
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onRefreshUpdates: () -> Unit = {},
    showNavigationMenuButton: Boolean = true,
    showSupporterBadge: Boolean = false,
    viewMode: NotesViewMode = NotesViewMode.GRID,
    onViewModeChange: (NotesViewMode) -> Unit = {},
    syncState: RealtimeSyncUiState = RealtimeSyncUiState(),
    onAuthorizeDriveMedia: () -> Unit = {},
    viewModel: NotesViewModel
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var searchQuery by remember { mutableStateOf("") }
    var folderToDelete by remember { mutableStateOf<FolderEntity?>(null) }
    var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
    var newFolderName by remember { mutableStateOf("") }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderNameInput by remember { mutableStateOf("") }
    var unfiledOnly by rememberSaveable { mutableStateOf(false) }
    val listHazeState = rememberHazeState()
    val pullRefreshState = rememberPullToRefreshState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val folderBounds = remember { mutableStateMapOf<String, Rect>() }
    val noteBounds = remember { mutableStateMapOf<Int, Rect>() }
    val gridState = rememberLazyGridState()
    var containerPositionInWindow by remember { mutableStateOf(Offset.Zero) }

    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var initialSelectionNotes by remember { mutableStateOf(setOf<Int>()) }
    var initialSelectionFolders by remember { mutableStateOf(setOf<String>()) }
    var lastGestureTime by remember { mutableLongStateOf(0L) }
    var isGestureActive by remember { mutableStateOf(false) }
    var isGuardActive by remember { mutableStateOf(false) }

    LaunchedEffect(lastGestureTime) {
        if (lastGestureTime > 0) {
            isGuardActive = true
            delay(800)
            isGuardActive = false
        }
    }

    var dragScrollDirection by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dragScrollDirection) {
        if (dragScrollDirection != 0f) {
            while (true) {
                gridState.scrollBy(dragScrollDirection)
                delay(16)
            }
        }
    }

    if (folderToDelete != null) {
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("Delete Folder") },
            text = { Text("Delete '${folderToDelete?.name}' and move its notes to Trash?") },
            confirmButton = {
                ExpressiveButton(
                    text = "Delete",
                    onClick = {
                        folderToDelete?.let { onDeleteFolder(it.path) }
                        folderToDelete = null
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); folderToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (folderToRename != null) {
        AlertDialog(
            onDismissRequest = { folderToRename = null },
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Save",
                    onClick = {
                        haptic.click()
                        folderToRename?.let { onRenameFolder(it.path, newFolderName.trim()) }
                        folderToRename = null
                    },
                    enabled = newFolderName.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); folderToRename = null }) { Text("Cancel") }
            }
        )
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderNameInput,
                    onValueChange = { newFolderNameInput = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Create",
                    onClick = {
                        if (newFolderNameInput.isNotBlank()) {
                            val parent = if (currentFolder == "All Notes" || currentFolder == "Trash") null else currentFolder
                            viewModel.createFolder(newFolderNameInput.trim(), parent)
                        }
                        showNewFolderDialog = false
                        newFolderNameInput = ""
                    },
                    enabled = newFolderNameInput.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    haptic.click()
                    showNewFolderDialog = false
                    newFolderNameInput = ""
                }) { Text("Cancel") }
            }
        )
    }

    if (viewModel.showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showEmptyTrashDialog = false },
            title = { Text("Empty Trash") },
            text = { Text("Permanently delete all notes in the trash? This cannot be undone.") },
            confirmButton = {
                ExpressiveButton(
                    text = "Empty Trash",
                    onClick = {
                        haptic.heavyClick()
                        viewModel.emptyTrash()
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); viewModel.showEmptyTrashDialog = false }) { Text("Cancel") }
            }
        )
    }

    val displayedFolders = if (currentFolder != "Trash" && searchQuery.isBlank()) {
        folders.filter { it.parentPath == (if (currentFolder == "All Notes") null else currentFolder) }
    } else {
        emptyList()
    }

    val effectiveUnfiledOnly = unfiledOnly && currentFolder == "All Notes" && displayedFolders.isNotEmpty()
    val displayedNotes = filterDisplayedNotes(
        notes = notes,
        currentFolder = currentFolder,
        searchQuery = searchQuery,
        unfiledOnlyInAllNotes = effectiveUnfiledOnly
    )

    LaunchedEffect(displayedNotes, displayedFolders) {
        noteBounds.clear()
        folderBounds.clear()
    }

    val hasSelection = selectedNotes.isNotEmpty() || viewModel.selectedFolders.isNotEmpty()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (currentFolder == "Trash" && displayedNotes.isNotEmpty()) {
                ExpressiveFAB(
                    icon = Icons.Rounded.DeleteSweep,
                    tooltip = "Empty Trash",
                    onClick = { viewModel.showEmptyTrashDialog = true },
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            } else if (!hasSelection) {
                Column(horizontalAlignment = Alignment.End) {
                    AnimatedVisibility(
                        visible = viewModel.showFabMenu,
                        enter = fadeIn() + scaleIn(
                            initialScale = 0.88f,
                            transformOrigin = TransformOrigin(1f, 1f),
                            animationSpec = PixelNotesMotion.defaultSpatialFloat()
                        ) + slideInVertically { it / 4 },
                        exit = fadeOut() + scaleOut(
                            targetScale = 0.88f,
                            transformOrigin = TransformOrigin(1f, 1f)
                        ) + slideOutVertically { it / 4 }
                    ) {
                        Column(
                            modifier = Modifier.padding(bottom = 12.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FabMenuPill(
                                icon = Icons.Rounded.CreateNewFolder,
                                label = "New Folder",
                                hazeState = listHazeState,
                                onClick = {
                                    viewModel.showFabMenu = false
                                    showNewFolderDialog = true
                                }
                            )
                            FabMenuPill(
                                icon = Icons.Rounded.FileOpen,
                                label = "Import .pxnote",
                                hazeState = listHazeState,
                                onClick = {
                                    viewModel.showFabMenu = false
                                    onImportPxNote()
                                }
                            )
                            FabMenuPill(
                                icon = Icons.Rounded.PictureAsPdf,
                                label = "Import PDF",
                                hazeState = listHazeState,
                                onClick = {
                                    viewModel.showFabMenu = false
                                    onImportPdf()
                                }
                            )
                            FabMenuPill(
                                icon = Icons.Rounded.AllOut,
                                label = "Infinite Canvas",
                                hazeState = listHazeState,
                                onClick = {
                                    viewModel.showFabMenu = false
                                    onCreateNewNote(true)
                                },
                                emphasized = true
                            )
                            FabMenuPill(
                                icon = Icons.Rounded.Description,
                                label = "A4 Note",
                                hazeState = listHazeState,
                                onClick = {
                                    viewModel.showFabMenu = false
                                    onCreateNewNote(false)
                                },
                                emphasized = true
                            )
                        }
                    }
                    ExpressiveFAB(
                        icon = if (viewModel.showFabMenu) Icons.Rounded.Close else Icons.Rounded.Add,
                        tooltip = if (viewModel.showFabMenu) "Close menu" else "Create or import",
                        onClick = { viewModel.showFabMenu = !viewModel.showFabMenu },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = paddingValues.calculateBottomPadding())
        ) {
            val fullHeight = constraints.maxHeight.toFloat()

            if (viewModel.showFabMenu) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.2f))
                        .pointerInput(Unit) {
                            detectTapGestures { viewModel.showFabMenu = false }
                        }
                        .zIndex(10f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = listHazeState)
                    .onGloballyPositioned { containerPositionInWindow = it.positionInWindow() }
                    .pointerInput(displayedNotes, displayedFolders) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                isGestureActive = true
                                val windowOffset = offset + containerPositionInWindow
                                val noteFound = noteBounds.entries.find { it.value.contains(windowOffset) }
                                val folderFound = folderBounds.entries.find { it.value.contains(windowOffset) }

                                if (noteFound != null) {
                                    val noteWP = displayedNotes.find { it.note.id == noteFound.key }
                                    if (noteWP != null) {
                                        dragStartIndex = displayedFolders.size + displayedNotes.indexOf(noteWP)
                                        if (!selectedNotes.any { it.note.id == noteWP.note.id }) {
                                            haptic.selection()
                                            onNoteLongClick(noteWP)
                                        }
                                    }
                                } else if (folderFound != null) {
                                    val folder = displayedFolders.find { it.path == folderFound.key }
                                    if (folder != null) {
                                        dragStartIndex = displayedFolders.indexOf(folder)
                                        if (!viewModel.selectedFolders.any { it.path == folder.path }) {
                                            haptic.selection()
                                            viewModel.toggleFolderSelection(folder)
                                        }
                                    }
                                }

                                initialSelectionNotes = selectedNotes.map { it.note.id }.toSet()
                                initialSelectionFolders = viewModel.selectedFolders.map { it.path }.toSet()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val currentPos = change.position
                                val windowPos = currentPos + containerPositionInWindow

                                val scrollThreshold = 150f
                                dragScrollDirection = if (currentPos.y < scrollThreshold) {
                                    -15f * (1f - (currentPos.y / scrollThreshold))
                                } else if (currentPos.y > fullHeight - scrollThreshold) {
                                    15f * (1f - ((fullHeight - currentPos.y) / scrollThreshold))
                                } else {
                                    0f
                                }

                                val noteFound = noteBounds.entries.find { it.value.contains(windowPos) }
                                val folderFound = folderBounds.entries.find { it.value.contains(windowPos) }

                                val dragCurrentIndex = if (noteFound != null) {
                                    val noteWP = displayedNotes.find { it.note.id == noteFound.key }
                                    if (noteWP != null) displayedFolders.size + displayedNotes.indexOf(noteWP) else -1
                                } else if (folderFound != null) {
                                    val folder = displayedFolders.find { it.path == folderFound.key }
                                    if (folder != null) displayedFolders.indexOf(folder) else -1
                                } else -1

                                if (dragStartIndex != -1 && dragCurrentIndex != -1) {
                                    val start = minOf(dragStartIndex, dragCurrentIndex)
                                    val end = maxOf(dragStartIndex, dragCurrentIndex)

                                    displayedFolders.forEachIndexed { index, folder ->
                                        val inRange = index in start..end
                                        val isSelected = viewModel.selectedFolders.any { it.path == folder.path }
                                        if (inRange && !isSelected) {
                                            haptic.tick()
                                            viewModel.toggleFolderSelection(folder)
                                        } else if (!inRange && isSelected && !initialSelectionFolders.contains(folder.path)) {
                                            haptic.tick()
                                            viewModel.toggleFolderSelection(folder)
                                        }
                                    }
                                    displayedNotes.forEachIndexed { index, noteWP ->
                                        val globalIndex = displayedFolders.size + index
                                        val inRange = globalIndex in start..end
                                        val isSelected = selectedNotes.any { it.note.id == noteWP.note.id }
                                        if (inRange && !isSelected) {
                                            haptic.tick()
                                            onNoteLongClick(noteWP)
                                        } else if (!inRange && isSelected && !initialSelectionNotes.contains(noteWP.note.id)) {
                                            haptic.tick()
                                            onNoteLongClick(noteWP)
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                dragStartIndex = -1
                                dragScrollDirection = 0f
                                lastGestureTime = System.currentTimeMillis()
                                isGestureActive = false
                            },
                            onDragCancel = {
                                dragStartIndex = -1
                                dragScrollDirection = 0f
                                lastGestureTime = System.currentTimeMillis()
                                isGestureActive = false
                            }
                        )
                    }
            ) {
                PullToRefreshBox(
                    isRefreshing = updateState.isChecking,
                    state = pullRefreshState,
                    onRefresh = {
                        onRefreshUpdates()
                        viewModel.triggerRealtimeSyncNow()
                    },
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullRefreshState,
                            isRefreshing = updateState.isChecking,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 82.dp)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    val showCompleteEmptyState = displayedFolders.isEmpty() && displayedNotes.isEmpty() && !effectiveUnfiledOnly
                    if (showCompleteEmptyState) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .padding(top = 82.dp)
                        ) {
                            AppUpdateBanner(
                                state = updateState,
                                onOpenDialog = onOpenUpdateDialog,
                                onDismiss = onDismissUpdateBanner
                            )
                            NotesHeaderRow(
                                currentFolder = currentFolder,
                                displayedFoldersCount = displayedFolders.size,
                                displayedNotesCount = displayedNotes.size,
                                viewMode = viewMode,
                                onFolderSelected = onFolderSelected,
                                onViewModeChange = onViewModeChange,
                                haptic = haptic
                            )
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(MaterialTheme.shapes.large)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (currentFolder == "Trash") {
                                                Icons.Rounded.DeleteSweep
                                            } else if (searchQuery.isNotBlank()) {
                                                Icons.Rounded.Search
                                            } else {
                                                Icons.Rounded.FolderOpen
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = when {
                                            searchQuery.isNotBlank() -> "No matching notes"
                                            currentFolder == "Trash" -> "Trash is empty"
                                            else -> "Nothing here yet"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = when {
                                            searchQuery.isNotBlank() -> "Try a different keyword or clear the search filter."
                                            currentFolder == "Trash" -> "Deleted notes appear here so you can restore them."
                                            else -> "Create an A4 notebook, open an infinite canvas, or import a PDF."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    if (searchQuery.isBlank() && currentFolder != "Trash") {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        ExpressiveButton(
                                            text = "Create Note",
                                            onClick = { onCreateNewNote(false) }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        AnimatedContent(
                            targetState = currentFolder to searchQuery,
                            transitionSpec = {
                                val isSearchChange = targetState.second != initialState.second
                                if (isSearchChange) {
                                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                                } else {
                                    (slideInHorizontally(animationSpec = tween(300)) { width -> width / 3 } + fadeIn())
                                        .togetherWith(slideOutHorizontally(animationSpec = tween(300)) { width -> -width / 4 } + fadeOut())
                                }
                            },
                            label = "GridTransition",
                            modifier = Modifier.fillMaxSize()
                        ) { (targetFolder, targetQuery) ->
                            val targetFolders = if (targetFolder != "Trash" && targetQuery.isBlank()) {
                                folders.filter { it.parentPath == (if (targetFolder == "All Notes") null else targetFolder) }
                            } else {
                                emptyList()
                            }
                            val targetUnfiledOnly = unfiledOnly && targetFolder == "All Notes" && targetFolders.isNotEmpty()
                            val targetNotes = filterDisplayedNotes(
                                notes = notes,
                                currentFolder = targetFolder,
                                searchQuery = targetQuery,
                                unfiledOnlyInAllNotes = targetUnfiledOnly
                            )
                            val gridColumns = when (viewMode) {
                                NotesViewMode.GRID -> GridCells.Adaptive(minSize = 175.dp)
                                NotesViewMode.COMPACT_GRID -> GridCells.Adaptive(minSize = 112.dp)
                                NotesViewMode.LIST -> GridCells.Fixed(1)
                                NotesViewMode.COMPACT_LIST -> GridCells.Fixed(1)
                            }
                            val gridSpacing = when (viewMode) {
                                NotesViewMode.GRID -> 14.dp
                                NotesViewMode.COMPACT_GRID -> 10.dp
                                NotesViewMode.LIST -> 10.dp
                                NotesViewMode.COMPACT_LIST -> 6.dp
                            }
                            LazyVerticalGrid(
                                state = gridState,
                                columns = gridColumns,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = statusBarTop + 82.dp,
                                    bottom = 96.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                                verticalArrangement = Arrangement.spacedBy(gridSpacing)
                            ) {
                                if (updateState.hasUpdate && !updateState.dismissedBanner) {
                                    item(key = "update_banner", span = { GridItemSpan(maxLineSpan) }) {
                                        AppUpdateBanner(
                                            state = updateState,
                                            onOpenDialog = onOpenUpdateDialog,
                                            onDismiss = onDismissUpdateBanner
                                        )
                                    }
                                }
                                item(key = "screen_header", span = { GridItemSpan(maxLineSpan) }) {
                                    NotesHeaderRow(
                                        currentFolder = targetFolder,
                                        displayedFoldersCount = targetFolders.size,
                                        displayedNotesCount = targetNotes.size,
                                        viewMode = viewMode,
                                        onFolderSelected = onFolderSelected,
                                        onViewModeChange = onViewModeChange,
                                        haptic = haptic,
                                        horizontalPadding = 4.dp
                                    )
                                }
                                if (targetFolders.isNotEmpty()) {
                                    item(key = "section_folders", span = { GridItemSpan(maxLineSpan) }) {
                                        NotesSectionHeader(
                                            title = if (targetFolder == "All Notes") "Folders" else "Subfolders",
                                            count = targetFolders.size
                                        )
                                    }
                                    items(targetFolders, key = { "folder_${it.path}" }) { folderItem ->
                                        FolderCard(
                                            folder = folderItem,
                                            isSelected = viewModel.selectedFolders.any { it.path == folderItem.path },
                                            onClick = {
                                                if (viewModel.selectedFolders.isNotEmpty() || selectedNotes.isNotEmpty()) {
                                                    haptic.click()
                                                    viewModel.toggleFolderSelection(folderItem)
                                                } else {
                                                    searchQuery = ""
                                                    onFolderSelected(folderItem.path)
                                                }
                                            },
                                            onLongClick = {},
                                            onPositioned = { rect -> folderBounds[folderItem.path] = rect },
                                            enabled = !isGestureActive && !isGuardActive,
                                            viewMode = viewMode,
                                            noteCount = countNotesInFolder(notes, folderItem.path)
                                        )
                                    }
                                }
                                if (targetNotes.isNotEmpty() || targetUnfiledOnly) {
                                    item(key = "section_notes", span = { GridItemSpan(maxLineSpan) }) {
                                        NotesSectionHeader(
                                            title = if (targetUnfiledOnly) "Unfiled notes" else "Notes",
                                            count = targetNotes.size,
                                            modifier = Modifier.padding(top = if (targetFolders.isNotEmpty()) 10.dp else 0.dp),
                                            trailingContent = if (targetFolder == "All Notes" && targetFolders.isNotEmpty()) {
                                                {
                                                    FilterChip(
                                                        selected = unfiledOnly,
                                                        onClick = {
                                                            haptic.click()
                                                            unfiledOnly = !unfiledOnly
                                                        },
                                                        label = { Text("Unfiled only") }
                                                    )
                                                }
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                }
                                if (targetNotes.isEmpty() && targetUnfiledOnly) {
                                    item(key = "all_organized_card", span = { GridItemSpan(maxLineSpan) }) {
                                        Surface(
                                            shape = MaterialTheme.shapes.large,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "All notes are organized in folders",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                TextButton(
                                                    onClick = {
                                                        haptic.click()
                                                        unfiledOnly = false
                                                    }
                                                ) {
                                                    Text("Show all notes")
                                                }
                                            }
                                        }
                                    }
                                }
                                items(targetNotes, key = { "note_${it.note.id}" }) { noteWP ->
                                    val isSelected = selectedNotes.any { it.note.id == noteWP.note.id }
                                    NoteCard(
                                        noteWithPages = noteWP,
                                        isSelected = isSelected,
                                        onClick = {
                                            haptic.click()
                                            if (selectedNotes.isNotEmpty() || viewModel.selectedFolders.isNotEmpty() || targetFolder == "Trash") {
                                                onNoteLongClick(noteWP)
                                            } else {
                                                onNoteClick(noteWP)
                                            }
                                        },
                                        onLongClick = {},
                                        onPositioned = { rect -> noteBounds[noteWP.note.id] = rect },
                                        enabled = !isGestureActive && !isGuardActive,
                                        viewMode = viewMode,
                                        folderBadge = folderBadgeLabelForAllNotes(noteWP.note.folder, targetFolder)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .zIndex(8f)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                AnimatedVisibility(
                    visible = !hasSelection,
                    enter = fadeIn(PixelNotesMotion.fastEffectsFloat()),
                    exit = fadeOut(PixelNotesMotion.fastEffectsFloat())
                ) {
                    FrostedGlassSurface(
                        hazeState = listHazeState,
                        shape = CircleShape,
                        tone = GlassSurfaceTone.STANDARD,
                        blurRadius = 22.dp,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showNavigationMenuButton) {
                                ExpressiveIconButton(
                                    icon = Icons.Rounded.Menu,
                                    contentDescription = "Open navigation menu",
                                    tooltip = "Menu",
                                    onClick = onMenuClick
                                )
                            } else {
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            TextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = if (currentFolder == "All Notes" || currentFolder == "Trash") {
                                            "Search notes..."
                                        } else {
                                            "Search in ${currentFolder.substringAfterLast("/")}"
                                        },
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { haptic.click(); searchQuery = "" }) {
                                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true
                            )

                            SupporterAvatar(
                                photoUri = userPhotoUri,
                                showSupporterRing = showSupporterBadge,
                                size = 40.dp,
                                contentDescription = "Account and Sync",
                                gapColor = Color.Transparent,
                                onClick = { haptic.click(); showProfileDialog = true }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = hasSelection,
                    enter = fadeIn(PixelNotesMotion.fastEffectsFloat()),
                    exit = fadeOut(PixelNotesMotion.fastEffectsFloat())
                ) {
                    FrostedGlassSurface(
                        hazeState = listHazeState,
                        shape = CircleShape,
                        tone = GlassSurfaceTone.PRIMARY_TINT,
                        blurRadius = 22.dp,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExpressiveIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Clear Selection",
                                tooltip = "Clear Selection",
                                onClick = onClearSelection,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            val totalSelected = selectedNotes.size + viewModel.selectedFolders.size
                            Text(
                                text = "$totalSelected selected",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(start = 8.dp).weight(1f)
                            )
                            if (currentFolder == "Trash") {
                                ExpressiveIconButton(
                                    icon = Icons.Rounded.Restore,
                                    contentDescription = "Restore",
                                    tooltip = "Restore",
                                    onClick = onActionRestore,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                ExpressiveIconButton(
                                    icon = Icons.Rounded.DeleteForever,
                                    contentDescription = "Delete Permanently",
                                    tooltip = "Delete Permanently",
                                    onClick = onActionDelete,
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            } else {
                                if (selectedNotes.size == 1 && viewModel.selectedFolders.isEmpty()) {
                                    ExpressiveIconButton(
                                        icon = Icons.Rounded.FileUpload,
                                        contentDescription = "Export .pxnote",
                                        tooltip = "Export .pxnote",
                                        onClick = { onExportPxNote(selectedNotes.first()) },
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                if (viewModel.selectedFolders.isEmpty()) {
                                    ExpressiveIconButton(
                                        icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                                        contentDescription = "Move",
                                        tooltip = "Move",
                                        onClick = onActionMove,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    ExpressiveIconButton(
                                        icon = Icons.Rounded.PictureAsPdf,
                                        contentDescription = "Merge PDF",
                                        tooltip = "Merge PDF",
                                        onClick = onActionExport,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    ExpressiveIconButton(
                                        icon = Icons.Rounded.Share,
                                        contentDescription = "Share",
                                        tooltip = "Share",
                                        onClick = onActionShare,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                ExpressiveIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = "Move to Trash",
                                    tooltip = "Trash",
                                    onClick = onActionDelete,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        ProfileDialog(
            userEmail = userEmail,
            userName = userName,
            userPhotoUri = userPhotoUri,
            isSyncing = viewModel.isSyncing,
            syncState = syncState,
            onDismiss = { showProfileDialog = false },
            onSignOut = {
                onSignOutClick()
                showProfileDialog = false
            },
            onSignIn = {
                onSignInClick()
                showProfileDialog = false
            },
            onSyncNow = {
                onRefreshUpdates()
                viewModel.triggerRealtimeSyncNow()
            },
            onAuthorizeDriveMedia = {
                showProfileDialog = false
                onAuthorizeDriveMedia()
            },
            onPurge = { viewModel.purgeCloudData(context) },
            onLocalBackup = onLocalBackup,
            onLocalRestore = onLocalRestore,
            showSupporterBadge = showSupporterBadge
        )
    }
}

@Composable
fun NotesViewModeButton(
    currentMode: NotesViewMode,
    onModeSelected: (NotesViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var expanded by remember { mutableStateOf(false) }
    val currentIcon = when (currentMode) {
        NotesViewMode.GRID -> Icons.Rounded.GridView
        NotesViewMode.COMPACT_GRID -> Icons.Rounded.Apps
        NotesViewMode.LIST -> Icons.Rounded.ViewAgenda
        NotesViewMode.COMPACT_LIST -> Icons.Rounded.ViewHeadline
    }

    Box(modifier = modifier) {
        ExpressiveIconButton(
            icon = currentIcon,
            contentDescription = "Change view (${currentMode.label})",
            tooltip = "View: ${currentMode.label}",
            onClick = { expanded = true },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            size = 40.dp
        )
        ExpressiveDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            ExpressiveMenuSectionHeader(title = "Layout")
            NotesViewMode.entries.forEach { mode ->
                val icon = when (mode) {
                    NotesViewMode.GRID -> Icons.Rounded.GridView
                    NotesViewMode.COMPACT_GRID -> Icons.Rounded.Apps
                    NotesViewMode.LIST -> Icons.Rounded.ViewAgenda
                    NotesViewMode.COMPACT_LIST -> Icons.Rounded.ViewHeadline
                }
                val isSelected = mode == currentMode
                ExpressiveMenuItem(
                    text = mode.label,
                    leadingIcon = icon,
                    trailingIcon = if (isSelected) Icons.Rounded.Check else null,
                    selected = isSelected,
                    onClick = {
                        expanded = false
                        onModeSelected(mode)
                    }
                )
            }
        }
    }
}

@Composable
private fun NotesHeaderRow(
    currentFolder: String,
    displayedFoldersCount: Int,
    displayedNotesCount: Int,
    viewMode: NotesViewMode,
    onFolderSelected: (String) -> Unit,
    onViewModeChange: (NotesViewMode) -> Unit,
    haptic: HapticManager,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (currentFolder == "All Notes" || currentFolder == "Trash") {
                    currentFolder
                } else {
                    currentFolder.substringAfterLast("/")
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            val countSummary = buildString {
                if (displayedFoldersCount > 0) {
                    append("$displayedFoldersCount folder${if (displayedFoldersCount == 1) "" else "s"}")
                    append(" · ")
                }
                append("$displayedNotesCount note${if (displayedNotesCount == 1) "" else "s"}")
            }
            Text(
                text = countSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (currentFolder != "All Notes") {
                AssistChip(
                    onClick = {
                        haptic.click()
                        val parent = when {
                            currentFolder == "Trash" -> "All Notes"
                            currentFolder.contains("/") -> currentFolder.substringBeforeLast("/")
                            else -> "All Notes"
                        }
                        onFolderSelected(parent)
                    },
                    label = {
                        Text(if (currentFolder == "Trash") "All Notes" else "Back")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
            NotesViewModeButton(
                currentMode = viewMode,
                onModeSelected = { mode ->
                    haptic.click()
                    onViewModeChange(mode)
                }
            )
        }
    }
}

@Composable
private fun NotesSectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        trailingContent?.invoke()
    }
}

@Composable
private fun FabMenuPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    emphasized: Boolean = false,
    hazeState: HazeState? = null
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    FrostedGlassSurface(
        onClick = {
            haptic.click()
            onClick()
        },
        hazeState = hazeState,
        shape = MaterialTheme.shapes.large,
        tone = if (emphasized) GlassSurfaceTone.SECONDARY_TINT else GlassSurfaceTone.STANDARD,
        blurRadius = 20.dp,
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun ProfileDialog(
    userEmail: String?,
    userName: String?,
    userPhotoUri: String?,
    isSyncing: Boolean,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit,
    onSignIn: () -> Unit,
    onPurge: () -> Unit,
    onLocalBackup: () -> Unit,
    onLocalRestore: () -> Unit,
    showSupporterBadge: Boolean = false,
    syncState: RealtimeSyncUiState = RealtimeSyncUiState(),
    onSyncNow: () -> Unit = {},
    onAuthorizeDriveMedia: () -> Unit = {}
) {
    var showPurgeConfirm by remember { mutableStateOf(false) }

    if (showPurgeConfirm) {
        AlertDialog(
            onDismissRequest = { showPurgeConfirm = false },
            title = { Text("Delete Cloud Data") },
            text = { Text("Permanently delete all synced notes from Firebase and hidden media from Google Drive? This cannot be undone.") },
            confirmButton = {
                ExpressiveButton(
                    text = "Delete Everything",
                    onClick = {
                        onPurge()
                        showPurgeConfirm = false
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { showPurgeConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        ApplyDialogWindowBlur()
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = userEmail ?: "Local workspace",
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 40.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExpressiveIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                SupporterAvatar(
                    photoUri = userPhotoUri,
                    showSupporterRing = showSupporterBadge,
                    size = 76.dp,
                    contentDescription = null,
                    gapColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (userName != null) "Hi, $userName" else "Pixel Notes",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column {
                        if (userEmail == null) {
                            ProfileDialogRow(
                                icon = Icons.Rounded.GroupAdd,
                                text = "Sign in with Google",
                                onClick = onSignIn
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            ProfileDialogRow(
                                icon = Icons.Rounded.FileUpload,
                                text = "Create Local Backup (.zip)",
                                onClick = onLocalBackup
                            )
                            ProfileDialogRow(
                                icon = Icons.Rounded.FileDownload,
                                text = "Restore Local Backup (.zip)",
                                onClick = onLocalRestore
                            )
                        } else {
                            val syncText = if (syncState.queuedOperations > 0 && syncState.status != RealtimeSyncStatus.SYNCING) {
                                "${syncState.queuedOperations} pending · background sync queued"
                            } else {
                                when (syncState.status) {
                                    RealtimeSyncStatus.SYNCED -> "Firebase synced · Tap to sync now"
                                    RealtimeSyncStatus.SYNCING -> "Syncing with Firebase..."
                                    RealtimeSyncStatus.CONNECTING -> "Connecting to Firebase..."
                                    RealtimeSyncStatus.ERROR -> "Sync error · Tap to retry"
                                    RealtimeSyncStatus.OFFLINE_LOCAL -> "Offline · queued locally"
                                }
                            }
                            ProfileDialogRow(
                                icon = Icons.Rounded.Backup,
                                text = syncText,
                                onClick = onSyncNow
                            )
                            if (syncState.driveMediaStatus == DriveMediaStatus.NEEDS_CONSENT) {
                                ProfileDialogRow(
                                    icon = Icons.Rounded.CloudDownload,
                                    text = "Authorize hidden Drive media",
                                    onClick = onAuthorizeDriveMedia
                                )
                            } else {
                                Text(
                                    text = "Media stored privately in Google Drive",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            ProfileDialogRow(
                                icon = Icons.Rounded.FileUpload,
                                text = "Create Local Backup (.zip)",
                                onClick = onLocalBackup
                            )
                            ProfileDialogRow(
                                icon = Icons.Rounded.FileDownload,
                                text = "Restore Local Backup (.zip)",
                                onClick = onLocalRestore
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            ProfileDialogRow(
                                icon = Icons.Rounded.DeleteForever,
                                text = "Delete Cloud Data",
                                onClick = { showPurgeConfirm = true },
                                destructive = true
                            )
                            ProfileDialogRow(
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                text = "Sign out",
                                onClick = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileDialogRow(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptic.click()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}
