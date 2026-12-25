package com.midknight.pixelnotes.ui.screens

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.midknight.pixelnotes.data.CustomFont
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.features.appearance.AppAppearanceState
import com.midknight.pixelnotes.features.appearance.AppColorPalette
import com.midknight.pixelnotes.features.appearance.ThemeMode
import com.midknight.pixelnotes.features.sync.RealtimeSyncUiState
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.features.updates.ui.AppUpdateSettingsCard
import com.midknight.pixelnotes.ui.components.ExpressiveButton
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModel

@Composable
fun SettingsScreen(
    viewModel: NotesViewModel,
    appearanceState: AppAppearanceState = AppAppearanceState(),
    updateState: AppUpdateState = AppUpdateState(),
    syncState: RealtimeSyncUiState = RealtimeSyncUiState(),
    currentSection: SettingsSection = SettingsSection.HUB,
    onSelectSection: (SettingsSection) -> Unit = {},
    onNavigateBack: () -> Unit = { viewModel.navigateBack() },
    onThemeModeSelected: (ThemeMode) -> Unit = {},
    onToggleFollowSystemColors: (Boolean) -> Unit = {},
    onTogglePitchBlackAmoled: (Boolean) -> Unit = {},
    onSelectColorPalette: (AppColorPalette) -> Unit = {},
    onToggleSupporterBadge: (Boolean) -> Unit = {},
    onFinishWelcomeGuide: () -> Unit = { onSelectSection(SettingsSection.HUB) },
    onOpenPayPal: () -> Unit = {},
    onLocalBackup: () -> Unit = {},
    onLocalRestore: () -> Unit = {},
    onToggleAutoDownloadUpdates: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val customFonts by viewModel.customFonts.collectAsState()

    var showNameDialog by remember { mutableStateOf(false) }
    var pendingFontUri by remember { mutableStateOf<Uri?>(null) }
    var newFontName by remember { mutableStateOf("") }
    var isCleaning by remember { mutableStateOf(false) }

    val syncLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.backupToCloud(context)
        }
    }

    LaunchedEffect(viewModel.pendingSyncIntent) {
        viewModel.pendingSyncIntent?.let { intent ->
            syncLauncher.launch(intent)
            viewModel.pendingSyncIntent = null
        }
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            pendingFontUri = it
            newFontName = ""
            showNameDialog = true
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = {
                showNameDialog = false
                pendingFontUri = null
            },
            title = { Text("Name Your Custom Font") },
            text = {
                OutlinedTextField(
                    value = newFontName,
                    onValueChange = { newFontName = it },
                    label = { Text("Font Name (e.g., Handwriting)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Install",
                    onClick = {
                        if (newFontName.isNotBlank() && pendingFontUri != null) {
                            viewModel.importFont(context, pendingFontUri!!, newFontName.trim())
                            Toast.makeText(context, "Font installed", Toast.LENGTH_SHORT).show()
                            showNameDialog = false
                            pendingFontUri = null
                        }
                    },
                    enabled = newFontName.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    haptic.click()
                    showNameDialog = false
                    pendingFontUri = null
                }) { Text("Cancel") }
            }
        )
    }

    SettingsContent(
        currentSection = currentSection,
        appearanceState = appearanceState,
        updateState = updateState,
        syncState = syncState,
        onSyncNow = { viewModel.triggerRealtimeSyncNow() },
        supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        customFonts = customFonts,
        userEmail = viewModel.userEmail,
        userName = viewModel.userName,
        userPhotoUri = viewModel.userPhotoUri,
        isSyncing = viewModel.isSyncing,
        isCleaning = isCleaning,
        onSelectSection = onSelectSection,
        onNavigateBack = onNavigateBack,
        onThemeModeSelected = onThemeModeSelected,
        onToggleFollowSystemColors = onToggleFollowSystemColors,
        onTogglePitchBlackAmoled = onTogglePitchBlackAmoled,
        onSelectColorPalette = onSelectColorPalette,
        onToggleSupporterBadge = onToggleSupporterBadge,
        onOpenPayPal = onOpenPayPal,
        onFinishWelcomeGuide = onFinishWelcomeGuide,
        onSignIn = { viewModel.signIn(context) },
        onSignOut = { viewModel.signOut(context) },
        onBackupToCloud = { viewModel.backupToCloud(context) },
        onRestoreFromCloud = { viewModel.restoreFromCloudManual(context) },
        onPurgeCloudData = { viewModel.purgeCloudData(context) },
        onLocalBackup = onLocalBackup,
        onLocalRestore = onLocalRestore,
        onFreeUpSpace = {
            haptic.click()
            isCleaning = true
            viewModel.recoverStorageSpace(context) { message ->
                isCleaning = false
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        },
        onInstallFontClick = {
            haptic.click()
            fontPickerLauncher.launch("*/*")
        },
        onDeleteFont = { font -> viewModel.deleteFont(context, font) },
        onToggleAutoDownloadUpdates = onToggleAutoDownloadUpdates,
        onCheckForUpdates = onCheckForUpdates,
        onOpenUpdateDialog = onOpenUpdateDialog
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    currentSection: SettingsSection,
    appearanceState: AppAppearanceState,
    updateState: AppUpdateState,
    supportsDynamicColor: Boolean,
    customFonts: List<CustomFont>,
    userEmail: String?,
    userName: String?,
    userPhotoUri: String?,
    isSyncing: Boolean,
    isCleaning: Boolean,
    onSelectSection: (SettingsSection) -> Unit,
    onNavigateBack: () -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onToggleFollowSystemColors: (Boolean) -> Unit,
    onTogglePitchBlackAmoled: (Boolean) -> Unit,
    onSelectColorPalette: (AppColorPalette) -> Unit,
    onToggleSupporterBadge: (Boolean) -> Unit,
    onOpenPayPal: () -> Unit,
    onFinishWelcomeGuide: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onBackupToCloud: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onPurgeCloudData: () -> Unit,
    onLocalBackup: () -> Unit,
    onLocalRestore: () -> Unit,
    onFreeUpSpace: () -> Unit,
    onInstallFontClick: () -> Unit,
    onDeleteFont: (CustomFont) -> Unit,
    onToggleAutoDownloadUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier,
    syncState: RealtimeSyncUiState = RealtimeSyncUiState(),
    onSyncNow: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    if (currentSection == SettingsSection.WELCOME_GUIDE) {
        WelcomeGuideScreen(
            appearanceState = appearanceState,
            updateState = updateState,
            supportsDynamicColor = supportsDynamicColor,
            userName = userName,
            userPhotoUri = userPhotoUri,
            onThemeModeSelected = onThemeModeSelected,
            onToggleFollowSystemColors = onToggleFollowSystemColors,
            onTogglePitchBlackAmoled = onTogglePitchBlackAmoled,
            onSelectColorPalette = onSelectColorPalette,
            onToggleAutoDownloadUpdates = onToggleAutoDownloadUpdates,
            onToggleSupporterBadge = onToggleSupporterBadge,
            onOpenPayPal = onOpenPayPal,
            onFinish = onFinishWelcomeGuide,
            modifier = modifier
        )
        return
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentSection.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.click(); onNavigateBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        AnimatedContent(
            targetState = currentSection,
            transitionSpec = {
                if (targetState == SettingsSection.HUB) {
                    (slideInHorizontally { width -> -width / 4 } + fadeIn())
                        .togetherWith(slideOutHorizontally { width -> width / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { width -> width / 3 } + fadeIn())
                        .togetherWith(slideOutHorizontally { width -> -width / 4 } + fadeOut())
                }
            },
            label = "SettingsSectionTransition",
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) { section ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
                    when (section) {
                        SettingsSection.HUB -> SettingsHubList(
                            appearanceState = appearanceState,
                            updateState = updateState,
                            supportsDynamicColor = supportsDynamicColor,
                            customFontCount = customFonts.size,
                            userEmail = userEmail,
                            onSelectSection = onSelectSection
                        )
                        SettingsSection.CLOUD_BACKUP -> CloudBackupSubScreen(
                            userEmail = userEmail,
                            userName = userName,
                            userPhotoUri = userPhotoUri,
                            showSupporterBadge = appearanceState.showSupporterBadge,
                            isSyncing = isSyncing,
                            syncState = syncState,
                            onSyncNow = onSyncNow,
                            onSignIn = onSignIn,
                            onSignOut = onSignOut,
                            onBackupToCloud = onBackupToCloud,
                            onRestoreFromCloud = onRestoreFromCloud,
                            onPurgeCloudData = onPurgeCloudData,
                            onLocalBackup = onLocalBackup,
                            onLocalRestore = onLocalRestore
                        )
                        SettingsSection.STORAGE -> StorageSubScreen(
                            isCleaning = isCleaning,
                            onFreeUpSpace = onFreeUpSpace
                        )
                        SettingsSection.CUSTOM_FONTS -> CustomFontsSubScreen(
                            customFonts = customFonts,
                            onInstallFontClick = onInstallFontClick,
                            onDeleteFont = onDeleteFont
                        )
                        SettingsSection.PERSONALIZATION -> PersonalizationSubScreen(
                            appearanceState = appearanceState,
                            supportsDynamicColor = supportsDynamicColor,
                            onThemeModeSelected = onThemeModeSelected,
                            onToggleFollowSystemColors = onToggleFollowSystemColors,
                            onTogglePitchBlackAmoled = onTogglePitchBlackAmoled,
                            onSelectColorPalette = onSelectColorPalette
                        )
                        SettingsSection.SUPPORT -> SupportPixelNotesSubScreen(
                            appearanceState = appearanceState,
                            userName = userName,
                            userPhotoUri = userPhotoUri,
                            onOpenPayPal = onOpenPayPal,
                            onToggleSupporterBadge = onToggleSupporterBadge
                        )
                        SettingsSection.APP_UPDATES -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            item {
                                AppUpdateSettingsCard(
                                    state = updateState,
                                    onToggleAutoDownload = onToggleAutoDownloadUpdates,
                                    onCheckForUpdates = onCheckForUpdates,
                                    onOpenUpdateDialog = onOpenUpdateDialog
                                )
                            }
                        }
                        SettingsSection.WELCOME_GUIDE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHubList(
    appearanceState: AppAppearanceState,
    updateState: AppUpdateState,
    supportsDynamicColor: Boolean,
    customFontCount: Int,
    userEmail: String?,
    onSelectSection: (SettingsSection) -> Unit
) {
    val cloudSubtitle = if (userEmail != null) {
        "Signed in · $userEmail"
    } else {
        "Google Drive sync & local ZIP backups"
    }
    val fontsSubtitle = when (customFontCount) {
        0 -> "Built-in fonts only"
        1 -> "1 installed font"
        else -> "$customFontCount installed fonts"
    }
    val supportSubtitle = if (appearanceState.showSupporterBadge) {
        "Supporter badge active"
    } else {
        "Optional PayPal support"
    }
    val updatesSubtitle = when {
        updateState.isReadyToInstall -> "Update ${updateState.availableUpdate?.version?.display ?: ""} ready to install"
        updateState.hasUpdate -> "Update ${updateState.availableUpdate?.version?.display ?: ""} available"
        else -> "Installed version: ${updateState.installedVersion?.display ?: "Unknown"}"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SettingsSectionHeader(title = "Workspace")
        }
        item {
            SettingsHubTile(
                icon = Icons.Rounded.Cloud,
                title = "Cloud sync & backups",
                subtitle = cloudSubtitle,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { onSelectSection(SettingsSection.CLOUD_BACKUP) }
            )
        }
        item {
            SettingsHubTile(
                icon = Icons.Rounded.CleaningServices,
                title = "Storage management",
                subtitle = "Clean orphaned media & temp files",
                iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onSelectSection(SettingsSection.STORAGE) }
            )
        }
        item {
            SettingsHubTile(
                icon = Icons.Rounded.FontDownload,
                title = "Custom fonts",
                subtitle = fontsSubtitle,
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = { onSelectSection(SettingsSection.CUSTOM_FONTS) }
            )
        }

        item {
            SettingsSectionHeader(title = "Application", topPadding = 14)
        }
        item {
            SettingsHubTile(
                icon = Icons.Rounded.Palette,
                title = "Personalization",
                subtitle = appearanceState.settingsSummary(supportsDynamicColor),
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { onSelectSection(SettingsSection.PERSONALIZATION) }
            )
        }
        item {
            SettingsHubTile(
                icon = if (appearanceState.showSupporterBadge) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                title = "Support Pixel Notes",
                subtitle = supportSubtitle,
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = { onSelectSection(SettingsSection.SUPPORT) }
            )
        }
        item {
            SettingsHubTile(
                icon = Icons.Rounded.SystemUpdate,
                title = "App updates",
                subtitle = updatesSubtitle,
                iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onSelectSection(SettingsSection.APP_UPDATES) }
            )
        }
        item {
            SettingsHubTile(
                icon = Icons.Rounded.AutoAwesome,
                title = "Welcome guide",
                subtitle = "Review the welcome tour and initial setup",
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { onSelectSection(SettingsSection.WELCOME_GUIDE) }
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    topPadding: Int = 6
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = topPadding.dp, bottom = 2.dp)
    )
}
