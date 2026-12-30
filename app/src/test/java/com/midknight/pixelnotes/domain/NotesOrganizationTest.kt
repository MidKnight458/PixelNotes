package com.midknight.pixelnotes.domain

import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteWithPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotesOrganizationTest {
    private fun note(id: Int, title: String, folder: String, inTrash: Boolean = false): NoteWithPages {
        return NoteWithPages(
            note = Note(
                id = id,
                title = title,
                content = "",
                date = "Dec 30",
                folder = folder,
                inTrash = inTrash
            ),
            pages = emptyList()
        )
    }

    @Test
    fun countNotesInFolderIncludesSubfoldersAndExcludesTrash() {
        val notes = listOf(
            note(1, "Algebra", "School"),
            note(2, "Calculus", "School/Math"),
            note(3, "Dropped", "School/Math", inTrash = true),
            note(4, "Budget", "Personal"),
            note(5, "Schooling Guide", "Schooling")
        )

        assertEquals(2, countNotesInFolder(notes, "School"))
        assertEquals(1, countNotesInFolder(notes, "School/Math"))
        assertEquals(1, countNotesInFolder(notes, "Personal"))
        assertEquals(0, countNotesInFolder(notes, "Empty"))
    }

    @Test
    fun filterDisplayedNotesRespectsUnfiledToggleFolderTrashAndSearch() {
        val notes = listOf(
            note(1, "Loose Note", "General"),
            note(2, "Blank Folder Note", ""),
            note(3, "Filed Note", "Physics"),
            note(4, "Trashed Physics", "Physics", inTrash = true)
        )

        assertEquals(
            listOf(1, 2, 3),
            filterDisplayedNotes(notes, "All Notes", "", unfiledOnlyInAllNotes = false).map { it.note.id }
        )
        assertEquals(
            listOf(1, 2),
            filterDisplayedNotes(notes, "All Notes", "", unfiledOnlyInAllNotes = true).map { it.note.id }
        )
        assertEquals(
            listOf(3),
            filterDisplayedNotes(notes, "All Notes", "Filed", unfiledOnlyInAllNotes = true).map { it.note.id }
        )
        assertEquals(
            listOf(3),
            filterDisplayedNotes(notes, "Physics", "", unfiledOnlyInAllNotes = false).map { it.note.id }
        )
        assertEquals(
            listOf(4),
            filterDisplayedNotes(notes, "Trash", "", unfiledOnlyInAllNotes = false).map { it.note.id }
        )
    }

    @Test
    fun folderBadgeLabelShowsLeafNameOnlyInAllNotesForCustomFolders() {
        assertEquals("Physics", folderBadgeLabelForAllNotes("School/Physics", "All Notes"))
        assertEquals("Work", folderBadgeLabelForAllNotes("Work", "All Notes"))
        assertNull(folderBadgeLabelForAllNotes("General", "All Notes"))
        assertNull(folderBadgeLabelForAllNotes("", "All Notes"))
        assertNull(folderBadgeLabelForAllNotes("School/Physics", "School/Physics"))
        assertNull(folderBadgeLabelForAllNotes("Physics", "Trash"))
    }
}
