package com.midknight.pixelnotes.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AllOut
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.features.appearance.AppAppearanceState
import com.midknight.pixelnotes.features.appearance.AppColorPalette
import com.midknight.pixelnotes.features.appearance.ThemeMode
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.ui.components.SupporterAvatar
import kotlin.math.PI
import kotlin.math.sin

private const val TOTAL_WELCOME_STEPS = 4

@Composable
fun WelcomeGuideScreen(
    appearanceState: AppAppearanceState,
    updateState: AppUpdateState,
    supportsDynamicColor: Boolean,
    userName: String?,
    userPhotoUri: String?,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onToggleFollowSystemColors: (Boolean) -> Unit,
    onTogglePitchBlackAmoled: (Boolean) -> Unit,
    onSelectColorPalette: (AppColorPalette) -> Unit,
    onToggleAutoDownloadUpdates: (Boolean) -> Unit,
    onToggleSupporterBadge: (Boolean) -> Unit,
    onOpenPayPal: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var currentStep by remember { mutableIntStateOf(0) }
    val progress = (currentStep + 1).toFloat() / TOTAL_WELCOME_STEPS.toFloat()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step ${currentStep + 1} of $TOTAL_WELCOME_STEPS",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = {
                        haptic.click()
                        onFinish()
                    }
                ) {
                    Text("Skip")
                }
            }
            WavyStepProgressIndicator(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            )
        }

        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally { width -> width / 3 } + fadeIn())
                        .togetherWith(slideOutHorizontally { width -> -width / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { width -> -width / 4 } + fadeIn())
                        .togetherWith(slideOutHorizontally { width -> width / 3 } + fadeOut())
                }
            },
            label = "WelcomeStepContent",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { step ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (step) {
                    0 -> WelcomeOverviewStep()
                    1 -> WelcomeThemeStep(
                        appearanceState = appearanceState,
                        supportsDynamicColor = supportsDynamicColor,
                        onThemeModeSelected = onThemeModeSelected,
                        onToggleFollowSystemColors = onToggleFollowSystemColors,
                        onTogglePitchBlackAmoled = onTogglePitchBlackAmoled,
                        onSelectColorPalette = onSelectColorPalette
                    )
                    2 -> WelcomeUpdatesStep(
                        updateState = updateState,
                        onToggleAutoDownloadUpdates = onToggleAutoDownloadUpdates
                    )
                    else -> WelcomeFinishStep(
                        appearanceState = appearanceState,
                        userName = userName,
                        userPhotoUri = userPhotoUri,
                        onOpenPayPal = onOpenPayPal,
                        onToggleSupporterBadge = onToggleSupporterBadge
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentStep > 0) {
                    TextButton(
                        onClick = {
                            haptic.click()
                            currentStep -= 1
                        }
                    ) {
                        Text("Back")
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Button(
                    onClick = {
                        haptic.click()
                        if (currentStep < TOTAL_WELCOME_STEPS - 1) {
                            currentStep += 1
                        } else {
                            onFinish()
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = if (currentStep < TOTAL_WELCOME_STEPS - 1) "Next" else "Get started",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WavyStepProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val clamped = progress.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val activeEnd = size.width * clamped
        val waveAmplitude = size.height * 0.28f
        val waveLength = 54f
        val strokePx = 4.dp.toPx()

        drawLine(
            color = trackColor,
            start = Offset(activeEnd, midY),
            end = Offset(size.width, midY),
            strokeWidth = strokePx * 0.8f,
            cap = StrokeCap.Round
        )

        if (activeEnd > 0f) {
            val path = Path().apply {
                moveTo(0f, midY)
                var x = 0f
                val step = 4f
                while (x <= activeEnd) {
                    val y = midY + (sin((x / waveLength) * 2.0 * PI) * waveAmplitude).toFloat()
                    lineTo(x, y)
                    x += step
                }
            }
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        drawCircle(
            color = activeColor,
            radius = 3.dp.toPx(),
            center = Offset(size.width - 3.dp.toPx(), midY)
        )
    }
}

@Composable
private fun WelcomeOverviewStep() {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF1A56DB),
                        Color(0xFF1A73E8),
                        Color(0xFF1EA7FF),
                        Color(0xFF7C8CFF)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Draw,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(38.dp)
        )
    }

    Text(
        text = "Welcome to Pixel Notes",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )
    Text(
        text = "Write, sketch, annotate PDFs, and organize notebooks offline-first across every Android device.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    WelcomeFeatureCard(
        icon = Icons.Rounded.AllOut,
        title = "A4 pages & infinite canvas",
        subtitle = "Switch between structured virtual PDF pages and a 50x zoom infinite drawing surface."
    )
    WelcomeFeatureCard(
        icon = Icons.Rounded.Draw,
        title = "Stylus, text, images & audio",
        subtitle = "Pressure-sensitive pens, shape snap, custom fonts, floating images, and synced audio notes."
    )
    WelcomeFeatureCard(
        icon = Icons.Rounded.PictureAsPdf,
        title = "PDF & .pxnote portability",
        subtitle = "Annotate imported PDFs and share merged PDFs or portable .pxnote archives."
    )
    WelcomeFeatureCard(
        icon = Icons.Rounded.Cloud,
        title = "Google Drive & ZIP backups",
        subtitle = "Keep your notes safe with encrypted Google Drive App Data sync or local ZIP snapshots."
    )
    WelcomeFeatureCard(
        icon = Icons.Rounded.Palette,
        title = "Themes & AMOLED pitch black",
        subtitle = "Follow system colors, pick from 8 custom palettes, or enable true pitch-black dark mode."
    )
}

@Composable
private fun WelcomeThemeStep(
    appearanceState: AppAppearanceState,
    supportsDynamicColor: Boolean,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onToggleFollowSystemColors: (Boolean) -> Unit,
    onTogglePitchBlackAmoled: (Boolean) -> Unit,
    onSelectColorPalette: (AppColorPalette) -> Unit
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    SettingsSquircleBadge(
        icon = Icons.Rounded.Palette,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(64.dp)
    )
    Text(
        text = "Make it yours",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )
    Text(
        text = "Choose how Pixel Notes looks. You can change these options anytime in Personalization.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = appearanceState.themeMode == mode,
                onClick = {
                    haptic.tick()
                    onThemeModeSelected(mode)
                },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = ThemeMode.entries.size
                ),
                icon = {}
            ) {
                Text(mode.label)
            }
        }
    }

    SettingsToggleCard(
        icon = Icons.Rounded.AutoAwesome,
        title = "Follow system colors",
        subtitle = if (supportsDynamicColor) {
            "Use Material You wallpaper colors (Android 12+)."
        } else {
            "Requires Android 12 or newer."
        },
        checked = appearanceState.followSystemColors && supportsDynamicColor,
        enabled = supportsDynamicColor,
        onCheckedChange = onToggleFollowSystemColors,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    )

    SettingsToggleCard(
        icon = Icons.Rounded.Contrast,
        title = "Pitch black (AMOLED)",
        subtitle = "True #000000 background when dark mode is active.",
        checked = appearanceState.pitchBlackAmoled,
        onCheckedChange = onTogglePitchBlackAmoled,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    )

    ThemeColorPaletteGrid(
        selectedPalette = appearanceState.colorPalette,
        followSystemColors = appearanceState.followSystemColors,
        supportsDynamicColor = supportsDynamicColor,
        onSelectColorPalette = onSelectColorPalette
    )
}

@Composable
private fun WelcomeUpdatesStep(
    updateState: AppUpdateState,
    onToggleAutoDownloadUpdates: (Boolean) -> Unit
) {
    SettingsSquircleBadge(
        icon = Icons.Rounded.SystemUpdate,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.size(64.dp)
    )
    Text(
        text = "Automatic updates",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )
    Text(
        text = "Pixel Notes checks official GitHub Releases and lets you decide when to install new versions.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    SettingsToggleCard(
        icon = Icons.Rounded.SystemUpdate,
        title = "Background auto-download",
        subtitle = "Download new APK releases silently and prompt you when ready to install.",
        checked = updateState.autoDownloadEnabled,
        onCheckedChange = onToggleAutoDownloadUpdates,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    )

    WelcomeFeatureCard(
        icon = Icons.Rounded.Cloud,
        title = "Installed version: ${updateState.installedVersion?.display ?: "Latest"}",
        subtitle = "Manual checks and release notes are always available under Settings → App updates."
    )
}

@Composable
private fun WelcomeFinishStep(
    appearanceState: AppAppearanceState,
    userName: String?,
    userPhotoUri: String?,
    onOpenPayPal: () -> Unit,
    onToggleSupporterBadge: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    SupporterAvatar(
        photoUri = userPhotoUri,
        showSupporterRing = appearanceState.showSupporterBadge,
        size = 76.dp,
        contentDescription = "Profile avatar preview",
        gapColor = MaterialTheme.colorScheme.background
    )
    Text(
        text = "Ready to write",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )
    Text(
        text = "Pixel Notes stays free with no ads or forced subscriptions. Support development optionally or jump straight into your notes.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Button(
        onClick = {
            haptic.click()
            onOpenPayPal()
        },
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.VolunteerActivism,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Support via PayPal")
    }

    SettingsToggleCard(
        icon = Icons.Rounded.WorkspacePremium,
        title = "Show supporter badge",
        subtitle = if (appearanceState.showSupporterBadge) {
            "Blue supporter ring active for ${userName ?: "your profile"}."
        } else {
            "Enable the glowing blue supporter ring around your avatar."
        },
        checked = appearanceState.showSupporterBadge,
        onCheckedChange = onToggleSupporterBadge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    )
}

@Composable
private fun WelcomeFeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsSquircleBadge(
                icon = icon,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
