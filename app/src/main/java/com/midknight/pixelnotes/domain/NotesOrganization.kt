package com.midknight.pixelnotes.domain

import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteWithPages

fun countNotesInFolder(notes: List<NoteWithPages>, folderPath: String): Int {
    if (folderPath.isBlank()) return 0
    val prefix = "$folderPath/"
    return notes.count { noteWP ->
        !noteWP.note.inTrash &&
            (noteWP.note.folder == folderPath || noteWP.note.folder.startsWith(prefix))
    }
}

fun isNoteInCustomFolder(note: Note): Boolean {
    return note.folder.isNotBlank() && note.folder != "General"
}

fun filterDisplayedNotes(
    notes: List<NoteWithPages>,
    currentFolder: String,
    searchQuery: String,
    unfiledOnlyInAllNotes: Boolean
): List<NoteWithPages> {
    return notes.filter { noteWP ->
        val matchesFolder = when (currentFolder) {
            "Trash" -> noteWP.note.inTrash
            "All Notes" -> !noteWP.note.inTrash &&
                (!unfiledOnlyInAllNotes || searchQuery.isNotBlank() || !isNoteInCustomFolder(noteWP.note))
            else -> !noteWP.note.inTrash && noteWP.note.folder == currentFolder
        }
        matchesFolder && noteWP.note.title.contains(searchQuery, ignoreCase = true)
    }
}

fun folderBadgeLabelForAllNotes(noteFolder: String, currentFolder: String): String? {
    if (currentFolder != "All Notes") return null
    if (noteFolder.isBlank() || noteFolder == "General") return null
    return noteFolder.substringAfterLast("/").takeIf { it.isNotBlank() }
}
