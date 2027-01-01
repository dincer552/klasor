package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EntryType
import com.example.data.model.FolderItemEntity
import com.example.data.model.formatFileSize
import com.example.data.model.formatShortTurkishDate
import com.example.ui.components.BreadcrumbBar
import com.example.ui.components.EmptyEditorialState
import com.example.ui.components.FileGridCard
import com.example.ui.components.FolderGridCard
import com.example.ui.components.ItemListRow
import com.example.ui.components.ItemThumbnailOrIcon
import com.example.ui.components.StorageHeroCard
import com.example.ui.viewmodel.KlasorUiState
import java.io.File

@Composable
fun ExplorerScreen(
    state: KlasorUiState,
    getBackingFile: (FolderItemEntity) -> File?,
    onBreadcrumbClick: (Long?) -> Unit,
    onItemClick: (FolderItemEntity) -> Unit,
    onTogglePin: (FolderItemEntity) -> Unit,
    onEditFolder: (FolderItemEntity) -> Unit,
    onRenameFile: (FolderItemEntity) -> Unit,
    onMoveItem: (FolderItemEntity) -> Unit,
    onShareItem: (FolderItemEntity) -> Unit,
    onExportItem: (FolderItemEntity) -> Unit,
    onDeleteItem: (FolderItemEntity) -> Unit,
    onToggleGridView: () -> Unit,
    onOpenSortSheet: () -> Unit,
    onQuickCreateFolder: () -> Unit,
    onQuickImportPhoto: () -> Unit,
    onQuickImportFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRoot = state.currentFolderId == null
    val isEmpty = state.foldersInCurrent.isEmpty() && state.filesInCurrent.isEmpty()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 158.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("explorer_grid"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.isImporting) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "importing_indicator") {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        }

        // Breadcrumbs when inside a nested folder (or always accessible on root)
        if (!isRoot) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "breadcrumbs") {
                BreadcrumbBar(
                    segments = state.breadcrumbs,
                    onSegmentClick = onBreadcrumbClick
                )
            }
        }

        // Hero storage card on root screen
        if (isRoot) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "hero_card") {
                StorageHeroCard(summary = state.storageSummary)
            }

            // Quick tactile action chips
            item(span = { GridItemSpan(maxLineSpan) }, key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactQuickTile(
                        icon = Icons.Rounded.CreateNewFolder,
                        label = "Klasör",
                        onClick = onQuickCreateFolder,
                        tag = "chip_new_folder",
                        modifier = Modifier.weight(1f)
                    )
                    CompactQuickTile(
                        icon = Icons.Rounded.PhotoLibrary,
                        label = "Fotoğraf",
                        onClick = onQuickImportPhoto,
                        tag = "chip_import_photo",
                        modifier = Modifier.weight(1f)
                    )
                    CompactQuickTile(
                        icon = Icons.Rounded.AttachFile,
                        label = "Dosya",
                        onClick = onQuickImportFile,
                        tag = "chip_import_file",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Pinned favorites strip (on root when any exist)
        if (isRoot && state.pinnedItems.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "pinned_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.section_favorites),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "pinned_strip") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.pinnedItems, key = { "pin_${it.id}" }) { item ->
                        PinnedItemChip(
                            item = item,
                            backingFile = getBackingFile(item),
                            onClick = { onItemClick(item) }
                        )
                    }
                }
            }
        }

        // Toolbar row: current folder label / count + sort & view toggle
        if (!isEmpty) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "toolbar_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${state.foldersInCurrent.size + state.filesInCurrent.size} öğe · ${state.sortOption.labelTr}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenSortSheet,
                            modifier = Modifier.testTag("sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = stringResource(R.string.action_sort),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onToggleGridView,
                            modifier = Modifier.testTag("view_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (state.isGridView) Icons.AutoMirrored.Rounded.ViewList
                                else Icons.Rounded.GridView,
                                contentDescription = stringResource(
                                    if (state.isGridView) R.string.action_list_view else R.string.action_grid_view
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (isEmpty && state.isReady) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                EmptyEditorialState(
                    title = stringResource(
                        if (isRoot) R.string.empty_root_title else R.string.empty_folder_title
                    ),
                    subtitle = stringResource(
                        if (isRoot) R.string.empty_root_subtitle else R.string.empty_folder_subtitle
                    ),
                    showIllustration = true
                )
            }
        }

        // Folders Section
        if (state.foldersInCurrent.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "folders_label") {
                Text(
                    text = stringResource(R.string.section_folders),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (state.isGridView) {
                items(state.foldersInCurrent, key = { "folder_${it.id}" }) { folder ->
                    FolderGridCard(
                        item = folder,
                        childCount = state.childCounts[folder.id] ?: 0,
                        folderSize = state.folderSizes[folder.id] ?: 0L,
                        onClick = { onItemClick(folder) },
                        onTogglePin = { onTogglePin(folder) },
                        onEdit = { onEditFolder(folder) },
                        onMove = { onMoveItem(folder) },
                        onDelete = { onDeleteItem(folder) }
                    )
                }
            } else {
                items(
                    items = state.foldersInCurrent,
                    span = { GridItemSpan(maxLineSpan) },
                    key = { "folder_row_${it.id}" }
                ) { folder ->
                    val count = state.childCounts[folder.id] ?: 0
                    val size = state.folderSizes[folder.id] ?: 0L
                    val subtitle = buildString {
                        append(if (count == 0) "Boş klasör" else "$count öğe")
                        if (size > 0L) append(" · ${formatFileSize(size)}")
                        if (folder.description.isNotBlank()) append(" · ${folder.description}")
                    }
                    ItemListRow(
                        item = folder,
                        subtitle = subtitle,
                        backingFile = null,
                        onClick = { onItemClick(folder) },
                        onTogglePin = { onTogglePin(folder) },
                        onEditOrRename = { onEditFolder(folder) },
                        onMove = { onMoveItem(folder) },
                        onShare = null,
                        onExport = null,
                        onDelete = { onDeleteItem(folder) }
                    )
                }
            }
        }

        // Files Section
        if (state.filesInCurrent.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "files_label") {
                Text(
                    text = stringResource(R.string.section_files),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = if (state.foldersInCurrent.isNotEmpty()) 6.dp else 0.dp)
                )
            }
            if (state.isGridView) {
                items(state.filesInCurrent, key = { "file_${it.id}" }) { fileItem ->
                    FileGridCard(
                        item = fileItem,
                        backingFile = getBackingFile(fileItem),
                        onClick = { onItemClick(fileItem) },
                        onTogglePin = { onTogglePin(fileItem) },
                        onRename = { onRenameFile(fileItem) },
                        onMove = { onMoveItem(fileItem) },
                        onShare = { onShareItem(fileItem) },
                        onExport = { onExportItem(fileItem) },
                        onDelete = { onDeleteItem(fileItem) }
                    )
                }
            } else {
                items(
                    items = state.filesInCurrent,
                    span = { GridItemSpan(maxLineSpan) },
                    key = { "file_row_${it.id}" }
                ) { fileItem ->
                    val subtitle = "${fileItem.type.labelTr} · ${formatFileSize(fileItem.sizeBytes)} · ${formatShortTurkishDate(fileItem.updatedAt)}"
                    ItemListRow(
                        item = fileItem,
                        subtitle = subtitle,
                        backingFile = getBackingFile(fileItem),
                        onClick = { onItemClick(fileItem) },
                        onTogglePin = { onTogglePin(fileItem) },
                        onEditOrRename = { onRenameFile(fileItem) },
                        onMove = { onMoveItem(fileItem) },
                        onShare = { onShareItem(fileItem) },
                        onExport = { onExportItem(fileItem) },
                        onDelete = { onDeleteItem(fileItem) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactQuickTile(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PinnedItemChip(
    item: FolderItemEntity,
    backingFile: File?,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .widthIn(min = 148.dp, max = 210.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ItemThumbnailOrIcon(item = item, backingFile = backingFile)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.type == EntryType.FOLDER) "Klasör" else formatFileSize(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
