package com.midknight.pixelnotes.ui

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.midknight.pixelnotes.data.CustomFont
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteDao
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.domain.ImageData
import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.ui.viewmodels.NotesViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotesViewModelSaveTest {
    @Test
    fun saveImmediatelyFollowedByCloseInsertsOnlyOneNote() {
        val dao = FakeNoteDao(insertDelayMs = 80L)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = NotesViewModel(dao, context)

        viewModel.openNoteForEditing(null, isInfinite = false)
        viewModel.addStrokeToPage(
            0,
            StrokeData(listOf(PointData(10f, 10f), PointData(50f, 50f)), -16777216, 6f)
        )
        viewModel.selectedImages.add(
            ImageData(x = 20f, y = 20f, width = 300f, height = 300f, uri = "internal://sample.jpg")
        )
        viewModel.selectionPageIndex = 0

        viewModel.saveCurrentNote("Dec 25, 2026")
        viewModel.closeEditing()
        pumpMainUntilIdle(viewModel)

        assertEquals(1, dao.insertedNotes.size)
        val savedNoteId = dao.insertedNotes.first().id
        val savedPages = dao.savedPagesByNoteId[savedNoteId].orEmpty()
        assertEquals(1, savedPages.size)
        assertEquals(1, savedPages.first().drawingData.size)
        assertEquals(1, savedPages.first().imageData.size)
    }

    @Test
    fun doubleNavigateBackOnNewNoteInsertsOnlyOnce() {
        val dao = FakeNoteDao(insertDelayMs = 50L)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = NotesViewModel(dao, context)

        viewModel.openNoteForEditing(null, isInfinite = false)
        viewModel.addStrokeToPage(
            0,
            StrokeData(listOf(PointData(1f, 2f), PointData(20f, 30f)), -16777216, 5f)
        )

        assertTrue(viewModel.navigateBack())
        viewModel.navigateBack()
        pumpMainUntilIdle(viewModel)

        assertEquals(1, dao.insertedNotes.size)
    }

    @Test
    fun editingExistingNoteUpdatesWithoutInserting() {
        val dao = FakeNoteDao()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = NotesViewModel(dao, context)
        val existing = NoteWithPages(
            note = Note(id = 7, title = "Existing", content = "", date = "Dec 20"),
            pages = listOf(PageEntity(pageId = 1, noteId = 7, pageNumber = 0))
        )

        viewModel.openNoteForEditing(existing, isInfinite = false)
        viewModel.currentTitle = "Updated Title"
        viewModel.closeEditing()
        pumpMainUntilIdle(viewModel)

        assertEquals(0, dao.insertedNotes.size)
        assertEquals(1, dao.updatedNotes.size)
        assertEquals(7, dao.updatedNotes.first().id)
        assertEquals("Updated Title", dao.updatedNotes.first().title)
    }

    @Test
    fun closingBlankNewNoteDoesNotInsert() {
        val dao = FakeNoteDao()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = NotesViewModel(dao, context)

        viewModel.openNoteForEditing(null, isInfinite = false)
        viewModel.closeEditing()
        pumpMainUntilIdle(viewModel)

        assertEquals(0, dao.insertedNotes.size)
        assertEquals(0, dao.updatedNotes.size)
    }

    @Test
    fun closingAudioOnlyNewNoteSavesNote() {
        val dao = FakeNoteDao()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = NotesViewModel(dao, context)

        viewModel.openNoteForEditing(null, isInfinite = false)
        viewModel.currentPages[0] = viewModel.currentPages[0].copy(
            audioData = listOf(AudioData(id = "a1", uri = "/tmp/a.m4a", x = 0f, y = 0f, durationMs = 4000L))
        )
        viewModel.closeEditing()
        pumpMainUntilIdle(viewModel)

        assertEquals(1, dao.insertedNotes.size)
    }

    private fun pumpMainUntilIdle(viewModel: NotesViewModel, timeoutMs: Long = 5_000L) {
        val deadline = System.currentTimeMillis() + timeoutMs
        val mainLooper = shadowOf(Looper.getMainLooper())
        while (viewModel.hasActiveSaveJob() && System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            Thread.sleep(10L)
        }
        mainLooper.idle()
        assertTrue("Timed out waiting for save job", !viewModel.hasActiveSaveJob())
    }

    private class FakeNoteDao(
        private val insertDelayMs: Long = 0L
    ) : NoteDao() {
        val insertedNotes = mutableListOf<Note>()
        val updatedNotes = mutableListOf<Note>()
        val savedPagesByNoteId = mutableMapOf<Int, List<PageEntity>>()
        private var nextId = 1

        override fun getAllNotesWithPages(): Flow<List<NoteWithPages>> = MutableStateFlow(emptyList())

        override suspend fun insertNote(note: Note): Long {
            if (insertDelayMs > 0L) delay(insertDelayMs)
            val assignedId = nextId++
            insertedNotes.add(note.copy(id = assignedId))
            return assignedId.toLong()
        }

        override suspend fun updateNote(note: Note): Int {
            updatedNotes.add(note)
            return 1
        }

        override suspend fun deleteNote(note: Note): Int = 1
        override suspend fun insertPage(page: PageEntity): Long = 1L
        override suspend fun insertPages(pages: List<PageEntity>): List<Long> = pages.map { 1L }
        override suspend fun updatePage(page: PageEntity): Int = 1
        override suspend fun deletePage(page: PageEntity): Int = 1

        override suspend fun deletePagesByNoteId(noteId: Int): Int {
            savedPagesByNoteId.remove(noteId)
            return 1
        }

        override suspend fun updatePagesAtomic(noteId: Int, pages: List<PageEntity>) {
            savedPagesByNoteId[noteId] = pages
        }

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
