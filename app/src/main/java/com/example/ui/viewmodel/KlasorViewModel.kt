package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppTab
import com.example.data.model.BreadcrumbSegment
import com.example.data.model.EntryType
import com.example.data.model.FolderItemEntity
import com.example.data.model.SearchFilter
import com.example.data.model.SortOption
import com.example.data.model.StorageSummary
import com.example.data.repository.FolderRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.Collator
import java.util.Locale

data class NoteEditorState(
    val noteId: Long? = null,
    val parentId: Long? = null,
    val initialTitle: String = "",
    val initialBody: String = "",
    val title: String = "",
    val body: String = ""
) {
    val hasChanges: Boolean
        get() = title != initialTitle || body != initialBody
}

sealed interface ActiveDialog {
    data object QuickCreate : ActiveDialog
    data object SortSheet : ActiveDialog
    data class CreateFolder(val parentId: Long?) : ActiveDialog
    data class EditFolder(val folder: FolderItemEntity) : ActiveDialog
    data class RenameFile(val item: FolderItemEntity) : ActiveDialog
    data class MoveItem(val item: FolderItemEntity, val excludedFolderIds: Set<Long>) : ActiveDialog
    data class ConfirmPermanentDelete(val item: FolderItemEntity) : ActiveDialog
    data object ConfirmEmptyTrash : ActiveDialog
}

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class OpenExternalFile(val uri: Uri, val mimeType: String, val name: String) : UiEvent
    data class ShareFile(val uri: Uri, val mimeType: String, val title: String) : UiEvent
    data class ShareText(val title: String, val text: String) : UiEvent
    data class RequestExport(val item: FolderItemEntity) : UiEvent
}

private data class LocalControlState(
    val currentTab: AppTab = AppTab.EXPLORER,
    val currentFolderId: Long? = null,
    val isGridView: Boolean = true,
    val sortOption: SortOption = SortOption.NAME_ASC,
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val activeDialog: ActiveDialog? = null,
    val noteEditor: NoteEditorState? = null,
    val viewingImage: FolderItemEntity? = null,
    val isImporting: Boolean = false
)

data class KlasorUiState(
    val isReady: Boolean = false,
    val currentTab: AppTab = AppTab.EXPLORER,
    val currentFolderId: Long? = null,
    val currentFolder: FolderItemEntity? = null,
    val breadcrumbs: List<BreadcrumbSegment> = listOf(BreadcrumbSegment(null, "Ana Klasör")),
    val foldersInCurrent: List<FolderItemEntity> = emptyList(),
    val filesInCurrent: List<FolderItemEntity> = emptyList(),
    val childCounts: Map<Long, Int> = emptyMap(),
    val folderSizes: Map<Long, Long> = emptyMap(),
    val pinnedItems: List<FolderItemEntity> = emptyList(),
    val allActiveFolders: List<FolderItemEntity> = emptyList(),
    val folderPathLabels: Map<Long, String> = emptyMap(),
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val searchResults: List<FolderItemEntity> = emptyList(),
    val recentItems: List<FolderItemEntity> = emptyList(),
    val trashedItems: List<FolderItemEntity> = emptyList(),
    val storageSummary: StorageSummary = StorageSummary(),
    val isGridView: Boolean = true,
    val sortOption: SortOption = SortOption.NAME_ASC,
    val activeDialog: ActiveDialog? = null,
    val noteEditor: NoteEditorState? = null,
    val viewingImage: FolderItemEntity? = null,
    val isImporting: Boolean = false
)

class KlasorViewModel(
    private val repository: FolderRepository
) : ViewModel() {

    private val turkishCollator = Collator.getInstance(Locale.forLanguageTag("tr-TR")).apply {
        strength = Collator.PRIMARY
    }

    private val controls = MutableStateFlow(LocalControlState())
    private val readyFlag = MutableStateFlow(false)
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.seedStarterFoldersIfNeeded()
            readyFlag.value = true
        }
    }

    val uiState: StateFlow<KlasorUiState> = combine(
        repository.allActive,
        repository.allTrashed,
        controls,
        readyFlag
    ) { activeRaw, trashedItems, ctrl, isReady ->
        buildUiState(activeRaw, trashedItems, ctrl, isReady)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = KlasorUiState()
    )

    private fun buildUiState(
        activeRaw: List<FolderItemEntity>,
        trashedItems: List<FolderItemEntity>,
        ctrl: LocalControlState,
        isReady: Boolean
    ): KlasorUiState {
        // Compute hidden descendants of trashed folders so restoring is lossless and views stay clean
        val hiddenIds = computeHiddenDescendantIds(activeRaw, trashedItems)
        val activeItems = if (hiddenIds.isEmpty()) activeRaw else activeRaw.filter { it.id !in hiddenIds }
        val activeById = activeItems.associateBy { it.id }

        val validFolderId = ctrl.currentFolderId?.takeIf { activeById[it]?.type == EntryType.FOLDER }
        val currentFolder = validFolderId?.let { activeById[it] }

        // Child counts and recursive folder sizes
        val childrenByParent = activeItems.groupBy { it.parentId }
        val childCounts = mutableMapOf<Long, Int>()
        val folderSizeCache = mutableMapOf<Long, Long>()

        fun computeFolderSize(folderId: Long, visiting: MutableSet<Long>): Long {
            folderSizeCache[folderId]?.let { return it }
            if (!visiting.add(folderId)) return 0L
            var sum = 0L
            val children = childrenByParent[folderId].orEmpty()
            for (child in children) {
                sum += if (child.type == EntryType.FOLDER) {
                    computeFolderSize(child.id, visiting)
                } else {
                    child.sizeBytes
                }
            }
            visiting.remove(folderId)
            folderSizeCache[folderId] = sum
            return sum
        }

        val allActiveFolders = activeItems
            .filter { it.type == EntryType.FOLDER }
            .sortedWith(compareBy(turkishCollator) { it.name })

        for (folder in allActiveFolders) {
            childCounts[folder.id] = childrenByParent[folder.id]?.size ?: 0
            computeFolderSize(folder.id, mutableSetOf())
        }

        // Breadcrumbs
        val breadcrumbs = mutableListOf<BreadcrumbSegment>()
        var cursor = currentFolder
        val seen = mutableSetOf<Long>()
        while (cursor != null && seen.add(cursor.id)) {
            breadcrumbs.add(0, BreadcrumbSegment(cursor.id, cursor.name))
            cursor = cursor.parentId?.let { activeById[it] }
        }
        breadcrumbs.add(0, BreadcrumbSegment(null, "Ana Klasör"))

        // Folder path labels for Search/Recent/Move dialog
        val folderPathLabels = mutableMapOf<Long, String>()
        for (folder in allActiveFolders) {
            val parts = mutableListOf<String>()
            var c: FolderItemEntity? = folder
            val visited = mutableSetOf<Long>()
            while (c != null && visited.add(c.id)) {
                parts.add(0, c.name)
                c = c.parentId?.let { activeById[it] }
            }
            folderPathLabels[folder.id] = parts.joinToString(" › ")
        }

        // Current folder contents
        val currentChildren = childrenByParent[validFolderId].orEmpty()
        val foldersInCurrent = sortItems(
            currentChildren.filter { it.type == EntryType.FOLDER },
            ctrl.sortOption,
            folderSizeCache
        )
        val filesInCurrent = sortItems(
            currentChildren.filter { it.type != EntryType.FOLDER },
            ctrl.sortOption,
            folderSizeCache
        )

        // Pinned items
        val pinnedItems = activeItems
            .filter { it.isPinned }
            .sortedWith(
                compareByDescending<FolderItemEntity> { it.type == EntryType.FOLDER }
                    .thenBy(turkishCollator) { it.name }
            )

        // Storage summary
        var imageBytes = 0L
        var docBytes = 0L
        var noteBytes = 0L
        var fileCount = 0
        for (item in activeItems) {
            when (item.type) {
                EntryType.FOLDER -> Unit
                EntryType.IMAGE -> {
                    imageBytes += item.sizeBytes
                    fileCount++
                }
                EntryType.NOTE -> {
                    noteBytes += item.sizeBytes
                    fileCount++
                }
                EntryType.DOCUMENT -> {
                    docBytes += item.sizeBytes
                    fileCount++
                }
            }
        }
        val storageSummary = StorageSummary(
            totalBytes = imageBytes + docBytes + noteBytes,
            folderCount = allActiveFolders.size,
            fileCount = fileCount,
            imageBytes = imageBytes,
            documentBytes = docBytes,
            noteBytes = noteBytes
        )

        // Search & Filter
        val query = ctrl.searchQuery.trim().lowercase(Locale.forLanguageTag("tr-TR"))
        val filteredByType = activeItems.filter { item ->
            when (ctrl.searchFilter) {
                SearchFilter.ALL -> true
                SearchFilter.FOLDER -> item.type == EntryType.FOLDER
                SearchFilter.NOTE -> item.type == EntryType.NOTE
                SearchFilter.IMAGE -> item.type == EntryType.IMAGE
                SearchFilter.DOCUMENT -> item.type == EntryType.DOCUMENT
            }
        }
        val searchResults = if (query.isEmpty()) {
            filteredByType.sortedByDescending { it.updatedAt }
        } else {
            filteredByType.filter { item ->
                item.name.lowercase(Locale.forLanguageTag("tr-TR")).contains(query) ||
                    item.description.lowercase(Locale.forLanguageTag("tr-TR")).contains(query) ||
                    item.notePreview.lowercase(Locale.forLanguageTag("tr-TR")).contains(query)
            }.sortedWith(
                compareByDescending<FolderItemEntity> {
                    it.name.lowercase(Locale.forLanguageTag("tr-TR")).startsWith(query)
                }.thenByDescending { it.updatedAt }
            )
        }

        val recentItems = activeItems
            .sortedByDescending { it.lastOpenedAt }
            .take(20)

        return KlasorUiState(
            isReady = isReady,
            currentTab = ctrl.currentTab,
            currentFolderId = validFolderId,
            currentFolder = currentFolder,
            breadcrumbs = breadcrumbs,
            foldersInCurrent = foldersInCurrent,
            filesInCurrent = filesInCurrent,
            childCounts = childCounts,
            folderSizes = folderSizeCache,
            pinnedItems = pinnedItems,
            allActiveFolders = allActiveFolders,
            folderPathLabels = folderPathLabels,
            searchQuery = ctrl.searchQuery,
            searchFilter = ctrl.searchFilter,
            searchResults = searchResults,
            recentItems = recentItems,
            trashedItems = trashedItems,
            storageSummary = storageSummary,
            isGridView = ctrl.isGridView,
            sortOption = ctrl.sortOption,
            activeDialog = ctrl.activeDialog,
            noteEditor = ctrl.noteEditor,
            viewingImage = ctrl.viewingImage,
            isImporting = ctrl.isImporting
        )
    }

    private fun computeHiddenDescendantIds(
        activeRaw: List<FolderItemEntity>,
        trashedItems: List<FolderItemEntity>
    ): Set<Long> {
        val trashedFolderIds = trashedItems
            .filter { it.type == EntryType.FOLDER }
            .map { it.id }
            .toSet()
        if (trashedFolderIds.isEmpty()) return emptySet()

        val byParent = activeRaw.groupBy { it.parentId }
        val hidden = mutableSetOf<Long>()
        val queue = ArrayDeque<Long>()
        queue.addAll(trashedFolderIds)
        while (queue.isNotEmpty()) {
            val pid = queue.removeFirst()
            for (child in byParent[pid].orEmpty()) {
                if (hidden.add(child.id) && child.type == EntryType.FOLDER) {
                    queue.add(child.id)
                }
            }
        }
        return hidden
    }

    private fun sortItems(
        items: List<FolderItemEntity>,
        option: SortOption,
        folderSizes: Map<Long, Long>
    ): List<FolderItemEntity> {
        return when (option) {
            SortOption.NAME_ASC -> items.sortedWith(compareBy(turkishCollator) { it.name })
            SortOption.DATE_DESC -> items.sortedByDescending { it.updatedAt }
            SortOption.SIZE_DESC -> items.sortedByDescending {
                if (it.type == EntryType.FOLDER) folderSizes[it.id] ?: 0L else it.sizeBytes
            }
            SortOption.TYPE -> items.sortedWith(
                compareBy<FolderItemEntity> { it.type.ordinal }.thenBy(turkishCollator) { it.name }
            )
        }
    }

    // Navigation
    fun selectTab(tab: AppTab) {
        controls.update { it.copy(currentTab = tab) }
    }

    fun navigateToFolder(folderId: Long?) {
        controls.update {
            it.copy(
                currentTab = AppTab.EXPLORER,
                currentFolderId = folderId
            )
        }
        if (folderId != null) {
            viewModelScope.launch { repository.markOpened(folderId) }
        }
    }

    fun navigateUp(): Boolean {
        val current = uiState.value
        if (current.currentTab != AppTab.EXPLORER || current.currentFolderId == null) return false
        val parentId = current.currentFolder?.parentId
        controls.update { it.copy(currentFolderId = parentId) }
        return true
    }

    fun toggleGridView() {
        controls.update { it.copy(isGridView = !it.isGridView) }
    }

    fun setSortOption(option: SortOption) {
        controls.update { it.copy(sortOption = option, activeDialog = null) }
    }

    fun updateSearchQuery(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun setSearchFilter(filter: SearchFilter) {
        controls.update { it.copy(searchFilter = filter) }
    }

    // Dialog controls
    fun openQuickCreate() {
        controls.update { it.copy(activeDialog = ActiveDialog.QuickCreate) }
    }

    fun openSortSheet() {
        controls.update { it.copy(activeDialog = ActiveDialog.SortSheet) }
    }

    fun openCreateFolderDialog() {
        val parentId = if (uiState.value.currentTab == AppTab.EXPLORER) uiState.value.currentFolderId else null
        controls.update { it.copy(activeDialog = ActiveDialog.CreateFolder(parentId)) }
    }

    fun openEditFolderDialog(folder: FolderItemEntity) {
        controls.update { it.copy(activeDialog = ActiveDialog.EditFolder(folder)) }
    }

    fun openRenameFileDialog(item: FolderItemEntity) {
        controls.update { it.copy(activeDialog = ActiveDialog.RenameFile(item)) }
    }

    fun openMoveDialog(item: FolderItemEntity) {
        viewModelScope.launch {
            val excluded = if (item.type == EntryType.FOLDER) {
                repository.getDescendantIds(item.id) + item.id
            } else {
                setOf(item.id)
            }
            controls.update { it.copy(activeDialog = ActiveDialog.MoveItem(item, excluded)) }
        }
    }

    fun openPermanentDeleteDialog(item: FolderItemEntity) {
        controls.update { it.copy(activeDialog = ActiveDialog.ConfirmPermanentDelete(item)) }
    }

    fun openEmptyTrashDialog() {
        controls.update { it.copy(activeDialog = ActiveDialog.ConfirmEmptyTrash) }
    }

    fun dismissDialog() {
        controls.update { it.copy(activeDialog = null) }
    }

    // Item opening
    fun onItemClick(item: FolderItemEntity) {
        viewModelScope.launch {
            repository.markOpened(item.id)
            when (item.type) {
                EntryType.FOLDER -> navigateToFolder(item.id)
                EntryType.NOTE -> {
                    val content = repository.readNoteContent(item)
                    controls.update {
                        it.copy(
                            noteEditor = NoteEditorState(
                                noteId = item.id,
                                parentId = item.parentId,
                                initialTitle = item.name,
                                initialBody = content,
                                title = item.name,
                                body = content
                            )
                        )
                    }
                }
                EntryType.IMAGE -> {
                    controls.update { it.copy(viewingImage = item) }
                }
                EntryType.DOCUMENT -> {
                    val uri = runCatching { repository.storage.getContentUri(item.relativePath) }.getOrNull()
                    if (uri != null) {
                        _events.emit(UiEvent.OpenExternalFile(uri, item.mimeType, item.name))
                    } else {
                        _events.emit(UiEvent.ShowMessage("Dosya açılamadı"))
                    }
                }
            }
        }
    }

    fun closeImageViewer() {
        controls.update { it.copy(viewingImage = null) }
    }

    // Note editor
    fun openNewNoteEditor() {
        val parentId = if (uiState.value.currentTab == AppTab.EXPLORER) uiState.value.currentFolderId else null
        controls.update {
            it.copy(
                activeDialog = null,
                noteEditor = NoteEditorState(parentId = parentId)
            )
        }
    }

    fun updateNoteTitle(title: String) {
        controls.update { state ->
            state.copy(noteEditor = state.noteEditor?.copy(title = title))
        }
    }

    fun updateNoteBody(body: String) {
        controls.update { state ->
            state.copy(noteEditor = state.noteEditor?.copy(body = body))
        }
    }

    fun saveCurrentNote() {
        val editor = controls.value.noteEditor ?: return
        if (editor.title.isBlank() && editor.body.isBlank()) {
            controls.update { it.copy(noteEditor = null) }
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.saveNote(
                    existingId = editor.noteId,
                    parentId = editor.parentId,
                    title = editor.title.trim().ifBlank { "Yeni Not" },
                    content = editor.body
                )
            }.onSuccess {
                controls.update { it.copy(noteEditor = null) }
                _events.emit(UiEvent.ShowMessage("Not kaydedildi"))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Not kaydedilirken hata oluştu"))
            }
        }
    }

    fun shareCurrentNote() {
        val editor = controls.value.noteEditor ?: return
        viewModelScope.launch {
            _events.emit(UiEvent.ShareText(editor.title.ifBlank { "Not" }, editor.body))
        }
    }

    fun closeNoteEditor() {
        controls.update { it.copy(noteEditor = null) }
    }

    // CRUD operations
    fun createFolder(
        parentId: Long?,
        name: String,
        description: String,
        colorKey: String,
        iconKey: String
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.createFolder(parentId, trimmed, description, colorKey, iconKey)
            controls.update { it.copy(activeDialog = null) }
            _events.emit(UiEvent.ShowMessage("“$trimmed” klasörü oluşturuldu"))
        }
    }

    fun updateFolder(
        folder: FolderItemEntity,
        name: String,
        description: String,
        colorKey: String,
        iconKey: String
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateFolder(folder, trimmed, description, colorKey, iconKey)
            controls.update { it.copy(activeDialog = null) }
            _events.emit(UiEvent.ShowMessage("Klasör güncellendi"))
        }
    }

    fun renameItem(item: FolderItemEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.renameItem(item, trimmed)
            controls.update { it.copy(activeDialog = null) }
            _events.emit(UiEvent.ShowMessage("Yeniden adlandırıldı"))
        }
    }

    fun moveItem(item: FolderItemEntity, targetParentId: Long?) {
        viewModelScope.launch {
            repository.moveItem(item, targetParentId)
            controls.update { it.copy(activeDialog = null) }
            _events.emit(UiEvent.ShowMessage("“${item.name}” taşındı"))
        }
    }

    fun togglePin(item: FolderItemEntity) {
        viewModelScope.launch {
            repository.togglePin(item)
            val msg = if (item.isPinned) "Favorilerden çıkarıldı" else "Favorilere eklendi"
            _events.emit(UiEvent.ShowMessage(msg))
        }
    }

    fun moveToTrash(item: FolderItemEntity) {
        viewModelScope.launch {
            repository.moveToTrash(item)
            if (controls.value.viewingImage?.id == item.id) {
                controls.update { it.copy(viewingImage = null) }
            }
            _events.emit(UiEvent.ShowMessage("“${item.name}” çöp kutusuna taşındı"))
        }
    }

    fun restoreFromTrash(item: FolderItemEntity) {
        viewModelScope.launch {
            repository.restoreFromTrash(item)
            _events.emit(UiEvent.ShowMessage("“${item.name}” geri yüklendi"))
        }
    }

    fun deletePermanently(item: FolderItemEntity) {
        viewModelScope.launch {
            repository.deletePermanently(item)
            controls.update { it.copy(activeDialog = null) }
            _events.emit(UiEvent.ShowMessage("Kalıcı olarak silindi"))
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            controls.update { it.copy(activeDialog = null) }
            _events.emit(UiEvent.ShowMessage("Çöp kutusu boşaltıldı"))
        }
    }

    // Import & Export
    fun importUris(uris: List<Uri>, forceImage: Boolean) {
        if (uris.isEmpty()) return
        val parentId = if (uiState.value.currentTab == AppTab.EXPLORER) uiState.value.currentFolderId else null
        controls.update { it.copy(isImporting = true, activeDialog = null) }
        viewModelScope.launch {
            var successCount = 0
            for (uri in uris) {
                runCatching {
                    repository.importMediaOrFile(parentId, uri, forceImage)
                }.onSuccess { successCount++ }
            }
            controls.update { it.copy(isImporting = false) }
            val msg = when {
                successCount == 0 -> "Dosyalar eklenemedi"
                forceImage && successCount == 1 -> "1 fotoğraf eklendi"
                forceImage -> "$successCount fotoğraf eklendi"
                successCount == 1 -> "1 dosya eklendi"
                else -> "$successCount dosya eklendi"
            }
            _events.emit(UiEvent.ShowMessage(msg))
        }
    }

    fun shareItem(item: FolderItemEntity) {
        viewModelScope.launch {
            if (item.relativePath.isBlank()) return@launch
            if (item.type == EntryType.NOTE) {
                val content = repository.readNoteContent(item)
                _events.emit(UiEvent.ShareText(item.name, content))
            } else {
                val uri = runCatching { repository.storage.getContentUri(item.relativePath) }.getOrNull()
                if (uri != null) {
                    _events.emit(UiEvent.ShareFile(uri, item.mimeType.ifBlank { "*/*" }, item.name))
                }
            }
        }
    }

    fun requestExportItem(item: FolderItemEntity) {
        viewModelScope.launch {
            _events.emit(UiEvent.RequestExport(item))
        }
    }

    fun exportItemToUri(item: FolderItemEntity, targetUri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                repository.storage.exportToUri(item.relativePath, targetUri)
            }.getOrDefault(false)
            _events.emit(
                UiEvent.ShowMessage(
                    if (ok) "Dosya cihazınıza dışa aktarıldı" else "Dışa aktarma başarısız oldu"
                )
            )
        }
    }

    fun getBackingFile(item: FolderItemEntity): File? = repository.getBackingFile(item)

    class Factory(private val repository: FolderRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KlasorViewModel(repository) as T
        }
    }
}
