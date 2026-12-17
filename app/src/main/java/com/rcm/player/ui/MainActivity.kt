package com.rcm.player.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.withResumed
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.paging.cachedIn
import androidx.annotation.StringRes
import com.rcm.player.R
import com.rcm.player.RcmApplication
import com.rcm.player.data.MediaAccess
import com.rcm.player.data.FileRemoval
import com.rcm.player.data.VideoFolder
import com.rcm.player.data.VideoRepository
import com.rcm.player.data.diagnostics.LocalPlaybackDiagnostics
import com.rcm.player.data.filter.FilterConfig
import com.rcm.player.data.filter.ItemOverride
import com.rcm.player.player.PlayerActivity
import com.rcm.player.player.readablePlaybackUri
import com.rcm.player.performance.PerformancePolicy
import com.rcm.player.scan.CatalogRescanWorker
import com.rcm.player.settings.AppSettings
import com.rcm.player.settings.HiddenVideoAccess
import com.rcm.player.settings.SettingsRepository
import com.rcm.player.settings.SettingsBackup
import com.rcm.player.settings.InvalidSettingsBackupException
import com.rcm.player.settings.UnsupportedSettingsBackupVersionException
import com.rcm.player.settings.currentMediaAccess
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class MainActivity : ComponentActivity() {
    private val app get() = application as RcmApplication
    private var resumeRequests by mutableIntStateOf(0)
    private var shortcutJob: Job? = null
    private var hasRequestedAccess = false
    private var hadAllFilesAccess = false
    private val library by viewModels<LibraryViewModel> {
        viewModelFactory {
            initializer {
                val app = application as RcmApplication
                LibraryViewModel(
                    app.videoRepository,
                    app.settingsRepository,
                    app.performance.state,
                    SettingsBackup(app, app.settingsRepository),
                    app.playbackDiagnostics,
                )
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { updateMediaAccess() }

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val uri = it.data?.data
        if (it.resultCode == RESULT_OK && uri != null && uri.scheme in setOf("content", "file")) {
            startActivity(
                PlayerActivity.intent(this, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        }
    }

    private val folderPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode != RESULT_OK) return@registerForActivityResult
        val result = it.data ?: return@registerForActivityResult
        val tree = result.data ?: return@registerForActivityResult
        library.addFolder(tree, result.flags) {
            Toast.makeText(this, R.string.phase3_folder_access_error, Toast.LENGTH_LONG).show()
        }
    }

    private val hiddenAuthentication = HiddenVideoAuthentication(this, ::completeHiddenAction)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hasRequestedAccess = savedInstanceState?.getBoolean(REQUESTED_ACCESS) ?: false
        hiddenAuthentication.restore(savedInstanceState)
        hadAllFilesAccess = allFilesGranted()
        updateMediaAccess()
        CatalogRescanWorker.schedule(this)
        val playStartup = savedInstanceState == null && intent.action == Intent.ACTION_MAIN && startupMotionEnabled()
        // Mantenha a janela nativa até o primeiro quadro com o tema real do DataStore.
        var themeReady = false
        val decor = window.decorView
        decor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!themeReady) return false
                decor.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
        setContent {
            val settings = library.settings.collectAsStateWithLifecycle(initialValue = null).value
                ?: return@setContent
            if (Build.VERSION.SDK_INT >= 31) {
                LaunchedEffect(settings.theme) {
                    splashScreen.setSplashScreenTheme(startupWindowTheme(settings.theme))
                }
            }
            val hiddenAccess by app.settingsRepository.hiddenAccess.collectAsState(HiddenVideoAccess())
            var showingStartup by remember { mutableStateOf(playStartup) }
            RcmTheme(settings) {
                val lightSystemBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    themeReady = true
                    val secureFlag = WindowManager.LayoutParams.FLAG_SECURE
                    if (!hiddenAccess.authenticated && window.attributes.flags and secureFlag != 0) {
                        window.clearFlags(secureFlag)
                    }
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightSystemBars
                        isAppearanceLightNavigationBars = lightSystemBars
                    }
                }
                Box(Modifier.fillMaxSize()) {
                    LibraryScreen(
                        model = library,
                        settings = settings,
                        hiddenAccess = hiddenAccess,
                        resumeRequests = resumeRequests,
                        onShowHidden = { visible -> changeHiddenVisibility(visible, hiddenAccess) },
                        onProtectHidden = { enabled ->
                            hiddenAuthentication.request(if (enabled) HiddenAction.ENABLE else HiddenAction.DISABLE)
                        },
                        onRequestAccess = ::requestVideoAccess,
                        onPickVideo = ::pickVideo,
                        onPickFolder = ::pickFolder,
                        onPlay = { item ->
                            shortcutJob?.cancel()
                            startActivity(PlayerActivity.intent(this@MainActivity, Uri.parse(item.uri)))
                        },
                    )
                    if (showingStartup) RcmStartup { showingStartup = false }
                }
            }
        }
        lifecycleScope.launch(Dispatchers.IO) { applicationContext.publishContinueWatchingShortcut() }
        if (savedInstanceState == null) handleShortcut(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcut(intent)
    }

    override fun onStop() {
        app.settingsRepository.lockHiddenVideos()
        shortcutJob?.cancel()
        super.onStop()
    }

    override fun onDestroy() {
        hiddenAuthentication.cancel()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        updateMediaAccess()
        val hasAllFilesAccess = allFilesGranted()
        if (hasAllFilesAccess != hadAllFilesAccess) {
            hadAllFilesAccess = hasAllFilesAccess
            library.refresh()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(REQUESTED_ACCESS, hasRequestedAccess)
        hiddenAuthentication.save(outState)
    }

    private fun handleShortcut(intent: Intent) {
        if (intent.action != ContinueWatchingAction) return
        shortcutJob?.cancel()
        resumeRequests++
        shortcutJob = lifecycleScope.launch {
            if (app.settingsRepository.settings.first().privateMode) return@launch
            val video = app.videoRepository.resumeCandidate() ?: return@launch
            val uri = Uri.parse(video.uri)
            if (withContext(Dispatchers.IO) { readablePlaybackUri(uri) }) {
                startActivity(PlayerActivity.intent(this@MainActivity, uri))
            }
        }
    }

    private fun changeHiddenVisibility(visible: Boolean, access: HiddenVideoAccess) {
        if (!access.ready) return
        if (visible && access.locked) {
            hiddenAuthentication.request(HiddenAction.SHOW)
        } else {
            if (!visible) app.settingsRepository.lockHiddenVideos()
            library.updateFilter { it.copy(showHidden = visible) }
        }
    }

    private fun completeHiddenAction(action: HiddenAction) {
        val preferences = app.settingsRepository
        lifecycleScope.launch {
            try {
                when (action) {
                    HiddenAction.SHOW -> {
                        preferences.update { current -> current.copy(filterConfig = current.filterConfig.copy(showHidden = true)) }
                        lifecycle.withResumed {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            preferences.unlockHiddenVideos()
                        }
                    }
                    HiddenAction.ENABLE, HiddenAction.DISABLE -> preferences.setHiddenProtection(action == HiddenAction.ENABLE)
                }
            } catch (_: IOException) {
                Toast.makeText(this@MainActivity, R.string.hidden_auth_save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun requestVideoAccess() {
        val required = videoPermissions()
        if (
            hasRequestedAccess && library.access.value == MediaAccess.NONE &&
            required.none(::shouldShowRequestPermissionRationale)
        ) {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
            return
        }
        hasRequestedAccess = true
        permissionLauncher.launch(required)
    }

    private fun updateMediaAccess() {
        library.updateAccess(currentMediaAccess())
    }

    private fun videoPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun pickVideo() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            picker.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.library_file_picker_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun pickFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        try {
            folderPicker.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.phase3_folder_access_error, Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        const val REQUESTED_ACCESS = "library_requested_access"
    }
}

internal data class VideoListRequest(
    val folder: VideoFolder? = null,
    val query: String = "",
    val recent: Boolean = false,
    val favorites: Boolean = false,
)

internal data class SettingsOperation(
    val running: Boolean = false,
    @StringRes val message: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
internal class LibraryViewModel(
    val repository: VideoRepository,
    private val preferences: SettingsRepository,
    val performance: StateFlow<PerformancePolicy>,
    private val backup: SettingsBackup,
    private val diagnostics: LocalPlaybackDiagnostics,
) : ViewModel() {
    private val mediaAccess = MutableStateFlow(MediaAccess.NONE)
    private val request = MutableStateFlow(VideoListRequest())
    private val backupOperation = MutableStateFlow(SettingsOperation())
    private val cacheOperation = MutableStateFlow(SettingsOperation())
    private val diagnosticOperation = MutableStateFlow(SettingsOperation())
    val access = mediaAccess.asStateFlow()
    val backupStatus = backupOperation.asStateFlow()
    val cacheStatus = cacheOperation.asStateFlow()
    val diagnosticStatus = diagnosticOperation.asStateFlow()
    val scanState = repository.scanState
    private val managingFiles = MutableStateFlow(false)
    val fileBusy = managingFiles.asStateFlow()
    val fileApprovals = FileApprovals()
    private val fileMessages = Channel<FileFeedback>(Channel.BUFFERED)
    val fileFeedback = fileMessages.receiveAsFlow()
    val monitoredFolders = repository.monitoredFolders
    // O primeiro valor precisa ser o tema salvo, inclusive após restaurar um backup.
    val settings = preferences.settings.shareIn(
        viewModelScope, SharingStarted.Eagerly, replay = 1,
    )
    val folders = repository.folders.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )
    val videos = combine(
        request,
        settings.map { it.sort to it.ascending }.distinctUntilChanged(),
    ) { list, sort -> list to sort }.flatMapLatest { (list, sort) ->
        repository.videos(list.folder, list.query, sort.first, sort.second, list.recent, list.favorites)
    }.cachedIn(viewModelScope)

    fun updateAccess(access: MediaAccess) {
        mediaAccess.value = access
        repository.setMediaAccess(access)
    }

    fun requestVideos(list: VideoListRequest) {
        request.value = list
    }

    fun refresh() {
        viewModelScope.launch { repository.refresh(full = true) }
    }

    fun addFolder(uri: Uri, flags: Int, onError: () -> Unit) {
        viewModelScope.launch {
            if (!repository.addFolder(uri, flags)) onError()
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { preferences.update(transform) }
    }

    fun clearThumbnailCache() {
        runSettingsOperation(cacheOperation, R.string.phase4_cache_cleared, R.string.phase4_cache_error) {
            if (!repository.clearThumbnailCache()) throw IOException("Thumbnail cache cleanup failed")
        }
    }

    fun exportSettings(uri: Uri) {
        runSettingsOperation(backupOperation, R.string.phase4_backup_saved, R.string.phase4_backup_error) {
            backup.exportTo(uri)
        }
    }

    fun restoreSettings(uri: Uri) {
        runSettingsOperation(backupOperation, R.string.phase4_backup_restored, R.string.phase4_backup_error) {
            backup.restoreFrom(uri)
        }
    }

    fun exportDiagnostics(uri: Uri) {
        runSettingsOperation(diagnosticOperation, R.string.phase4_diagnostics_saved, R.string.phase4_backup_error) {
            diagnostics.exportTo(uri)
        }
    }

    private fun runSettingsOperation(
        state: MutableStateFlow<SettingsOperation>,
        @StringRes success: Int,
        @StringRes failure: Int,
        action: suspend () -> Unit,
    ) {
        if (state.value.running) return
        state.value = SettingsOperation(running = true)
        viewModelScope.launch {
            val result = try {
                action()
                success
            } catch (_: InvalidSettingsBackupException) {
                R.string.phase4_backup_invalid
            } catch (_: UnsupportedSettingsBackupVersionException) {
                R.string.phase4_backup_version
            } catch (_: IOException) {
                failure
            } catch (_: SecurityException) {
                failure
            }
            state.value = SettingsOperation(message = result)
        }
    }

    fun updateFilter(transform: (FilterConfig) -> FilterConfig) {
        updateSettings { it.copy(filterConfig = transform(it.filterConfig)) }
    }

    fun setOverride(uri: String, value: ItemOverride) {
        viewModelScope.launch { repository.setOverride(uri, value) }
    }

    fun setFavorite(uri: String, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(uri, favorite) }
    }

    fun renameVideo(uri: String, name: String) = runFileAction {
        val changed = repository.renameVideo(uri, name, fileApprovals::ask)
        FileFeedback(if (changed) R.string.file_rename_done else R.string.file_operation_unfinished)
    }

    fun removeVideos(uris: List<String>, mode: FileRemoval) = runFileAction {
        val changed = repository.removeVideos(uris, mode, fileApprovals::ask)
        if (changed == 0) FileFeedback(R.string.file_operation_unfinished)
        else FileFeedback(R.string.file_removed_count, changed, uris.size)
    }

    private fun runFileAction(action: suspend () -> FileFeedback) {
        if (managingFiles.value) return
        managingFiles.value = true
        viewModelScope.launch {
            try {
                fileMessages.send(action())
            } catch (_: android.database.sqlite.SQLiteException) {
                fileMessages.send(FileFeedback(R.string.file_operation_unfinished))
            } catch (_: SecurityException) {
                fileMessages.send(FileFeedback(R.string.file_operation_unfinished))
            } finally { managingFiles.value = false }
        }
    }

    fun clearPlaybackHistory(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val message = try {
                repository.clearPlaybackHistory()
                R.string.library_history_cleared
            } catch (_: android.database.sqlite.SQLiteException) {
                R.string.library_history_error
            }
            onResult(message)
        }
    }

    fun enableFolder(folder: VideoFolder, enabled: Boolean) {
        viewModelScope.launch { repository.setFolderEnabled(folder, enabled) }
    }

    fun includeSubfolders(folder: VideoFolder, recursive: Boolean) {
        viewModelScope.launch { repository.setFolderRecursive(folder, recursive) }
    }

    fun excludeFolder(folder: VideoFolder, excluded: Boolean) {
        viewModelScope.launch { repository.setFolderExcluded(folder, excluded) }
    }

    fun removeFolder(treeUri: String) {
        viewModelScope.launch { repository.removeFolder(treeUri) }
    }
}
