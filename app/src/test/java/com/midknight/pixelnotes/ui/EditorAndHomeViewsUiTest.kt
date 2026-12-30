package com.midknight.pixelnotes.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.ImageData
import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.domain.TextData
import com.midknight.pixelnotes.features.appearance.NotesViewMode
import com.midknight.pixelnotes.ui.components.ExpressiveIconButton
import com.midknight.pixelnotes.ui.components.FolderCard
import com.midknight.pixelnotes.ui.components.FrostedGlassSurface
import com.midknight.pixelnotes.ui.components.GlassSurfaceTone
import com.midknight.pixelnotes.ui.components.NoteCard
import com.midknight.pixelnotes.ui.components.PageThumbnailPreview
import com.midknight.pixelnotes.ui.components.PagesSidebar
import com.midknight.pixelnotes.ui.screens.DrawingTopBar
import com.midknight.pixelnotes.ui.screens.NotesViewModeButton
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class EditorAndHomeViewsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pagesSidebarShowsPreviewsAndSupportsFullPageActions() {
        val actions = mutableListOf<String>()
        val pages = listOf(
            PageEntity(
                pageId = 1,
                noteId = 1,
                pageNumber = 0,
                drawingData = listOf(StrokeData(listOf(PointData(100f, 100f), PointData(400f, 400f)), -16777216, 12f)),
                paperStyle = 1
            ),
            PageEntity(pageId = 2, noteId = 1, pageNumber = 1, paperStyle = 2)
        )

        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                PagesSidebar(
                    pages = pages,
                    activePageIndex = 0,
                    hasCopiedPage = true,
                    onSelectPage = { actions.add("select:$it") },
                    onAddPage = { actions.add("add") },
                    onInsertPageBefore = { actions.add("before:$it") },
                    onInsertPageAfter = { actions.add("after:$it") },
                    onCopyPage = { actions.add("copy:$it") },
                    onPastePageAfter = { actions.add("paste:$it") },
                    onDuplicatePage = { actions.add("dup:$it") },
                    onMovePage = { from, to -> actions.add("move:$from->$to") },
                    onUpdatePagePaperStyle = { idx, style -> actions.add("style:$idx:$style") },
                    onClearPage = { actions.add("clear:$it") },
                    onDeletePage = { actions.add("delete:$it") },
                    onCollapse = { actions.add("collapse") }
                )
            }
        }

        composeRule.onNodeWithText("Pages (2)").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paste page").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Page 1 options").performSemanticsAction(SemanticsActions.OnClick)

        composeRule.onNodeWithText("Add page before").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Add page after").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Copy page").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Paste page after").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Duplicate page").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Move down").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Clear page").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Delete page").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Copy page").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertTrue(actions.contains("copy:0"))

        composeRule.onNodeWithContentDescription("Collapse pages sidebar").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(actions.contains("collapse"))
    }

    @Test
    fun drawingTopBarCompactPhoneCapsuleDisplaysCoreControlsAndMoreMenu() {
        var backClicked = 0
        var pagesClicked = 0
        var fingerToggled = 0

        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                DrawingTopBar(
                    title = "Physics Notes",
                    screenWidthDp = 390,
                    isInfiniteCanvas = false,
                    canUndo = true,
                    canRedo = false,
                    fingerDrawingEnabled = true,
                    showPagesPanel = false,
                    showBottomBar = true,
                    activePaperStyle = 0,
                    canvasColors = listOf(-1, 0xFFFFFFFF.toInt()),
                    onBack = { backClicked += 1 },
                    onUndo = {},
                    onRedo = {},
                    onToggleFingerDrawing = { fingerToggled += 1 },
                    onTogglePagesPanel = { pagesClicked += 1 },
                    onResetView = {},
                    onToggleBottomBar = {},
                    onOpenRenameDialog = {},
                    onAddPage = {},
                    onImportImage = {},
                    onTakePhoto = {},
                    onRecordAudio = {},
                    onSavePdf = {},
                    onSharePdf = {},
                    onSavePxNote = {},
                    onSharePxNote = {},
                    onSelectPaperStyle = {},
                    onSelectCanvasColor = {},
                    onPickBackgroundImage = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithContentDescription("Finger drawing on").performClick()
        composeRule.onNodeWithContentDescription("Pages").performClick()
        assertEquals(1, backClicked)
        assertEquals(1, fingerToggled)
        assertEquals(1, pagesClicked)

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Rename: Physics Notes").assertIsDisplayed()
        composeRule.onNodeWithText("Page style & background").assertIsDisplayed()
        composeRule.onNodeWithText("Hide toolbar").assertIsDisplayed()
        composeRule.onNodeWithText("Save as PDF").assertIsDisplayed()
        composeRule.onNodeWithText("Save as .pxnote").assertIsDisplayed()
    }

    @Test
    fun notesViewModeButtonSwitchesModesAndNoteCardRendersAllFourModes() {
        var mode by mutableStateOf(NotesViewMode.GRID)
        val note = NoteWithPages(
            note = Note(id = 1, title = "Lecture 04", content = "", date = "Dec 25"),
            pages = listOf(PageEntity(pageId = 1, noteId = 1, pageNumber = 0, paperStyle = 1))
        )

        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                Column {
                    NotesViewModeButton(
                        currentMode = mode,
                        onModeSelected = { mode = it }
                    )
                    NoteCard(
                        noteWithPages = note,
                        isSelected = false,
                        onClick = {},
                        onLongClick = {},
                        viewMode = mode
                    )
                }
            }
        }

        composeRule.onNodeWithText("Lecture 04").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Change view (Grid)").performClick()
        composeRule.onNodeWithText("Small grid").performClick()
        assertEquals(NotesViewMode.COMPACT_GRID, mode)
        composeRule.onNodeWithText("Lecture 04").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Change view (Small grid)").performClick()
        composeRule.onNodeWithText("List").performClick()
        assertEquals(NotesViewMode.LIST, mode)
        composeRule.onNodeWithText("Lecture 04").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Change view (List)").performClick()
        composeRule.onNodeWithText("Compact list").performClick()
        assertEquals(NotesViewMode.COMPACT_LIST, mode)
        composeRule.onNodeWithText("Lecture 04").assertIsDisplayed()
    }

    @Test
    fun pageThumbnailPreviewRendersProportionalContentWithoutCrashing() {
        val page = PageEntity(
            pageId = 7,
            noteId = 1,
            pageNumber = 0,
            drawingData = listOf(
                StrokeData(
                    points = listOf(PointData(120f, 180f), PointData(640f, 720f)),
                    colorArgb = 0xFF1A73E8.toInt(),
                    strokeWidth = 10f
                )
            ),
            textData = listOf(
                TextData(
                    text = "Heading",
                    x = 180f,
                    y = 220f,
                    colorArgb = 0xFF202124.toInt(),
                    fontSize = 48f,
                    fontName = "Default",
                    maxWidth = 600f
                )
            ),
            imageData = listOf(
                ImageData(
                    uri = "internal://sample.jpg",
                    x = 270f,
                    y = 380f,
                    width = 540f,
                    height = 420f
                )
            ),
            paperStyle = 2
        )

        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                Box(modifier = Modifier.size(160.dp, 226.dp)) {
                    PageThumbnailPreview(
                        page = page,
                        modifier = Modifier.size(160.dp, 226.dp),
                        renderBackgroundImage = false
                    )
                }
            }
        }

        composeRule.waitForIdle()
    }

    @Test
    fun disabledTransparentExpressiveIconButtonRemainsDisabled() {
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                ExpressiveIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo disabled",
                    onClick = {},
                    enabled = false,
                    containerColor = Color.Transparent
                )
            }
        }

        composeRule.onNodeWithContentDescription("Undo disabled").assertIsNotEnabled()
    }

    @Test
    fun folderCardDisplaysCountsAndNoteCardDisplaysFolderBadge() {
        val note = NoteWithPages(
            note = Note(id = 10, title = "Thermodynamics", content = "", date = "Dec 30", folder = "Physics"),
            pages = listOf(PageEntity(pageId = 1, noteId = 10, pageNumber = 0))
        )
        val nonEmptyFolder = FolderEntity(path = "Physics", name = "Physics", parentPath = null)
        val emptyFolder = FolderEntity(path = "Archive", name = "Archive", parentPath = null)

        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                Column {
                    FolderCard(
                        folder = nonEmptyFolder,
                        isSelected = false,
                        onClick = {},
                        onLongClick = {},
                        noteCount = 2
                    )
                    FolderCard(
                        folder = emptyFolder,
                        isSelected = false,
                        onClick = {},
                        onLongClick = {},
                        noteCount = 0
                    )
                    NoteCard(
                        noteWithPages = note,
                        isSelected = false,
                        onClick = {},
                        onLongClick = {},
                        folderBadge = "Physics"
                    )
                }
            }
        }

        composeRule.onNodeWithText("2 notes").assertIsDisplayed()
        composeRule.onNodeWithText("Empty").assertIsDisplayed()
        composeRule.onNodeWithText("Thermodynamics").assertIsDisplayed()
        composeRule.onAllNodesWithText("Physics").assertCountEquals(2)
    }

    @Test
    fun compactPagesSidebarAndFrostedGlassSurfaceRenderWithAndWithoutHazeState() {
        val pages = listOf(PageEntity(pageId = 1, noteId = 1, pageNumber = 0))

        composeRule.setContent {
            val hazeState = rememberHazeState()
            PixelNotesTheme(dynamicColor = false) {
                Box {
                    Box(modifier = Modifier.size(300.dp).hazeSource(hazeState))
                    Row {
                        PagesSidebar(
                            pages = pages,
                            activePageIndex = 0,
                            hasCopiedPage = false,
                            onSelectPage = {},
                            onAddPage = {},
                            onInsertPageBefore = {},
                            onInsertPageAfter = {},
                            onCopyPage = {},
                            onPastePageAfter = {},
                            onDuplicatePage = {},
                            onMovePage = { _, _ -> },
                            onUpdatePagePaperStyle = { _, _ -> },
                            onClearPage = {},
                            onDeletePage = {},
                            onCollapse = {},
                            sidebarWidth = 156.dp,
                            hazeState = hazeState
                        )
                        Column {
                            FrostedGlassSurface(
                                hazeState = hazeState,
                                shape = RoundedCornerShape(16.dp),
                                tone = GlassSurfaceTone.PRIMARY_TINT
                            ) {
                                Text("Glass with haze", modifier = Modifier.padding(8.dp))
                            }
                            FrostedGlassSurface(
                                hazeState = null,
                                shape = RoundedCornerShape(16.dp),
                                tone = GlassSurfaceTone.STANDARD
                            ) {
                                Text("Glass fallback", modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Pages (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Glass with haze").assertIsDisplayed()
        composeRule.onNodeWithText("Glass fallback").assertIsDisplayed()
    }
}
