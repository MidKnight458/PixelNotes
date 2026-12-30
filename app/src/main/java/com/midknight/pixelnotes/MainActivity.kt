package com.midknight.pixelnotes

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.midknight.pixelnotes.data.NoteDatabase
import com.midknight.pixelnotes.domain.PdfExporter
import com.midknight.pixelnotes.features.appearance.AppAppearanceViewModel
import com.midknight.pixelnotes.features.appearance.AppAppearanceViewModelFactory
import com.midknight.pixelnotes.features.appearance.PAYPAL_SUPPORT_URL
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateViewModel
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateViewModelFactory
import com.midknight.pixelnotes.features.updates.ui.AppUpdateDialog
import com.midknight.pixelnotes.features.updates.ui.AppUpdateDialogGuard
import com.midknight.pixelnotes.ui.components.ExpressiveButton
import com.midknight.pixelnotes.ui.components.MorphingLoaderOverlay
import com.midknight.pixelnotes.ui.components.SideMenu
import com.midknight.pixelnotes.ui.screens.DrawingScreen
import com.midknight.pixelnotes.ui.screens.NotesScreen
import com.midknight.pixelnotes.ui.screens.SettingsScreen
import com.midknight.pixelnotes.ui.screens.SettingsSection
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModel
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModelFactory
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

class MainActivity : ComponentActivity() {
    private lateinit var notesViewModel: NotesViewModel
    private lateinit var appUpdateViewModel: AppUpdateViewModel
    private lateinit var appAppearanceViewModel: AppAppearanceViewModel

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val database = NoteDatabase.getDatabase(this)
        val dao = database.noteDao()
        notesViewModel = ViewModelProvider(this, NotesViewModelFactory(dao, applicationContext))[NotesViewModel::class.java]
        appUpdateViewModel = ViewModelProvider(this, AppUpdateViewModelFactory(applicationContext))[AppUpdateViewModel::class.java]
        appAppearanceViewModel = ViewModelProvider(this, AppAppearanceViewModelFactory(applicationContext))[AppAppearanceViewModel::class.java]

        handleIntent(intent)

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val isExpandedWidth = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
            val appearanceState by appAppearanceViewModel.state.collectAsState()

            PixelNotesTheme(appearanceState = appearanceState) {
                val viewModel: NotesViewModel = notesViewModel
                val updateState by appUpdateViewModel.state.collectAsState()
                val updateController = appUpdateViewModel.controller
                val lifecycleOwner = LocalLifecycleOwner.current
                val notes by viewModel.notes.collectAsState()
                val folders by viewModel.folders.collectAsState()
                val context = LocalContext.current
                val coroutineScope = rememberCoroutineScope()

                val syncState by viewModel.syncState.collectAsState()
                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val transitionState = remember { SeekableTransitionState(viewModel.currentScreen) }
                var showUpdateDialog by remember { mutableStateOf(false) }
                var updateDialogReadyPrompt by remember { mutableStateOf(false) }
                var currentSettingsSection by rememberSaveable { mutableStateOf(SettingsSection.HUB) }

                LaunchedEffect(isExpandedWidth) {
                    if (isExpandedWidth && drawerState.isOpen) {
                        drawerState.close()
                    }
                }

                LaunchedEffect(Unit) {
                    updateController.checkOnceSilently()
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            updateController.refreshInstallPermissionState()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(updateState.pendingInstallPromptTag) {
                    val tag = updateState.pendingInstallPromptTag ?: return@LaunchedEffect
                    if (!AppUpdateDialogGuard.isOpen) {
                        val consumed = updateController.consumeInstallPrompt()
                        if (consumed == tag) {
                            updateDialogReadyPrompt = true
                            showUpdateDialog = true
                        }
                    }
                }

                LaunchedEffect(viewModel.currentScreen) {
                    if (transitionState.currentState != viewModel.currentScreen ||
                        transitionState.targetState != viewModel.currentScreen
                    ) {
                        transitionState.animateTo(viewModel.currentScreen)
                    }
                }

                val pdfLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/pdf")
                ) { uri ->
                    uri?.let {
                        coroutineScope.launch {
                            val exporter = PdfExporter(context)
                            val hydratedNotes = viewModel.selectedNotes.map { note -> viewModel.hydrateNoteWithPages(note) }
                            exporter.exportToPdf(hydratedNotes, it)
                            viewModel.clearSelection()
                            Toast.makeText(context, "Exported merged PDF", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                val localBackupCreateLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/zip")
                ) { uri ->
                    uri?.let { viewModel.createLocalBackup(context, it) }
                }

                val localBackupPickLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    uri?.let { viewModel.restoreLocalBackup(context, it) }
                }

                val pxNoteExportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/octet-stream")
                ) { uri ->
                    uri?.let {
                        viewModel.selectedNotes.firstOrNull()?.let { note ->
                            viewModel.exportSingleNote(context, note, it)
                        }
                    }
                }

                val pxNoteImportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    uri?.let { viewModel.importSingleNote(context, it) }
                }

                val pdfImportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    uri?.let { viewModel.importPdfDocument(context, it) }
                }

                val backEnabled = viewModel.currentScreen != 0 ||
                    transitionState.currentState != 0 ||
                    transitionState.targetState != 0 ||
                    viewModel.currentFolderFilter != "All Notes" ||
                    viewModel.selectedNotes.isNotEmpty() ||
                    viewModel.selectedFolders.isNotEmpty() ||
                    viewModel.showFabMenu ||
                    drawerState.isOpen

                PredictiveBackHandler(enabled = backEnabled) { progressFlow ->
                    if (!isExpandedWidth && drawerState.isOpen) {
                        try {
                            progressFlow.collect { }
                            coroutineScope.launch { drawerState.close() }
                        } catch (_: CancellationException) {
                        }
                        return@PredictiveBackHandler
                    }
                    if (viewModel.showFabMenu) {
                        try {
                            progressFlow.collect { }
                            viewModel.showFabMenu = false
                        } catch (_: CancellationException) {
                        }
                        return@PredictiveBackHandler
                    }
                    if (viewModel.selectedNotes.isNotEmpty() || viewModel.selectedFolders.isNotEmpty()) {
                        try {
                            progressFlow.collect { }
                            viewModel.clearSelection()
                        } catch (_: CancellationException) {
                        }
                        return@PredictiveBackHandler
                    }

                    if (viewModel.currentScreen == 2 && currentSettingsSection != SettingsSection.HUB) {
                        try {
                            progressFlow.collect { }
                            currentSettingsSection = SettingsSection.HUB
                        } catch (_: CancellationException) {
                        }
                        return@PredictiveBackHandler
                    }

                    val targetScreen = if (viewModel.currentScreen != 0) 0 else null
                    try {
                        progressFlow.collect { backEvent ->
                            if (targetScreen != null) {
                                transitionState.seekTo(backEvent.progress, targetScreen)
                            }
                        }
                        viewModel.navigateBack()
                        val destination = viewModel.currentScreen
                        coroutineScope.launch {
                            transitionState.animateTo(destination)
                        }
                    } catch (_: CancellationException) {
                        val destination = viewModel.currentScreen
                        coroutineScope.launch {
                            transitionState.animateTo(destination)
                        }
                    }
                }

                if (viewModel.showDeleteDialog) {
                    val isTrash = viewModel.currentFolderFilter == "Trash"
                    val selectedNotesCount = viewModel.selectedNotes.size
                    val selectedFoldersCount = viewModel.selectedFolders.size
                    val title: String
                    val bodyText: String
                    val confirmText: String

                    if (isTrash) {
                        title = "Delete Permanently"
                        confirmText = "Delete"
                        val itemsText = buildString {
                            if (selectedNotesCount > 0) append("$selectedNotesCount note${if (selectedNotesCount > 1) "s" else ""}")
                            if (selectedNotesCount > 0 && selectedFoldersCount > 0) append(" and ")
                            if (selectedFoldersCount > 0) append("$selectedFoldersCount folder${if (selectedFoldersCount > 1) "s" else ""}")
                        }
                        bodyText = "These $itemsText will be deleted forever."
                    } else if (selectedFoldersCount > 0) {
                        title = "Delete Folders"
                        confirmText = "Delete"
                        if (selectedFoldersCount == 1 && selectedNotesCount == 0) {
                            val folderName = viewModel.selectedFolders.first().name
                            bodyText = "Delete '$folderName' and move its notes to Trash?"
                        } else {
                            val itemsText = buildString {
                                append("$selectedFoldersCount folder${if (selectedFoldersCount > 1) "s" else ""}")
                                if (selectedNotesCount > 0) append(" and $selectedNotesCount note${if (selectedNotesCount > 1) "s" else ""}")
                            }
                            bodyText = "Delete $itemsText and move their notes to Trash?"
                        }
                    } else {
                        title = "Move to Trash"
                        confirmText = "Move"
                        bodyText = "Move $selectedNotesCount note${if (selectedNotesCount > 1) "s" else ""} to the trash?"
                    }

                    AlertDialog(
                        onDismissRequest = { viewModel.showDeleteDialog = false },
                        title = { Text(title) },
                        text = { Text(bodyText) },
                        confirmButton = {
                            ExpressiveButton(
                                text = confirmText,
                                onClick = {
                                    if (isTrash) {
                                        viewModel.permanentlyDeleteSelected()
                                    } else {
                                        viewModel.selectedFolders.forEach { folder ->
                                            viewModel.deleteFolder(folder.path)
                                        }
                                        viewModel.moveToTrash()
                                    }
                                    viewModel.showDeleteDialog = false
                                },
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                                isSquareEdge = true
                            )
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.clickHaptic(); viewModel.showDeleteDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                if (viewModel.showMoveDialog) {
                    var expanded by remember { mutableStateOf(false) }
                    val availableFolders = folders.map { it.path }.ifEmpty { listOf("General") }
                    var selectedFolder by remember { mutableStateOf(availableFolders.first()) }
                    AlertDialog(
                        onDismissRequest = { viewModel.showMoveDialog = false },
                        title = { Text("Move Notes") },
                        text = {
                            Column {
                                Text("Select destination for ${viewModel.selectedNotes.size} note${if (viewModel.selectedNotes.size == 1) "" else "s"}:")
                                Box(modifier = Modifier.padding(top = 16.dp)) {
                                    ExposedDropdownMenuBox(
                                        expanded = expanded,
                                        onExpandedChange = { expanded = !expanded }
                                    ) {
                                        OutlinedTextField(
                                            value = selectedFolder,
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text("Folder") },
                                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true)
                                        )
                                        ExposedDropdownMenu(
                                            expanded = expanded,
                                            onDismissRequest = { expanded = false },
                                            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            availableFolders.forEach { folder ->
                                                DropdownMenuItem(
                                                    text = { Text(folder) },
                                                    onClick = {
                                                        viewModel.clickHaptic()
                                                        selectedFolder = folder
                                                        expanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            ExpressiveButton(
                                text = "Move",
                                onClick = {
                                    val count = viewModel.selectedNotes.size
                                    viewModel.moveSelectedNotes(selectedFolder)
                                    Toast.makeText(
                                        context,
                                        "Moved $count note${if (count == 1) "" else "s"} to ${selectedFolder.substringAfterLast("/")}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    viewModel.showMoveDialog = false
                                },
                                isSquareEdge = true
                            )
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.clickHaptic(); viewModel.showMoveDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                if (viewModel.showShareDialog) {
                    AlertDialog(
                        onDismissRequest = { viewModel.showShareDialog = false },
                        title = { Text("Share Notes") },
                        text = { Text("How would you like to share ${viewModel.selectedNotes.size} notes?") },
                        confirmButton = {
                            ExpressiveButton(
                                text = "Merge as 1 PDF",
                                onClick = {
                                    viewModel.showShareDialog = false
                                    coroutineScope.launch {
                                        val exporter = PdfExporter(context)
                                        val hydratedNotes = viewModel.selectedNotes.map { viewModel.hydrateNoteWithPages(it) }
                                        val file = exporter.exportToSharedFile(hydratedNotes, "PixelNotes_Merged.pdf")
                                        file?.let {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Merged Notes"))
                                        }
                                        viewModel.clearSelection()
                                    }
                                },
                                isSquareEdge = true
                            )
                        },
                        dismissButton = {
                            ExpressiveButton(
                                text = "Separate PDFs",
                                onClick = {
                                    viewModel.showShareDialog = false
                                    coroutineScope.launch {
                                        val exporter = PdfExporter(context)
                                        val hydratedNotes = viewModel.selectedNotes.map { viewModel.hydrateNoteWithPages(it) }
                                        val files = exporter.exportToSharedFiles(hydratedNotes)
                                        val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) })
                                        val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                            type = "application/pdf"
                                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Separate PDFs"))
                                        viewModel.clearSelection()
                                    }
                                },
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                isSquareEdge = true
                            )
                        }
                    )
                }

                val syncLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == RESULT_OK) {
                        viewModel.onDriveConsentGranted()
                    }
                }

                LaunchedEffect(viewModel.pendingSyncIntent) {
                    viewModel.pendingSyncIntent?.let { pendingIntent ->
                        syncLauncher.launch(pendingIntent)
                        viewModel.pendingSyncIntent = null
                    }
                }

                val screenHost: @Composable (Boolean) -> Unit = { showMenuButton ->
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        val transition = rememberTransition(transitionState, label = "ScreenTransition")
                        transition.AnimatedContent(
                            transitionSpec = {
                                if (targetState > initialState) {
                                    (slideInHorizontally(animationSpec = tween(380, easing = LinearOutSlowInEasing)) { width -> width / 3 } + fadeIn(animationSpec = tween(260)))
                                        .togetherWith(slideOutHorizontally(animationSpec = tween(380, easing = LinearOutSlowInEasing)) { width -> -width / 4 } + fadeOut(animationSpec = tween(220)))
                                } else {
                                    (slideInHorizontally(animationSpec = tween(380, easing = LinearOutSlowInEasing)) { width -> -width / 4 } + fadeIn(animationSpec = tween(260)))
                                        .togetherWith(slideOutHorizontally(animationSpec = tween(380, easing = LinearOutSlowInEasing)) { width -> width / 3 } + fadeOut(animationSpec = tween(220)))
                                }
                            }
                        ) { screen ->
                            Surface(modifier = Modifier.fillMaxSize()) {
                                when (screen) {
                                    0 -> NotesScreen(
                                        notes = notes,
                                        folders = folders,
                                        currentFolder = viewModel.currentFolderFilter,
                                        selectedNotes = viewModel.selectedNotes,
                                        userEmail = viewModel.userEmail,
                                        userName = viewModel.userName,
                                        userPhotoUri = viewModel.userPhotoUri,
                                        showNavigationMenuButton = showMenuButton,
                                        onNoteClick = { noteWP -> viewModel.openNoteForEditing(noteWP) },
                                        onNoteLongClick = { noteWP -> viewModel.toggleSelection(noteWP) },
                                        onCreateNewNote = { isInfinite -> viewModel.openNoteForEditing(null, isInfinite) },
                                        onFolderSelected = { folderPath -> viewModel.currentFolderFilter = folderPath },
                                        onRenameFolder = { oldPath, newName -> viewModel.renameFolder(oldPath, newName) },
                                        onDeleteFolder = { path -> viewModel.deleteFolder(path) },
                                        onMenuClick = { coroutineScope.launch { drawerState.open() } },
                                        onClearSelection = { viewModel.clearSelection() },
                                        onActionMove = { viewModel.showMoveDialog = true },
                                        onActionExport = {
                                            val currentDate = SimpleDateFormat("yyyy_MM_dd", Locale.getDefault()).format(Date())
                                            pdfLauncher.launch("PixelNotes_Merged_$currentDate.pdf")
                                        },
                                        onActionShare = {
                                            if (viewModel.selectedNotes.size == 1) {
                                                coroutineScope.launch {
                                                    val exporter = PdfExporter(context)
                                                    val hydratedNote = viewModel.hydrateNoteWithPages(viewModel.selectedNotes.first())
                                                    val file = exporter.exportToSharedFile(listOf(hydratedNote), "${hydratedNote.note.title}.pdf")
                                                    file?.let {
                                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
                                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "application/pdf"
                                                            putExtra(Intent.EXTRA_STREAM, uri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(shareIntent, "Share Note"))
                                                    }
                                                    viewModel.clearSelection()
                                                }
                                            } else {
                                                viewModel.showShareDialog = true
                                            }
                                        },
                                        onActionDelete = { viewModel.showDeleteDialog = true },
                                        onActionRestore = { viewModel.restoreFromTrash() },
                                        onSignInClick = { viewModel.signIn(context) },
                                        onSignOutClick = { viewModel.signOut(context) },
                                        onLocalBackup = {
                                            localBackupCreateLauncher.launch("PixelNotes_Backup_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())}.zip")
                                        },
                                        onLocalRestore = { localBackupPickLauncher.launch(arrayOf("application/zip")) },
                                        onExportPxNote = { note -> pxNoteExportLauncher.launch("${note.note.title}.pxnote") },
                                        onImportPxNote = { pxNoteImportLauncher.launch(arrayOf("*/*")) },
                                        onImportPdf = { pdfImportLauncher.launch("application/pdf") },
                                        updateState = updateState,
                                        onOpenUpdateDialog = {
                                            if (!AppUpdateDialogGuard.isOpen) {
                                                updateDialogReadyPrompt = updateState.isReadyToInstall
                                                showUpdateDialog = true
                                            }
                                        },
                                        onDismissUpdateBanner = { updateController.dismissBanner() },
                                        onRefreshUpdates = { updateController.checkForUpdate(silent = true) },
                                        showSupporterBadge = appearanceState.showSupporterBadge,
                                        viewMode = appearanceState.notesViewMode,
                                        onViewModeChange = { appAppearanceViewModel.setNotesViewMode(it) },
                                        syncState = syncState,
                                        onAuthorizeDriveMedia = { viewModel.requestDriveMediaAuthorization() },
                                        viewModel = viewModel
                                    )
                                    1 -> DrawingScreen(
                                        viewModel = viewModel,
                                        onBack = {
                                            viewModel.navigateBack()
                                            val destination = viewModel.currentScreen
                                            coroutineScope.launch {
                                                transitionState.animateTo(destination)
                                            }
                                        }
                                    )
                                    2 -> SettingsScreen(
                                        viewModel = viewModel,
                                        appearanceState = appearanceState,
                                        updateState = updateState,
                                        syncState = syncState,
                                        currentSection = currentSettingsSection,
                                        onSelectSection = { currentSettingsSection = it },
                                        onNavigateBack = {
                                            if (currentSettingsSection != SettingsSection.HUB) {
                                                currentSettingsSection = SettingsSection.HUB
                                            } else {
                                                viewModel.navigateBack()
                                                val destination = viewModel.currentScreen
                                                coroutineScope.launch {
                                                    transitionState.animateTo(destination)
                                                }
                                            }
                                        },
                                        onThemeModeSelected = { appAppearanceViewModel.setThemeMode(it) },
                                        onToggleFollowSystemColors = { appAppearanceViewModel.setFollowSystemColors(it) },
                                        onTogglePitchBlackAmoled = { appAppearanceViewModel.setPitchBlackAmoled(it) },
                                        onSelectColorPalette = { appAppearanceViewModel.selectColorPalette(it) },
                                        onToggleSupporterBadge = { appAppearanceViewModel.setShowSupporterBadge(it) },
                                        onFinishWelcomeGuide = {
                                            appAppearanceViewModel.markOnboardingCompleted()
                                            currentSettingsSection = SettingsSection.HUB
                                        },
                                        onOpenPayPal = {
                                            try {
                                                val paypalIntent = Intent(Intent.ACTION_VIEW, Uri.parse(PAYPAL_SUPPORT_URL)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                context.startActivity(paypalIntent)
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "Unable to open browser", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onLocalBackup = {
                                            localBackupCreateLauncher.launch("PixelNotes_Backup_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())}.zip")
                                        },
                                        onLocalRestore = { localBackupPickLauncher.launch(arrayOf("application/zip")) },
                                        onToggleAutoDownloadUpdates = { updateController.setAutoDownloadEnabled(it) },
                                        onCheckForUpdates = { updateController.checkForUpdate(silent = false) },
                                        onOpenUpdateDialog = {
                                            if (!AppUpdateDialogGuard.isOpen) {
                                                updateDialogReadyPrompt = updateState.isReadyToInstall
                                                showUpdateDialog = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                val sideMenuContent: @Composable (Boolean) -> Unit = { closeModalDrawer ->
                    SideMenu(
                        currentFolder = viewModel.currentFolderFilter,
                        folders = folders,
                        onFolderSelected = { folder ->
                            viewModel.currentFolderFilter = folder
                            viewModel.currentScreen = 0
                            if (closeModalDrawer) {
                                coroutineScope.launch { drawerState.close() }
                            }
                        },
                        onSettingsSelected = {
                            currentSettingsSection = SettingsSection.HUB
                            viewModel.currentScreen = 2
                            if (closeModalDrawer) {
                                coroutineScope.launch { drawerState.close() }
                            }
                        },
                        onCreateFolder = { name, parent -> viewModel.createFolder(name, parent) },
                        onRenameFolder = { oldPath, newName -> viewModel.renameFolder(oldPath, newName) },
                        onDeleteFolder = { path -> viewModel.deleteFolder(path) }
                    )
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                sideMenuContent(true)
                            }
                        },
                        gesturesEnabled = !isExpandedWidth && viewModel.currentScreen == 0 && viewModel.selectedNotes.isEmpty()
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            key("permanentDrawer") {
                                if (isExpandedWidth && viewModel.currentScreen == 0) {
                                    PermanentDrawerSheet(
                                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        sideMenuContent(false)
                                    }
                                }
                            }
                            key("screenHost") {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    screenHost(!isExpandedWidth)
                                }
                            }
                        }
                    }

                    if (viewModel.isSyncing || viewModel.isSaving || viewModel.isImportingPdf) {
                        val statusText = when {
                            viewModel.isSyncing -> "Syncing..."
                            viewModel.isImportingPdf -> "Importing PDF..."
                            else -> "Saving..."
                        }
                        MorphingLoaderOverlay(statusText = statusText)
                    }
                }

                if (showUpdateDialog && updateState.availableUpdate != null) {
                    AppUpdateDialog(
                        state = updateState,
                        installReadyPrompt = updateDialogReadyPrompt,
                        onDismiss = {
                            showUpdateDialog = false
                            updateDialogReadyPrompt = false
                        },
                        onDownloadAndInstall = { updateController.downloadAndInstall() },
                        onContinueInBackground = { updateController.continueDownloadInBackground() },
                        onCancelDownload = { updateController.cancelDownload() },
                        onInstallNow = { updateController.retryInstallDownloadedApk() },
                        onOpenPermissionSettings = { updateController.openInstallPermissionSettings() },
                        onOpenGitHub = { updateController.openReleaseInBrowser() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    if (isPxNoteUri(uri)) {
                        notesViewModel.importSingleNote(this, uri)
                    }
                }
            }
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                uri?.let { if (isPxNoteUri(it)) notesViewModel.importSingleNote(this, it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                uris?.forEach { uri ->
                    if (isPxNoteUri(uri)) notesViewModel.importSingleNote(this, uri)
                }
            }
        }
    }

    private fun isPxNoteUri(uri: Uri): Boolean {
        val fileName = try {
            val cursor = contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIdx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx != -1) it.getString(nameIdx) else null
                } else {
                    null
                }
            } ?: uri.path
        } catch (_: Exception) {
            uri.path
        }
        return fileName?.endsWith(".pxnote", ignoreCase = true) == true
    }
}
