package com.midknight.pixelnotes.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.midknight.pixelnotes.data.CustomFont
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteDao
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.ImageData
import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.domain.TextData
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotesViewModelPagesTest {

    private fun createViewModelWithPages(vararg pages: PageEntity): NotesViewModel {
        val dao = PagesTestNoteDao()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = NotesViewModel(dao, context)
        vm.openNoteForEditing(
            NoteWithPages(
                note = Note(id = 42, title = "Pages Note", content = "", date = "Dec 25"),
                pages = pages.toList()
            ),
            isInfinite = false
        )
        return vm
    }

    @Test
    fun insertPageAtShiftsIndicesAndNormalizesPageNumbers() {
        val vm = createViewModelWithPages(
            PageEntity(pageId = 1, noteId = 42, pageNumber = 0, paperStyle = 1),
            PageEntity(pageId = 2, noteId = 42, pageNumber = 1, paperStyle = 2)
        )
        val stroke = StrokeData(listOf(PointData(10f, 10f), PointData(40f, 40f)), -16777216, 6f)
        vm.addStrokeToPage(1, stroke)

        vm.insertPageAt(1, inheritFromIndex = 0)
        assertEquals(3, vm.currentPages.size)
        assertEquals(1, vm.activePageIndex)
        assertEquals(listOf(0, 1, 2), vm.currentPages.map { it.pageNumber })
        assertEquals(1, vm.currentPages[1].paperStyle)

        vm.undo()
        assertTrue(vm.currentPages[2].drawingData.isEmpty())
        vm.redo()
        assertEquals(1, vm.currentPages[2].drawingData.size)
    }

    @Test
    fun copyPasteAndDuplicateCreateIsolatedDeepCopies() {
        val stroke = StrokeData(listOf(PointData(5f, 5f), PointData(25f, 25f)), -16777216, 5f)
        val text = TextData(
            id = "text-orig",
            x = 10f,
            y = 20f,
            text = "Hello",
            fontSize = 30f,
            colorArgb = -16777216,
            fontName = "Default"
        )
        val image = ImageData(id = "img-orig", x = 15f, y = 25f, width = 100f, height = 100f, uri = "internal://a.jpg")
        val vm = createViewModelWithPages(
            PageEntity(
                pageId = 1,
                noteId = 42,
                pageNumber = 0,
                drawingData = listOf(stroke),
                textData = listOf(text),
                imageData = listOf(image),
                paperStyle = 3
            )
        )

        assertFalse(vm.pastePageAfter(0))
        vm.copyPageAt(0)
        assertTrue(vm.hasCopiedPage)
        assertTrue(vm.pastePageAfter(0))
        assertEquals(2, vm.currentPages.size)
        assertEquals(3, vm.currentPages[1].paperStyle)
        assertNotEquals("text-orig", vm.currentPages[1].textData.first().id)
        assertNotEquals("img-orig", vm.currentPages[1].imageData.first().id)

        vm.duplicatePageAt(1)
        assertEquals(3, vm.currentPages.size)
        assertNotEquals(
            vm.currentPages[1].textData.first().id,
            vm.currentPages[2].textData.first().id
        )
        assertEquals(listOf(0, 1, 2), vm.currentPages.map { it.pageNumber })
    }

    @Test
    fun clearPageAtIsFullyUndoable() {
        val stroke = StrokeData(listOf(PointData(5f, 5f), PointData(50f, 50f)), -16777216, 5f)
        val text = TextData(
            id = "t1",
            x = 10f,
            y = 20f,
            text = "Keep me",
            fontSize = 30f,
            colorArgb = -16777216,
            fontName = "Default"
        )
        val vm = createViewModelWithPages(
            PageEntity(
                pageId = 1,
                noteId = 42,
                pageNumber = 0,
                drawingData = listOf(stroke),
                textData = listOf(text)
            )
        )

        vm.clearPageAt(0)
        assertTrue(vm.currentPages[0].drawingData.isEmpty())
        assertTrue(vm.currentPages[0].textData.isEmpty())

        vm.undo()
        assertEquals(1, vm.currentPages[0].drawingData.size)
        assertEquals(1, vm.currentPages[0].textData.size)
    }

    @Test
    fun movePageAndDeletePageRemapUndoStackAndProtectLastPage() {
        val vm = createViewModelWithPages(
            PageEntity(pageId = 1, noteId = 42, pageNumber = 0, paperStyle = 0),
            PageEntity(pageId = 2, noteId = 42, pageNumber = 1, paperStyle = 1),
            PageEntity(pageId = 3, noteId = 42, pageNumber = 2, paperStyle = 2)
        )
        val s1 = StrokeData(listOf(PointData(1f, 1f), PointData(9f, 9f)), -16777216, 4f)
        val s2 = StrokeData(listOf(PointData(2f, 2f), PointData(8f, 8f)), -65536, 4f)
        vm.addStrokeToPage(0, s1)
        vm.addStrokeToPage(2, s2)

        vm.movePage(fromIndex = 2, toIndex = 0)
        assertEquals(listOf(2, 0, 1), vm.currentPages.map { it.paperStyle })
        assertEquals(listOf(0, 1, 2), vm.currentPages.map { it.pageNumber })

        vm.undo()
        assertTrue(vm.currentPages[0].drawingData.isEmpty())
        assertEquals(1, vm.currentPages[1].drawingData.size)

        vm.deletePageAt(0)
        assertEquals(2, vm.currentPages.size)
        vm.undo()
        assertTrue(vm.currentPages[0].drawingData.isEmpty())

        vm.deletePageAt(0)
        assertEquals(1, vm.currentPages.size)
        vm.deletePageAt(0)
        assertEquals(1, vm.currentPages.size)
    }

    private class PagesTestNoteDao : NoteDao() {
        override fun getAllNotesWithPages(): Flow<List<NoteWithPages>> = MutableStateFlow(emptyList())
        override suspend fun insertNote(note: Note): Long = 1L
        override suspend fun updateNote(note: Note): Int = 1
        override suspend fun deleteNote(note: Note): Int = 1
        override suspend fun insertPage(page: PageEntity): Long = 1L
        override suspend fun insertPages(pages: List<PageEntity>): List<Long> = pages.map { 1L }
        override suspend fun updatePage(page: PageEntity): Int = 1
        override suspend fun deletePage(page: PageEntity): Int = 1
        override suspend fun deletePagesByNoteId(noteId: Int): Int = 1
        override suspend fun updatePagesAtomic(noteId: Int, pages: List<PageEntity>) = Unit
        override suspend fun getNoteBySyncId(syncId: String): Note? = null
        override suspend fun getNoteWithPagesBySyncId(syncId: String): NoteWithPages? = null
        override fun getAllFolders(): Flow<List<FolderEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAllFoldersSync(): List<FolderEntity> = emptyList()
        override suspend fun insertFolder(folder: FolderEntity): Long = 1L
        override suspend fun renameFoldersCascade(oldPath: String, newPath: String, newName: String): Int = 1
        override suspend fun renameNotesFolderCascade(oldPath: String, newPath: String): Int = 1
        override suspend fun deleteFolderCascade(path: String): Int = 1
        override suspend fun trashNotesInFolderCascade(path: String): Int = 1
        override suspend fun getNotesWithPagesSync(): List<NoteWithPages> = emptyList()
        override suspend fun getTrashedNotesSync(): List<NoteWithPages> = emptyList()
        override suspend fun deleteFolder(folder: FolderEntity): Int = 1
        override fun getAllCustomFonts(): Flow<List<CustomFont>> = MutableStateFlow(emptyList())
        override suspend fun getAllCustomFontsSync(): List<CustomFont> = emptyList()
        override suspend fun insertCustomFont(font: CustomFont): Long = 1L
        override suspend fun deleteCustomFont(font: CustomFont): Int = 1
        override suspend fun getLastUpdatedTimestamp(): Long? = null
    }
}
