package com.rcm.player.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.paging.cachedIn
import com.rcm.player.R
import com.rcm.player.RcmApplication
import com.rcm.player.data.MediaAccess
import com.rcm.player.data.VideoFolder
import com.rcm.player.data.VideoRepository
import com.rcm.player.player.PlayerActivity
import com.rcm.player.settings.AppSettings
import com.rcm.player.settings.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var hasRequestedAccess = false
    private val library by viewModels<LibraryViewModel> {
        viewModelFactory {
            initializer {
                val app = application as RcmApplication
                LibraryViewModel(app.videoRepository, app.settingsRepository)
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hasRequestedAccess = savedInstanceState?.getBoolean(REQUESTED_ACCESS) ?: false
        updateMediaAccess()
        setContent {
            val settings = library.settings.collectAsStateWithLifecycle().value
            RcmTheme(settings) {
                val lightSystemBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightSystemBars
                        isAppearanceLightNavigationBars = lightSystemBars
                    }
                }
                LibraryScreen(
                    model = library,
                    settings = settings,
                    onRequestAccess = ::requestVideoAccess,
                    onPickVideo = ::pickVideo,
                    onPlay = { item ->
                        startActivity(
                            PlayerActivity.intent(this, Uri.parse(item.uri)),
                        )
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateMediaAccess()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(REQUESTED_ACCESS, hasRequestedAccess)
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
        val access = when {
            Build.VERSION.SDK_INT >= 33 && isGranted(Manifest.permission.READ_MEDIA_VIDEO) ->
                MediaAccess.FULL
            Build.VERSION.SDK_INT >= 34 &&
                isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> MediaAccess.PARTIAL
            Build.VERSION.SDK_INT < 33 && isGranted(Manifest.permission.READ_EXTERNAL_STORAGE) ->
                MediaAccess.FULL
            else -> MediaAccess.NONE
        }
        library.updateAccess(access)
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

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

    private companion object {
        const val REQUESTED_ACCESS = "library_requested_access"
    }
}

internal data class VideoListRequest(
    val folder: VideoFolder? = null,
    val query: String = "",
    val recent: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
internal class LibraryViewModel(
    val repository: VideoRepository,
    private val preferences: SettingsRepository,
) : ViewModel() {
    private val mediaAccess = MutableStateFlow(MediaAccess.NONE)
    private val request = MutableStateFlow(VideoListRequest())
    val access = mediaAccess.asStateFlow()
    val scanState = repository.scanState
    val settings = preferences.settings.stateIn(
        viewModelScope, SharingStarted.Eagerly, AppSettings(),
    )
    val folders = repository.folders.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )
    val videos = combine(
        request,
        settings.map { it.sort to it.ascending }.distinctUntilChanged(),
    ) { list, sort -> list to sort }.flatMapLatest { (list, sort) ->
        repository.videos(list.folder, list.query, sort.first, sort.second, list.recent)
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

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { preferences.update(transform) }
    }
}
