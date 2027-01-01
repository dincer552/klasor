package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppTab
import com.example.data.model.EntryType
import com.example.data.model.FolderItemEntity
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.FolderFormDialog
import com.example.ui.components.MoveItemDialog
import com.example.ui.components.QuickCreateBottomSheet
import com.example.ui.components.RenameFileDialog
import com.example.ui.components.SortBottomSheet
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.ImageViewerScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.SearchRecentScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.viewmodel.ActiveDialog
import com.example.ui.viewmodel.KlasorViewModel
import com.example.ui.viewmodel.UiEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KlasorumApp(viewModel: KlasorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExportItem by remember { mutableStateOf<FolderItemEntity?>(null) }

    // Zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, forceImage = true)
        }
    }

    // Zero-permission Storage Access Framework document picker
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, forceImage = false)
        }
    }

    // Zero-permission SAF export destination picker
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { targetUri ->
        val item = pendingExportItem
        pendingExportItem = null
        if (targetUri != null && item != null) {
            viewModel.exportItemToUri(item, targetUri)
        }
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchDocumentPicker = {
        documentPickerLauncher.launch(arrayOf("*/*"))
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.OpenExternalFile -> {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(event.uri, event.mimeType.ifBlank { "*/*" })
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, event.name))
                    }.onFailure {
                        snackbarHostState.showSnackbar("Bu dosya türünü açabilecek uygulama bulunamadı")
                    }
                }
                is UiEvent.ShareFile -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, event.title))
                    }
                }
                is UiEvent.ShareText -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, event.title))
                    }
                }
                is UiEvent.RequestExport -> {
                    pendingExportItem = event.item
                    exportLauncher.launch(event.item.name)
                }
            }
        }
    }

    // Back handler for nested folders or non-home tabs
    BackHandler(
        enabled = state.noteEditor == null &&
            state.viewingImage == null &&
            ((state.currentTab == AppTab.EXPLORER && state.currentFolderId != null) ||
                state.currentTab != AppTab.EXPLORER)
    ) {
        if (state.currentTab == AppTab.EXPLORER) {
            viewModel.navigateUp()
        } else {
            viewModel.selectTab(AppTab.EXPLORER)
        }
    }

    // Full-screen overlay destinations
    state.noteEditor?.let { editor ->
        NoteEditorScreen(
            state = editor,
            onTitleChange = viewModel::updateNoteTitle,
            onBodyChange = viewModel::updateNoteBody,
            onSave = viewModel::saveCurrentNote,
            onShare = viewModel::shareCurrentNote,
            onDiscard = viewModel::closeNoteEditor
        )
        return
    }

    state.viewingImage?.let { imageItem ->
        ImageViewerScreen(
            item = imageItem,
            backingFile = viewModel.getBackingFile(imageItem),
            onClose = viewModel::closeImageViewer,
            onShare = { viewModel.shareItem(imageItem) },
            onExport = { viewModel.requestExportItem(imageItem) },
            onDelete = { viewModel.moveToTrash(imageItem) }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                val showBackInExplorer =
                    state.currentTab == AppTab.EXPLORER && state.currentFolderId != null
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        if (showBackInExplorer) {
                            IconButton(
                                onClick = { viewModel.navigateUp() },
                                modifier = Modifier.testTag("top_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back)
                                )
                            }
                        }
                    },
                    title = {
                        val titleText = when (state.currentTab) {
                            AppTab.EXPLORER -> state.currentFolder?.name ?: stringResource(R.string.app_name)
                            AppTab.SEARCH -> stringResource(R.string.nav_search)
                            AppTab.TRASH -> stringResource(R.string.nav_trash)
                        }
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            },
            floatingActionButton = {
                if (state.currentTab != AppTab.TRASH) {
                    ExtendedFloatingActionButton(
                        onClick = { viewModel.openQuickCreate() },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        text = { Text(stringResource(R.string.action_new)) },
                        modifier = Modifier.testTag("fab_new")
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = state.currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        trashCount = state.trashedItems.size
                                    )
                                },
                                label = { Text(tab.labelTr, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = state.currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        trashCount = state.trashedItems.size
                                    )
                                },
                                label = { Text(tab.labelTr, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${tab.name}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(
                        targetState = state.currentTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tab_content"
                    ) { tab ->
                        when (tab) {
                            AppTab.EXPLORER -> ExplorerScreen(
                                state = state,
                                getBackingFile = viewModel::getBackingFile,
                                onBreadcrumbClick = viewModel::navigateToFolder,
                                onItemClick = viewModel::onItemClick,
                                onTogglePin = viewModel::togglePin,
                                onEditFolder = viewModel::openEditFolderDialog,
                                onRenameFile = viewModel::openRenameFileDialog,
                                onMoveItem = viewModel::openMoveDialog,
                                onShareItem = viewModel::shareItem,
                                onExportItem = viewModel::requestExportItem,
                                onDeleteItem = viewModel::moveToTrash,
                                onToggleGridView = viewModel::toggleGridView,
                                onOpenSortSheet = viewModel::openSortSheet,
                                onQuickCreateFolder = viewModel::openCreateFolderDialog,
                                onQuickImportPhoto = launchPhotoPicker,
                                onQuickImportFile = launchDocumentPicker
                            )
                            AppTab.SEARCH -> SearchRecentScreen(
                                state = state,
                                getBackingFile = viewModel::getBackingFile,
                                onQueryChange = viewModel::updateSearchQuery,
                                onFilterChange = viewModel::setSearchFilter,
                                onItemClick = viewModel::onItemClick,
                                onTogglePin = viewModel::togglePin,
                                onEditOrRename = { item ->
                                    if (item.type == EntryType.FOLDER) {
                                        viewModel.openEditFolderDialog(item)
                                    } else {
                                        viewModel.openRenameFileDialog(item)
                                    }
                                },
                                onMoveItem = viewModel::openMoveDialog,
                                onShareItem = viewModel::shareItem,
                                onExportItem = viewModel::requestExportItem,
                                onDeleteItem = viewModel::moveToTrash
                            )
                            AppTab.TRASH -> TrashScreen(
                                trashedItems = state.trashedItems,
                                getBackingFile = viewModel::getBackingFile,
                                onRestore = viewModel::restoreFromTrash,
                                onDeletePermanently = viewModel::openPermanentDeleteDialog,
                                onEmptyTrash = viewModel::openEmptyTrashDialog
                            )
                        }
                    }
                }
            }
        }
    }

    // Active modal dialogs & bottom sheets
    when (val dialog = state.activeDialog) {
        null -> Unit
        ActiveDialog.QuickCreate -> QuickCreateBottomSheet(
            onDismiss = viewModel::dismissDialog,
            onCreateFolder = viewModel::openCreateFolderDialog,
            onCreateNote = viewModel::openNewNoteEditor,
            onImportPhotos = {
                viewModel.dismissDialog()
                launchPhotoPicker()
            },
            onImportFiles = {
                viewModel.dismissDialog()
                launchDocumentPicker()
            }
        )
        ActiveDialog.SortSheet -> SortBottomSheet(
            current = state.sortOption,
            onSelect = viewModel::setSortOption,
            onDismiss = viewModel::dismissDialog
        )
        is ActiveDialog.CreateFolder -> FolderFormDialog(
            initialFolder = null,
            onDismiss = viewModel::dismissDialog,
            onConfirm = { name, desc, colorKey, iconKey ->
                viewModel.createFolder(dialog.parentId, name, desc, colorKey, iconKey)
            }
        )
        is ActiveDialog.EditFolder -> FolderFormDialog(
            initialFolder = dialog.folder,
            onDismiss = viewModel::dismissDialog,
            onConfirm = { name, desc, colorKey, iconKey ->
                viewModel.updateFolder(dialog.folder, name, desc, colorKey, iconKey)
            }
        )
        is ActiveDialog.RenameFile -> RenameFileDialog(
            item = dialog.item,
            onDismiss = viewModel::dismissDialog,
            onConfirm = { newName -> viewModel.renameItem(dialog.item, newName) }
        )
        is ActiveDialog.MoveItem -> MoveItemDialog(
            item = dialog.item,
            allFolders = state.allActiveFolders,
            pathLabels = state.folderPathLabels,
            excludedIds = dialog.excludedFolderIds,
            onDismiss = viewModel::dismissDialog,
            onSelectTarget = { targetId -> viewModel.moveItem(dialog.item, targetId) }
        )
        is ActiveDialog.ConfirmPermanentDelete -> ConfirmDestructiveDialog(
            title = stringResource(R.string.dialog_delete_perm_title),
            message = stringResource(R.string.dialog_delete_perm_msg),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onDismiss = viewModel::dismissDialog,
            onConfirm = { viewModel.deletePermanently(dialog.item) }
        )
        ActiveDialog.ConfirmEmptyTrash -> ConfirmDestructiveDialog(
            title = stringResource(R.string.dialog_empty_trash_title),
            message = stringResource(R.string.dialog_empty_trash_msg),
            confirmLabel = stringResource(R.string.action_empty_trash),
            onDismiss = viewModel::dismissDialog,
            onConfirm = viewModel::emptyTrash
        )
    }
}

@Composable
private fun TabIcon(
    tab: AppTab,
    selected: Boolean,
    trashCount: Int
) {
    when (tab) {
        AppTab.EXPLORER -> Icon(
            imageVector = if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder,
            contentDescription = null
        )
        AppTab.SEARCH -> Icon(
            imageVector = if (selected) Icons.Rounded.Search else Icons.Outlined.Search,
            contentDescription = null
        )
        AppTab.TRASH -> BadgedBox(
            badge = {
                if (trashCount > 0) {
                    Badge { Text("$trashCount") }
                }
            }
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.Delete else Icons.Outlined.DeleteOutline,
                contentDescription = null
            )
        }
    }
}
