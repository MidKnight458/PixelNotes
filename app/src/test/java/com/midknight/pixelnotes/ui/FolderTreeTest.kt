package com.midknight.pixelnotes.ui

import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.ui.components.buildFolderTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderTreeTest {
    @Test
    fun buildsNestedHierarchyProperly() {
        val folders = listOf(
            FolderEntity(path = "School", name = "School", parentPath = null),
            FolderEntity(path = "School/Math", name = "Math", parentPath = "School"),
            FolderEntity(path = "School/Math/Calculus", name = "Calculus", parentPath = "School/Math"),
            FolderEntity(path = "Personal", name = "Personal", parentPath = null)
        )
        val tree = buildFolderTree(folders)
        assertEquals(2, tree.size)
        val school = tree.first { it.folder.name == "School" }
        assertEquals(1, school.children.size)
        assertEquals("Math", school.children[0].folder.name)
        assertEquals("Calculus", school.children[0].children[0].folder.name)
    }

    @Test
    fun returnsEmptyListForEmptyInput() {
        assertTrue(buildFolderTree(emptyList()).isEmpty())
    }
}
