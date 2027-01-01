package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EntryType
import com.example.data.model.FolderItemEntity
import com.example.data.model.SearchFilter
import com.example.data.model.formatFileSize
import com.example.data.model.formatShortTurkishDate
import com.example.ui.components.EmptyEditorialState
import com.example.ui.components.ItemListRow
import com.example.ui.viewmodel.KlasorUiState
import java.io.File

@Composable
fun SearchRecentScreen(
    state: KlasorUiState,
    getBackingFile: (FolderItemEntity) -> File?,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onItemClick: (FolderItemEntity) -> Unit,
    onTogglePin: (FolderItemEntity) -> Unit,
    onEditOrRename: (FolderItemEntity) -> Unit,
    onMoveItem: (FolderItemEntity) -> Unit,
    onShareItem: (FolderItemEntity) -> Unit,
    onExportItem: (FolderItemEntity) -> Unit,
    onDeleteItem: (FolderItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFiltering = state.searchQuery.isNotBlank() || state.searchFilter != SearchFilter.ALL
    val displayList = if (isFiltering) state.searchResults else state.recentItems

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag("search_input")
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(SearchFilter.entries, key = { it.name }) { filter ->
                val selected = state.searchFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.labelTr) },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("filter_${filter.name}")
                )
            }
        }

        if (displayList.isEmpty()) {
            EmptyEditorialState(
                title = stringResource(
                    if (isFiltering) R.string.empty_search_title else R.string.empty_recent_title
                ),
                subtitle = stringResource(
                    if (isFiltering) R.string.empty_search_subtitle else R.string.empty_recent_subtitle
                ),
                showIllustration = false,
                fallbackIcon = if (isFiltering) Icons.Rounded.SearchOff else Icons.Rounded.History
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "header") {
                    Text(
                        text = stringResource(
                            if (isFiltering) R.string.section_results else R.string.section_recent
                        ) + " (${displayList.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                items(displayList, key = { "sr_${it.id}" }) { item ->
                    val location = item.parentId?.let { state.folderPathLabels[it] } ?: "Ana Klasör"
                    val subtitle = buildString {
                        append(location)
                        if (item.type != EntryType.FOLDER) {
                            append(" · ${formatFileSize(item.sizeBytes)}")
                        }
                        append(" · ${formatShortTurkishDate(item.updatedAt)}")
                    }
                    ItemListRow(
                        item = item,
                        subtitle = subtitle,
                        backingFile = getBackingFile(item),
                        onClick = { onItemClick(item) },
                        onTogglePin = { onTogglePin(item) },
                        onEditOrRename = { onEditOrRename(item) },
                        onMove = { onMoveItem(item) },
                        onShare = if (item.type != EntryType.FOLDER) ({ onShareItem(item) }) else null,
                        onExport = if (item.type != EntryType.FOLDER) ({ onExportItem(item) }) else null,
                        onDelete = { onDeleteItem(item) }
                    )
                }
            }
        }
    }
}
