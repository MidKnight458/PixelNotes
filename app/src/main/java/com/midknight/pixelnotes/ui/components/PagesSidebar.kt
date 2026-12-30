package com.midknight.pixelnotes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.HapticManager
import dev.chrisbanes.haze.HazeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagesSidebar(
    pages: List<PageEntity>,
    activePageIndex: Int,
    hasCopiedPage: Boolean,
    onSelectPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onInsertPageBefore: (Int) -> Unit,
    onInsertPageAfter: (Int) -> Unit,
    onCopyPage: (Int) -> Unit,
    onPastePageAfter: (Int) -> Unit,
    onDuplicatePage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onUpdatePagePaperStyle: (Int, Int) -> Unit,
    onClearPage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    sidebarWidth: Dp = 160.dp,
    hazeState: HazeState? = null
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val swapThresholdPx = with(density) { 110.dp.toPx() }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    var optionsMenuPageIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(activePageIndex, pages.size) {
        if (activePageIndex in pages.indices && draggingIndex == -1) {
            listState.animateScrollToItem(activePageIndex)
        }
    }

    val dialogIndex = optionsMenuPageIndex
    if (dialogIndex != null && dialogIndex in pages.indices) {
        val pageItem = pages[dialogIndex]
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { optionsMenuPageIndex = null },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Page ${dialogIndex + 1} options",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                        PageActionDialogRow(
                            icon = Icons.Rounded.Add,
                            label = "Add page before",
                            onClick = {
                                optionsMenuPageIndex = null
                                onInsertPageBefore(dialogIndex)
                            }
                        )
                        PageActionDialogRow(
                            icon = Icons.Rounded.Add,
                            label = "Add page after",
                            onClick = {
                                optionsMenuPageIndex = null
                                onInsertPageAfter(dialogIndex)
                            }
                        )
                        PageActionDialogRow(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Copy page",
                            onClick = {
                                optionsMenuPageIndex = null
                                onCopyPage(dialogIndex)
                            }
                        )
                        PageActionDialogRow(
                            icon = Icons.Rounded.ContentPaste,
                            label = "Paste page after",
                            enabled = hasCopiedPage,
                            onClick = {
                                optionsMenuPageIndex = null
                                onPastePageAfter(dialogIndex)
                            }
                        )
                        PageActionDialogRow(
                            icon = Icons.Rounded.ContentPasteGo,
                            label = "Duplicate page",
                            onClick = {
                                optionsMenuPageIndex = null
                                onDuplicatePage(dialogIndex)
                            }
                        )
                        if (dialogIndex > 0 || dialogIndex < pages.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                        if (dialogIndex > 0) {
                            PageActionDialogRow(
                                icon = Icons.Rounded.ArrowUpward,
                                label = "Move up",
                                onClick = {
                                    optionsMenuPageIndex = null
                                    onMovePage(dialogIndex, dialogIndex - 1)
                                }
                            )
                            PageActionDialogRow(
                                icon = Icons.Rounded.VerticalAlignTop,
                                label = "Move to top",
                                onClick = {
                                    optionsMenuPageIndex = null
                                    onMovePage(dialogIndex, 0)
                                }
                            )
                        }
                        if (dialogIndex < pages.lastIndex) {
                            PageActionDialogRow(
                                icon = Icons.Rounded.ArrowDownward,
                                label = "Move down",
                                onClick = {
                                    optionsMenuPageIndex = null
                                    onMovePage(dialogIndex, dialogIndex + 1)
                                }
                            )
                            PageActionDialogRow(
                                icon = Icons.Rounded.VerticalAlignBottom,
                                label = "Move to bottom",
                                onClick = {
                                    optionsMenuPageIndex = null
                                    onMovePage(dialogIndex, pages.lastIndex)
                                }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                0 to Icons.Rounded.CheckBoxOutlineBlank,
                                1 to Icons.Rounded.ViewHeadline,
                                2 to Icons.Rounded.GridOn,
                                3 to Icons.Rounded.Grain
                            ).forEach { (styleId, icon) ->
                                val label = when (styleId) {
                                    1 -> "Lined"
                                    2 -> "Grid"
                                    3 -> "Dotted"
                                    else -> "Blank"
                                }
                                IconButton(
                                    onClick = {
                                        haptic.tick()
                                        optionsMenuPageIndex = null
                                        onUpdatePagePaperStyle(dialogIndex, styleId)
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (pageItem.paperStyle == styleId) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLow
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = "Template: $label",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (pageItem.paperStyle == styleId) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        PageActionDialogRow(
                            icon = Icons.Rounded.CleaningServices,
                            label = "Clear page",
                            isDestructive = true,
                            onClick = {
                                optionsMenuPageIndex = null
                                onClearPage(dialogIndex)
                            }
                        )
                        PageActionDialogRow(
                            icon = Icons.Rounded.Delete,
                            label = "Delete page",
                            enabled = pages.size > 1,
                            isDestructive = true,
                            tint = if (pages.size > 1) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            onClick = {
                                optionsMenuPageIndex = null
                                onDeletePage(dialogIndex)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { haptic.click(); optionsMenuPageIndex = null }) {
                            Text("Close")
                        }
                    }
            }
        }
    }

    FrostedGlassSurface(
        hazeState = hazeState,
        shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp),
        tone = GlassSurfaceTone.ELEVATED,
        blurRadius = 24.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxHeight()
            .width(sidebarWidth)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Pages (${pages.size})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasCopiedPage) {
                        IconButton(
                            onClick = {
                                haptic.click()
                                onPastePageAfter(activePageIndex)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Paste page",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            haptic.click()
                            onAddPage()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add page",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.click()
                            onCollapse()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Collapse pages sidebar",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                itemsIndexed(
                    items = pages,
                    key = { index, page -> "${page.pageId}_${page.pageNumber}_$index" }
                ) { index, pageItem ->
                    val isSelected = activePageIndex == index
                    val isDragging = draggingIndex == index

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragAccumulatedY * 0.35f
                                    scaleX = 1.03f
                                    scaleY = 1.03f
                                }
                            }
                    ) {
                        Card(
                            onClick = {
                                haptic.click()
                                onSelectPage(index)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f / 1.414f)
                                .pointerInput(pages.size, index) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.selection()
                                            draggingIndex = index
                                            dragAccumulatedY = 0f
                                        },
                                        onDragEnd = {
                                            draggingIndex = -1
                                            dragAccumulatedY = 0f
                                        },
                                        onDragCancel = {
                                            draggingIndex = -1
                                            dragAccumulatedY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccumulatedY += dragAmount.y
                                            if (dragAccumulatedY > swapThresholdPx && draggingIndex in 0 until pages.lastIndex) {
                                                haptic.tick()
                                                val next = draggingIndex + 1
                                                onMovePage(draggingIndex, next)
                                                draggingIndex = next
                                                dragAccumulatedY = 0f
                                            } else if (dragAccumulatedY < -swapThresholdPx && draggingIndex > 0) {
                                                haptic.tick()
                                                val prev = draggingIndex - 1
                                                onMovePage(draggingIndex, prev)
                                                draggingIndex = prev
                                                dragAccumulatedY = 0f
                                            }
                                        }
                                    )
                                },
                            shape = RoundedCornerShape(10.dp),
                            border = if (isSelected) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                PageThumbnailPreview(
                                    page = pageItem,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )

                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
                                        }
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                    if (pageItem.audioData.isNotEmpty()) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Mic,
                                                contentDescription = "Has audio",
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier
                                                    .padding(3.dp)
                                                    .size(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                haptic.click()
                                optionsMenuPageIndex = index
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Page ${index + 1} options",
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasCopiedPage) {
                    OutlinedButton(
                        onClick = {
                            haptic.click()
                            onPastePageAfter(activePageIndex)
                        },
                        modifier = Modifier.fillMaxWidth().height(36.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paste Page", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = {
                        haptic.click()
                        onAddPage()
                    },
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Page", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PageActionDialogRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val contentColor = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) {
                if (isDestructive) haptic.heavyClick() else haptic.click()
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor
        )
    }
}
