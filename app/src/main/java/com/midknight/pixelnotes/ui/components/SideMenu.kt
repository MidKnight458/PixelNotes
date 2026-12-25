package com.midknight.pixelnotes.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInbox
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.domain.HapticManager

data class FolderNode(val folder: FolderEntity, val children: List<FolderNode>)

fun buildFolderTree(folders: List<FolderEntity>): List<FolderNode> {
    val map = folders.groupBy { it.parentPath }
    fun getChildren(parentPath: String?): List<FolderNode> {
        return map[parentPath]?.map { FolderNode(it, getChildren(it.path)) } ?: emptyList()
    }
    return getChildren(null)
}

@Composable
fun SideMenu(
    currentFolder: String,
    folders: List<FolderEntity>,
    onFolderSelected: (String) -> Unit,
    onSettingsSelected: () -> Unit,
    onCreateFolder: (String, String?) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    val tree = remember(folders) { buildFolderTree(folders) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var targetParentPath by remember { mutableStateOf<String?>(null) }
    var newFolderName by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var folderToRenamePath by remember { mutableStateOf<String?>(null) }
    var folderRenameValue by remember { mutableStateOf("") }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var folderToDeletePath by remember { mutableStateOf<String?>(null) }
    var folderToDeleteName by remember { mutableStateOf("") }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Create",
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolder(newFolderName.trim(), targetParentPath)
                        }
                        showCreateDialog = false
                        newFolderName = ""
                    },
                    enabled = newFolderName.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(
                    value = folderRenameValue,
                    onValueChange = { folderRenameValue = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                ExpressiveButton(
                    text = "Save",
                    onClick = {
                        if (folderRenameValue.isNotBlank() && folderToRenamePath != null) {
                            onRenameFolder(folderToRenamePath!!, folderRenameValue.trim())
                        }
                        showRenameDialog = false
                    },
                    enabled = folderRenameValue.isNotBlank(),
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete Folder") },
            text = { Text("Delete '$folderToDeleteName' and move its notes to Trash?") },
            confirmButton = {
                ExpressiveButton(
                    text = "Delete",
                    onClick = {
                        folderToDeletePath?.let { onDeleteFolder(it) }
                        showDeleteConfirmDialog = false
                        folderToDeletePath = null
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    isSquareEdge = true
                )
            },
            dismissButton = {
                TextButton(onClick = { haptic.click(); showDeleteConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(300.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Pixel Notes",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ExpressiveIconButton(
                icon = Icons.Rounded.CreateNewFolder,
                contentDescription = "New Folder",
                tooltip = "New Folder",
                onClick = {
                    targetParentPath = null
                    newFolderName = ""
                    showCreateDialog = true
                },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                NavigationDrawerItem(
                    label = { Text("All Notes", style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.Rounded.AllInbox, contentDescription = null) },
                    selected = currentFolder == "All Notes",
                    onClick = {
                        haptic.click()
                        onFolderSelected("All Notes")
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }

            item {
                Text(
                    text = "Folders",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 6.dp)
                )
            }

            items(tree, key = { it.folder.path }) { node ->
                FolderTreeNode(
                    node = node,
                    currentFolder = currentFolder,
                    depth = 0,
                    onFolderSelected = onFolderSelected,
                    onAddSubfolder = { path ->
                        targetParentPath = path
                        newFolderName = ""
                        showCreateDialog = true
                    },
                    onRename = { path, name ->
                        folderToRenamePath = path
                        folderRenameValue = name
                        showRenameDialog = true
                    },
                    onDelete = { path ->
                        val folder = folders.find { it.path == path }
                        folderToDeletePath = path
                        folderToDeleteName = folder?.name ?: ""
                        showDeleteConfirmDialog = true
                    },
                    haptic = haptic
                )
            }

            item {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }

            item {
                NavigationDrawerItem(
                    label = { Text("Trash", style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                    selected = currentFolder == "Trash",
                    onClick = {
                        haptic.click()
                        onFolderSelected("Trash")
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }

            item {
                NavigationDrawerItem(
                    label = { Text("Settings", style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    selected = false,
                    onClick = {
                        haptic.click()
                        onSettingsSelected()
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
        }
    }
}

@Composable
private fun FolderTreeNode(
    node: FolderNode,
    currentFolder: String,
    depth: Int,
    onFolderSelected: (String) -> Unit,
    onAddSubfolder: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    haptic: HapticManager
) {
    var isExpanded by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val hasChildren = node.children.isNotEmpty()
    val icon: ImageVector = Icons.Rounded.Folder

    Box(modifier = Modifier.padding(start = (depth * 16).dp)) {
        DrawerFolderRow(
            label = node.folder.name,
            icon = icon,
            selected = currentFolder == node.folder.path,
            hasChildren = hasChildren,
            isExpanded = isExpanded,
            onToggleExpand = {
                haptic.tick()
                isExpanded = !isExpanded
            },
            onClick = {
                haptic.click()
                onFolderSelected(node.folder.path)
            },
            onLongClick = {
                haptic.selection()
                showMenu = true
            },
            onAddSubfolder = { onAddSubfolder(node.folder.path) }
        )
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("New Subfolder") },
                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                onClick = {
                    haptic.click()
                    showMenu = false
                    onAddSubfolder(node.folder.path)
                }
            )
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = {
                    haptic.click()
                    showMenu = false
                    onRename(node.folder.path, node.folder.name)
                }
            )
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = {
                    haptic.heavyClick()
                    showMenu = false
                    onDelete(node.folder.path)
                }
            )
        }
    }

    AnimatedVisibility(visible = isExpanded) {
        Column {
            node.children.forEach { childNode ->
                FolderTreeNode(
                    node = childNode,
                    currentFolder = currentFolder,
                    depth = depth + 1,
                    onFolderSelected = onFolderSelected,
                    onAddSubfolder = onAddSubfolder,
                    onRename = onRename,
                    onDelete = onDelete,
                    haptic = haptic
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerFolderRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    hasChildren: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAddSubfolder: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            )
        },
        icon = {
            if (hasChildren) {
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Rounded.KeyboardArrowDown
                    } else {
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight
                    },
                    contentDescription = if (isExpanded) "Collapse folder" else "Expand folder",
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClick = onToggleExpand)
                )
            } else {
                Icon(imageVector = icon, contentDescription = null)
            }
        },
        badge = {
            ExpressiveIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Add subfolder to $label",
                onClick = onAddSubfolder,
                size = 32.dp,
                iconSize = 18.dp,
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
    )
}
