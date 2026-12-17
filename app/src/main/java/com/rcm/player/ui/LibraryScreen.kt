package com.rcm.player.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.rcm.player.R
import com.rcm.player.data.MediaAccess
import com.rcm.player.data.VideoFolder
import com.rcm.player.data.VideoItem
import com.rcm.player.data.VideoRepository
import com.rcm.player.data.VideoSort
import com.rcm.player.data.filter.ItemOverride
import com.rcm.player.settings.AppSettings
import com.rcm.player.settings.HiddenVideoAccess
import com.rcm.player.settings.AppTheme
import kotlinx.coroutines.flow.Flow

private enum class BrowseTab(val title: Int, val icon: LibraryGlyph) {
    FOLDERS(R.string.library_folders, LibraryGlyph.FOLDER),
    ALL(R.string.library_all, LibraryGlyph.FILM),
    FAVORITES(R.string.library_favorites, LibraryGlyph.HEART),
    RECENT(R.string.library_recent, LibraryGlyph.CLOCK),
}

private enum class LibraryPage(val title: Int) {
    BROWSE(R.string.library_brand),
    SEARCH(R.string.library_search),
    SETTINGS(R.string.library_settings),
    APP_ICON(R.string.library_launcher_icon),
    DEFAULT_PLAYER(R.string.library_default_player),
    ABOUT(R.string.library_about),
    LICENSES(R.string.library_licenses),
    MONITORED_FOLDERS(R.string.phase3_monitored_folders),
    FILTERS(R.string.phase3_filters),
    FILTERED_VIDEOS(R.string.phase3_filtered_videos),
}

private val FolderSaver = listSaver<VideoFolder?, Any>(
    save = { folder ->
        if (folder == null) emptyList()
        else listOf(folder.volume, folder.relativePath, folder.name, folder.count)
    },
    restore = { values ->
        if (values.isEmpty()) null
        else VideoFolder(values[0] as String, values[1] as String, values[2] as String, values[3] as Int)
    },
)

@Composable
internal fun LibraryScreen(
    model: LibraryViewModel,
    settings: AppSettings,
    hiddenAccess: HiddenVideoAccess,
    resumeRequests: Int,
    onShowHidden: (Boolean) -> Unit,
    onProtectHidden: (Boolean) -> Unit,
    onRequestAccess: () -> Unit,
    onPickVideo: () -> Unit,
    onPickFolder: () -> Unit,
    onPlay: (VideoItem) -> Unit,
) {
    val access by model.access.collectAsStateWithLifecycle()
    val scan by model.scanState.collectAsStateWithLifecycle()
    val partialIndexReady by model.repository.isPartialIndexReady.collectAsStateWithLifecycle()
    val alternateAccess by model.repository.hasAlternateAccess.collectAsStateWithLifecycle()
    val canBrowse = access != MediaAccess.NONE || alternateAccess
    var page by rememberSaveable { mutableStateOf(LibraryPage.BROWSE) }
    var tab by rememberSaveable { mutableStateOf(BrowseTab.FOLDERS) }
    var folder by rememberSaveable(hiddenAccess.locked, stateSaver = FolderSaver) { mutableStateOf<VideoFolder?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirmHistory by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(hiddenAccess.locked) { mutableStateOf(arrayListOf<String>()) }
    var showFileActions by rememberSaveable(hiddenAccess.locked) { mutableStateOf(false) }
    var detailUri by rememberSaveable(hiddenAccess.locked) { mutableStateOf<String?>(null) }
    LaunchedEffect(resumeRequests) {
        if (resumeRequests > 0) {
            page = LibraryPage.BROWSE
            tab = BrowseTab.RECENT
            folder = null
            selected = arrayListOf()
        }
    }
    val libraryOpen = page == LibraryPage.BROWSE || page == LibraryPage.SEARCH
    var newestFoldersFirst by rememberSaveable { mutableStateOf(true) }
    val partialFolders: List<VideoFolder>? = if (
        access == MediaAccess.PARTIAL && partialIndexReady &&
        page == LibraryPage.BROWSE && tab == BrowseTab.FOLDERS
    ) {
        key(hiddenAccess.locked) {
            model.repository.folders.collectAsStateWithLifecycle<List<VideoFolder>?>(initialValue = null).value
        }
    } else {
        null
    }
    val selectedFolder = folder
    val visibleFolder = when (access) {
        MediaAccess.FULL -> selectedFolder
        MediaAccess.PARTIAL -> selectedFolder?.takeIf { selected ->
            partialFolders?.any { it.key == selected.key } == true
        }
        MediaAccess.NONE -> selectedFolder.takeIf { alternateAccess }
    }
    val folderHome = page == LibraryPage.BROWSE && tab == BrowseTab.FOLDERS && visibleFolder == null
    LaunchedEffect(canBrowse, access, partialFolders, visibleFolder?.key) {
        if (
            !canBrowse ||
            (access == MediaAccess.PARTIAL && partialFolders != null && visibleFolder == null)
        ) {
            folder = null
        }
    }

    fun goBack() {
        when (page) {
            LibraryPage.LICENSES -> page = LibraryPage.ABOUT
            LibraryPage.DEFAULT_PLAYER, LibraryPage.APP_ICON, LibraryPage.ABOUT, LibraryPage.MONITORED_FOLDERS,
            LibraryPage.FILTERS, LibraryPage.FILTERED_VIDEOS -> page = LibraryPage.SETTINGS
            LibraryPage.SETTINGS, LibraryPage.SEARCH -> page = LibraryPage.BROWSE
            LibraryPage.BROWSE -> folder = null
        }
    }

    fun selectTab(value: BrowseTab) {
        selected = arrayListOf()
        folder = null
        tab = value
    }

    fun selectVideo(uri: String) {
        selected = ArrayList(if (uri in selected) selected - uri else selected + uri)
    }

    BackHandler(page != LibraryPage.BROWSE || folder != null || selected.isNotEmpty()) {
        if (selected.isNotEmpty()) selected = arrayListOf() else goBack()
    }

    LibraryFileManagement(model, selected, showFileActions, detailUri,
        onDismissActions = { showFileActions = false },
        onDetails = { detailUri = it },
        onClearSelection = { selected = arrayListOf() },
    )

    if (confirmHistory) {
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { confirmHistory = false },
            title = { Text(stringResource(R.string.library_clear_history)) },
            text = { Text(stringResource(R.string.library_clear_history_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmHistory = false
                    model.clearPlaybackHistory { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
                }) { Text(stringResource(R.string.library_clear_history)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmHistory = false }) { Text(stringResource(R.string.library_cancel)) }
            },
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (selected.isNotEmpty()) {
                    SelectionBar(selected.size, onClose = { selected = arrayListOf() }, onActions = { showFileActions = true })
                } else LibraryHeader(
                    page = page,
                    onBack = ::goBack,
                    onSearch = {
                        query = ""
                        page = LibraryPage.SEARCH
                    },
                    onSettings = { page = LibraryPage.SETTINGS },
                )
            },
            bottomBar = {
                if (page == LibraryPage.BROWSE && !wide) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f))
                        LibraryNavigation(tab, ::selectTab)
                    }
                }
            },
        ) { insets ->
            Row(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
                if (page == LibraryPage.BROWSE && wide) {
                    LibraryRail(tab, ::selectTab)
                }
                if (libraryOpen) {
                    Column(Modifier.weight(1f).fillMaxSize()) {
                        if (access == MediaAccess.PARTIAL) {
                            AccessNotice(onRequestAccess)
                        }
                        if (scan.running && canBrowse) {
                            ScanProgress(scan.processed)
                        } else if (scan.failed && canBrowse) {
                            ScanFailure(model::refresh)
                        }
                        if (page == LibraryPage.SEARCH) {
                            SearchInput(query, { query = it })
                        } else if (!folderHome || !canBrowse) {
                            LibraryToolbar(
                                title = visibleFolder?.let { folderName(it) } ?: stringResource(tab.title),
                                folderOpen = visibleFolder != null,
                                canBrowse = canBrowse,
                                settings = settings,
                                showSort = visibleFolder != null || tab == BrowseTab.ALL || tab == BrowseTab.FAVORITES,
                                onBack = { folder = null },
                                onSettingsChange = model::updateSettings,
                                onRefresh = model::refresh,
                                onPickVideo = onPickVideo,
                                onClearHistory = if (tab == BrowseTab.RECENT) ({ confirmHistory = true }) else null,
                            )
                        }

                        val request = VideoListRequest(
                            folder = visibleFolder.takeIf { page == LibraryPage.BROWSE },
                            query = query.trim().takeIf { page == LibraryPage.SEARCH }.orEmpty(),
                            recent = page == LibraryPage.BROWSE && tab == BrowseTab.RECENT,
                            favorites = page == LibraryPage.BROWSE && tab == BrowseTab.FAVORITES,
                        )
                        when {
                            !canBrowse -> EmptyPanel(
                                icon = LibraryGlyph.FILM,
                                title = R.string.library_access_title,
                                description = R.string.library_access_body,
                                action = R.string.library_allow_access,
                                onAction = onRequestAccess,
                                secondaryAction = R.string.library_open_file,
                                onSecondary = onPickVideo,
                            )
                            page == LibraryPage.SEARCH && request.query.isEmpty() -> EmptyPanel(
                                icon = LibraryGlyph.SEARCH,
                                title = R.string.library_search_prompt,
                            )
                            access == MediaAccess.PARTIAL && !partialIndexReady -> {
                                EmptyPanel(
                                    icon = LibraryGlyph.FILM,
                                    title = R.string.library_checking_access,
                                )
                            }
                            folderHome -> {
                                val folders = if (access == MediaAccess.PARTIAL) {
                                    partialFolders.orEmpty()
                                } else if (hiddenAccess.protected || !hiddenAccess.ready) {
                                    key(hiddenAccess.locked) {
                                        model.repository.folders.collectAsStateWithLifecycle(initialValue = emptyList()).value
                                    }
                                } else {
                                    model.folders.collectAsStateWithLifecycle().value
                                }
                                val resume = if (settings.privateMode || !hiddenAccess.ready) {
                                    null
                                } else {
                                    key(access, hiddenAccess.locked) {
                                        model.repository.continueWatching.collectAsStateWithLifecycle(initialValue = null).value
                                    }
                                }
                                val ordered = remember(folders, newestFoldersFirst) {
                                    if (newestFoldersFirst) folders.sortedByDescending { it.modifiedAt } else folders
                                }
                                RefreshContent(scan.running, model::refresh) {
                                    FolderCollection(
                                        folders = ordered,
                                        repository = model.repository,
                                        grid = settings.folderGrid,
                                        loading = scan.running,
                                        onOpen = { folder = it },
                                        onPickVideo = onPickVideo,
                                    ) {
                                        if (resume != null) {
                                            ContinueWatchingCard(resume, model.repository) { onPlay(resume) }
                                        }
                                        FolderToolbar(
                                            newestFirst = newestFoldersFirst,
                                            grid = settings.folderGrid,
                                            onSort = { newestFoldersFirst = !newestFoldersFirst },
                                            onToggleGrid = { model.updateSettings { it.copy(folderGrid = !it.folderGrid) } },
                                            onRefresh = model::refresh,
                                            onPickVideo = onPickVideo,
                                        )
                                    }
                                }
                            }
                            else -> {
                                val pages = if (access == MediaAccess.PARTIAL || hiddenAccess.protected || !hiddenAccess.ready) {
                                    // Mantém a concessão e o bloqueio atuais sem reutilizar páginas anteriores.
                                    remember(request, settings.sort, settings.ascending, hiddenAccess.locked) {
                                        model.repository.videos(
                                            request.folder, request.query, settings.sort, settings.ascending,
                                            request.recent, request.favorites,
                                        )
                                    }
                                } else {
                                    LaunchedEffect(request) { model.requestVideos(request) }
                                    model.videos
                                }
                                RefreshContent(scan.running, model::refresh) {
                                    key(page, visibleFolder?.key, tab, hiddenAccess.locked) {
                                        VideoCollection(
                                            repository = model.repository,
                                            pages = pages,
                                            grid = settings.grid,
                                            searching = page == LibraryPage.SEARCH,
                                            recent = request.recent,
                                            favorites = request.favorites,
                                            scanning = scan.running,
                                            onPlay = onPlay,
                                            onPickVideo = onPickVideo,
                                            onOverride = model::setOverride,
                                            onFavorite = model::setFavorite,
                                            selected = selected,
                                            onSelect = ::selectVideo,
                                            onDetails = { detailUri = it },
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (page == LibraryPage.MONITORED_FOLDERS) {
                    key(hiddenAccess.locked) { MonitoredFoldersContent(model, settings, onPickFolder) }
                } else if (page == LibraryPage.FILTERS) {
                    CatalogFilterSettings(settings.filterConfig, hiddenAccess, model::updateFilter, onShowHidden, onProtectHidden)
                } else if (page == LibraryPage.FILTERED_VIDEOS) {
                    key(hiddenAccess.locked) { FilteredVideosContent(model) }
                } else {
                    SettingsContent(
                        model = model,
                        page = when (page) {
                            LibraryPage.DEFAULT_PLAYER -> SettingsSection.DEFAULT_PLAYER
                            LibraryPage.APP_ICON -> SettingsSection.APP_ICON
                            LibraryPage.ABOUT -> SettingsSection.ABOUT
                            LibraryPage.LICENSES -> SettingsSection.LICENSES
                            else -> SettingsSection.OVERVIEW
                        },
                        settings = settings,
                        access = access,
                        onUpdate = model::updateSettings,
                        onAccess = onRequestAccess,
                        onPickVideo = onPickVideo,
                        onRefresh = {
                            page = LibraryPage.BROWSE
                            model.refresh()
                        },
                        onDefaultApps = { page = LibraryPage.DEFAULT_PLAYER },
                        onAppIcon = { page = LibraryPage.APP_ICON },
                        onAbout = { page = LibraryPage.ABOUT },
                        onLicenses = { page = LibraryPage.LICENSES },
                        onMonitoredFolders = { page = LibraryPage.MONITORED_FOLDERS },
                        onFilters = { page = LibraryPage.FILTERS },
                        onFilteredVideos = { page = LibraryPage.FILTERED_VIDEOS },
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    page: LibraryPage,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page == LibraryPage.BROWSE) {
            Image(
                painterResource(rcmLogoResource()),
                contentDescription = null,
                modifier = if (LocalAppTheme.current == AppTheme.RCM_BRAND_IMPACT) {
                    Modifier.size(50.dp).clip(RoundedCornerShape(14.dp))
                } else Modifier.size(50.dp),
            )
        } else {
            IconButton(onClick = onBack) {
                Glyph(LibraryGlyph.BACK, stringResource(R.string.library_back))
            }
        }
        Text(
            text = stringResource(page.title),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
        )
        if (page == LibraryPage.BROWSE) {
            IconButton(onClick = onSearch) {
                Glyph(LibraryGlyph.SEARCH, stringResource(R.string.library_search))
            }
            IconButton(onClick = onSettings) {
                Glyph(LibraryGlyph.SETTINGS, stringResource(R.string.library_settings))
            }
        }
    }
}

@Composable
private fun LibraryNavigation(tab: BrowseTab, onSelect: (BrowseTab) -> Unit) {
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val colors = MaterialTheme.colorScheme
    val active = when (LocalAppTheme.current) {
        AppTheme.RCM_DARK -> RcmNeon
        AppTheme.RCM_LIGHT -> RcmObsidian
        else -> colors.primary
    }
    val activeLabel = if (LocalAppTheme.current == AppTheme.RCM_BRAND_IMPACT) colors.onBackground else active
    val inactive = colors.onBackground.copy(alpha = 0.72f)
    NavigationBar(containerColor = colors.background, tonalElevation = 0.dp) {
        BrowseTab.entries.forEach { choice ->
            val title = stringResource(choice.title)
            NavigationBarItem(
                selected = choice == tab,
                onClick = { onSelect(choice) },
                icon = { Glyph(choice.icon, if (largeText && choice != tab) title else null) },
                label = {
                    Text(
                        title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (choice == tab) FontWeight.Bold else FontWeight.Normal,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = active, selectedTextColor = activeLabel, indicatorColor = Color.Transparent,
                    unselectedIconColor = inactive, unselectedTextColor = inactive,
                ),
                alwaysShowLabel = !largeText,
            )
        }
    }
}

@Composable
private fun LibraryRail(tab: BrowseTab, onSelect: (BrowseTab) -> Unit) {
    NavigationRail(windowInsets = WindowInsets(0, 0, 0, 0)) {
        BrowseTab.entries.forEach { choice ->
            val title = stringResource(choice.title)
            NavigationRailItem(
                selected = choice == tab,
                onClick = { onSelect(choice) },
                icon = { Glyph(choice.icon, title) },
            )
        }
    }
}

@Composable
private fun LibraryToolbar(
    title: String,
    folderOpen: Boolean,
    canBrowse: Boolean,
    settings: AppSettings,
    showSort: Boolean,
    onBack: () -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onRefresh: () -> Unit,
    onPickVideo: () -> Unit,
    onClearHistory: (() -> Unit)?,
) {
    var sortOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = if (folderOpen) 6.dp else 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (folderOpen) {
            IconButton(onClick = onBack) {
                Glyph(LibraryGlyph.BACK, stringResource(R.string.library_back_to_folders))
            }
        }
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (canBrowse) {
            if (showSort) {
                Box {
                    IconButton(onClick = { sortOpen = true }) {
                        val order = stringResource(if (settings.ascending) R.string.library_ascending else R.string.library_descending)
                        Glyph(
                            LibraryGlyph.SORT,
                            stringResource(
                                R.string.library_sort_description,
                                stringResource(settings.sort.label()),
                                order,
                            ),
                        )
                    }
                    DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                        VideoSort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = { Text(stringResource(sort.label())) },
                                onClick = {
                                    onSettingsChange { it.copy(sort = sort) }
                                    sortOpen = false
                                },
                                trailingIcon = if (settings.sort == sort) {
                                    { Glyph(LibraryGlyph.CHECK, null) }
                                } else {
                                    null
                                },
                            )
                        }
                        HorizontalDivider()
                        listOf(true, false).forEach { direction ->
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(if (direction) R.string.library_ascending else R.string.library_descending))
                                },
                                onClick = {
                                    onSettingsChange { it.copy(ascending = direction) }
                                    sortOpen = false
                                },
                                trailingIcon = if (settings.ascending == direction) {
                                    { Glyph(LibraryGlyph.CHECK, null) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
            IconButton(onClick = { onSettingsChange { it.copy(grid = !it.grid) } }) {
                Glyph(
                    if (settings.grid) LibraryGlyph.LIST else LibraryGlyph.GRID,
                    stringResource(if (settings.grid) R.string.library_show_list else R.string.library_show_grid),
                )
            }
        }
        Box {
            IconButton(onClick = { moreOpen = true }) {
                Glyph(LibraryGlyph.MORE, stringResource(R.string.library_actions))
            }
            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                if (onClearHistory != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_clear_history)) },
                        onClick = {
                            moreOpen = false
                            onClearHistory()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_open_file)) },
                    onClick = {
                        moreOpen = false
                        onPickVideo()
                    },
                )
                if (canBrowse) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_refresh)) },
                        onClick = {
                            moreOpen = false
                            onRefresh()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchInput(query: String, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.library_search_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        leadingIcon = { Glyph(LibraryGlyph.SEARCH, null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onChange("") }) {
                    Glyph(LibraryGlyph.CLOSE, stringResource(R.string.library_clear_search))
                }
            }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).focusRequester(focus),
    )
    LaunchedEffect(focus) { focus.requestFocus() }
}

@Composable
private fun AccessNotice(onManage: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)) {
            Text(stringResource(R.string.library_partial_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.library_partial_body), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onManage, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.library_review_access))
            }
        }
    }
}

@Composable
private fun ScanProgress(processed: Int) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        val progress = if (processed > 0) {
            pluralStringResource(R.plurals.library_indexed_count, processed, processed)
        } else {
            stringResource(R.string.library_scanning)
        }
        Text(progress, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ScanFailure(onRefresh: () -> Unit) {
    TextButton(
        onClick = onRefresh,
        modifier = Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(stringResource(R.string.library_scan_error))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshContent(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        state = state,
        indicator = {
            if (!refreshing) {
                PullToRefreshDefaults.Indicator(
                    state = state,
                    isRefreshing = false,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        },
    ) { content() }
}

@Composable
private fun FolderToolbar(
    newestFirst: Boolean,
    grid: Boolean,
    onSort: () -> Unit,
    onToggleGrid: () -> Unit,
    onRefresh: () -> Unit,
    onPickVideo: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.library_folders),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = onSort) {
            val color = MaterialTheme.colorScheme.onBackground
            Glyph(LibraryGlyph.SORT, null, size = 17.dp, tint = color)
            Text(
                stringResource(if (newestFirst) R.string.library_recent else R.string.library_sort_name),
                Modifier.padding(start = 6.dp), color = color, style = MaterialTheme.typography.labelMedium,
            )
        }
        Box {
            IconButton(onClick = { expanded = true }) {
                Glyph(LibraryGlyph.MORE, stringResource(R.string.library_actions))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(if (grid) R.string.library_show_list else R.string.library_show_grid)) },
                    onClick = { expanded = false; onToggleGrid() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_open_file)) },
                    onClick = { expanded = false; onPickVideo() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_refresh)) },
                    onClick = { expanded = false; onRefresh() },
                )
            }
        }
    }
}

@Composable
private fun FolderCollection(
    folders: List<VideoFolder>,
    repository: VideoRepository,
    grid: Boolean,
    loading: Boolean,
    onOpen: (VideoFolder) -> Unit,
    onPickVideo: () -> Unit,
    header: @Composable () -> Unit,
) {
    val padding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)
    val gap = Arrangement.spacedBy(12.dp)
    when {
        folders.isEmpty() && !loading -> Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp)) { header() }
            EmptyPanel(
                icon = LibraryGlyph.FOLDER,
                title = R.string.library_empty_folders,
                description = R.string.library_empty_body,
                action = R.string.library_open_file,
                onAction = onPickVideo,
            )
        }
        grid -> LazyVerticalGrid(
            columns = GridCells.Adaptive(if (LocalDensity.current.fontScale >= 1.5f) 210.dp else 138.dp),
            contentPadding = padding,
            verticalArrangement = gap,
            horizontalArrangement = gap,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "cinema", span = { GridItemSpan(maxLineSpan) }) { Column { header() } }
            gridItems(folders, key = VideoFolder::key) {
                FolderCard(it, repository, grid = true) { onOpen(it) }
            }
        }
        else -> LazyColumn(
            contentPadding = padding,
            verticalArrangement = gap,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "cinema") { Column { header() } }
            items(folders, key = VideoFolder::key) {
                FolderCard(it, repository, grid = false) { onOpen(it) }
            }
        }
    }
}

@Composable
private fun VideoCollection(
    repository: VideoRepository,
    pages: Flow<PagingData<VideoItem>>,
    grid: Boolean,
    searching: Boolean,
    recent: Boolean,
    favorites: Boolean,
    scanning: Boolean,
    onPlay: (VideoItem) -> Unit,
    onPickVideo: () -> Unit,
    onOverride: (String, ItemOverride) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    selected: List<String>,
    onSelect: (String) -> Unit,
    onDetails: (String) -> Unit,
) {
    val items = pages.collectAsLazyPagingItems()
    val padding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp)
    val gap = Arrangement.spacedBy(10.dp)
    if (items.itemCount == 0) {
        when (items.loadState.refresh) {
            is LoadState.Loading -> {
                if (!scanning) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is LoadState.Error -> EmptyPanel(
                icon = LibraryGlyph.FILM,
                title = R.string.library_load_failed,
                action = R.string.library_retry,
                onAction = items::retry,
            )
            else -> {
                if (!scanning) {
                    EmptyPanel(
                        icon = when {
                            recent -> LibraryGlyph.CLOCK
                            favorites -> LibraryGlyph.STAR
                            else -> LibraryGlyph.FILM
                        },
                        title = when {
                            recent -> R.string.library_empty_recent
                            favorites -> R.string.library_empty_favorites
                            searching -> R.string.library_no_results
                            else -> R.string.library_empty_videos
                        },
                        description = when {
                            recent -> R.string.library_empty_recent_body
                            favorites -> R.string.library_empty_favorites_body
                            else -> null
                        },
                        action = if (!searching && !recent && !favorites) R.string.library_open_file else null,
                        onAction = onPickVideo,
                    )
                }
            }
        }
        return
    }

    if (grid) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = padding,
            verticalArrangement = gap,
            horizontalArrangement = gap,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items.itemCount, key = items.itemKey { it.uri }) { index ->
                items[index]?.let { item ->
                    VideoCard(item, repository, true, onOverride, onFavorite,
                        selected = item.uri in selected, selecting = selected.isNotEmpty(),
                        onSelect = { onSelect(item.uri) }, onDetails = { onDetails(item.uri) }) { onPlay(item) }
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = padding,
            verticalArrangement = gap,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items.itemCount, key = items.itemKey { it.uri }) { index ->
                items[index]?.let { item ->
                    VideoCard(item, repository, false, onOverride, onFavorite,
                        selected = item.uri in selected, selecting = selected.isNotEmpty(),
                        onSelect = { onSelect(item.uri) }, onDetails = { onDetails(item.uri) }) { onPlay(item) }
                }
            }
        }
    }
}

@Composable
private fun EmptyPanel(
    icon: LibraryGlyph,
    title: Int,
    description: Int? = null,
    action: Int? = null,
    secondaryAction: Int? = null,
    onAction: () -> Unit = {},
    onSecondary: () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.width(360.dp),
            ) {
                val lightFilm = icon == LibraryGlyph.FILM && LocalAppTheme.current == AppTheme.RCM_LIGHT
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (lightFilm) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (lightFilm) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    border = if (lightFilm) rcmCardBorder() else null,
                ) {
                    Glyph(icon, null, Modifier.padding(20.dp), size = 30.dp)
                }
                Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
                if (description != null) {
                    Text(
                        stringResource(description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                if (action != null) {
                    Button(onClick = onAction, colors = rcmButtonColors()) { Text(stringResource(action)) }
                }
                if (secondaryAction != null) {
                    TextButton(onClick = onSecondary) { Text(stringResource(secondaryAction)) }
                }
            }
        }
    }
}

internal fun VideoSort.label(): Int = when (this) {
    VideoSort.NAME -> R.string.library_sort_name
    VideoSort.DATE -> R.string.library_sort_date
    VideoSort.DURATION -> R.string.library_sort_duration
    VideoSort.SIZE -> R.string.library_sort_size
}
