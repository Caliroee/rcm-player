package com.rcm.player.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rcm.player.BuildConfig
import com.rcm.player.R
import com.rcm.player.data.MediaAccess
import com.rcm.player.settings.AppSettings
import com.rcm.player.settings.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal enum class SettingsSection { OVERVIEW, DEFAULT_PLAYER, APP_ICON, ABOUT, LICENSES }

private enum class ChoiceDialog {
    THEME, SEEK, SUBTITLE_SIZE, SUBTITLE_COLOR, SUBTITLE_BACKGROUND, SUBTITLE_POSITION,
    AUDIO_LANGUAGE, SUBTITLE_LANGUAGE,
}

@Composable
internal fun SettingsContent(
    model: LibraryViewModel,
    page: SettingsSection,
    settings: AppSettings,
    access: MediaAccess,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onAccess: () -> Unit,
    onPickVideo: () -> Unit,
    onRefresh: () -> Unit,
    onDefaultApps: () -> Unit,
    onAppIcon: () -> Unit,
    onAbout: () -> Unit,
    onLicenses: () -> Unit,
    onMonitoredFolders: () -> Unit,
    onFilteredVideos: () -> Unit,
    onFilters: () -> Unit,
) {
    when (page) {
        SettingsSection.DEFAULT_PLAYER -> DefaultPlayerHelp()
        SettingsSection.APP_ICON -> LauncherIconSettings()
        SettingsSection.ABOUT -> AboutContent(onLicenses)
        SettingsSection.LICENSES -> LicensesContent()
        SettingsSection.OVERVIEW -> SettingsOverview(
            model,
            settings,
            access,
            onUpdate,
            onAccess,
            onPickVideo,
            onRefresh,
            onDefaultApps,
            onAppIcon,
            onAbout,
            onMonitoredFolders,
            onFilteredVideos,
            onFilters,
        )
    }
}

@Composable
private fun SettingsOverview(
    model: LibraryViewModel,
    settings: AppSettings,
    access: MediaAccess,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onAccess: () -> Unit,
    onPickVideo: () -> Unit,
    onRefresh: () -> Unit,
    onDefaultApps: () -> Unit,
    onAppIcon: () -> Unit,
    onAbout: () -> Unit,
    onMonitoredFolders: () -> Unit,
    onFilteredVideos: () -> Unit,
    onFilters: () -> Unit,
) {
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf<ChoiceDialog?>(null) }
    val backupPicker = rememberBackupPicker(model)
    val exportDiagnostics = rememberDiagnosticsPicker(model)
    SettingsList {
        item {
            PreferenceGroup(R.string.library_settings_library) {
                SettingRow(stringResource(R.string.phase3_monitored_folders), onClick = onMonitoredFolders)
                HorizontalDivider()
                SettingRow(stringResource(R.string.phase3_filters), onClick = onFilters)
                HorizontalDivider()
                SettingRow(stringResource(R.string.phase3_filtered_videos), onClick = onFilteredVideos)
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.library_open_file),
                    onClick = onPickVideo,
                )
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.library_storage_access),
                    description = stringResource(access.label()),
                    onClick = {
                        if (access == MediaAccess.PARTIAL) onAccess()
                        else {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        }
                    },
                )
                HorizontalDivider()
                SettingRow(stringResource(R.string.library_refresh), onClick = onRefresh)
            }
        }
        item {
            PreferenceGroup(R.string.library_settings_playback) {
                SettingRow(
                    title = stringResource(R.string.library_seek_step),
                    description = stringResource(R.string.library_seconds, settings.seekSeconds),
                    onClick = { dialog = ChoiceDialog.SEEK },
                )
            }
        }
        item {
            PreferenceGroup(R.string.phase4_video_settings) {
                ToggleSetting(
                    title = stringResource(R.string.library_software_decoding),
                    checked = settings.preferSoftwareDecoder,
                    onChange = { value -> onUpdate { it.copy(preferSoftwareDecoder = value) } },
                )
            }
        }
        item {
            PreferenceGroup(R.string.phase4_audio_settings) {
                SettingRow(
                    title = stringResource(R.string.library_preferred_audio),
                    description = stringResource(languageLabel(settings.preferredAudioLanguage)),
                    onClick = { dialog = ChoiceDialog.AUDIO_LANGUAGE },
                )
            }
        }
        item {
            PreferenceGroup(R.string.phase3_background_group) {
                if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                    ToggleSetting(
                        title = stringResource(R.string.phase3_auto_pip),
                        description = stringResource(R.string.phase3_auto_pip_info),
                        checked = settings.autoPictureInPicture,
                        onChange = { value -> onUpdate { it.copy(autoPictureInPicture = value) } },
                    )
                    HorizontalDivider()
                }
                ToggleSetting(
                    title = stringResource(R.string.phase3_background_audio),
                    description = stringResource(R.string.phase3_background_audio_info),
                    checked = settings.backgroundAudio,
                    onChange = { value -> onUpdate { it.copy(backgroundAudio = value) } },
                )
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.phase3_battery),
                    description = stringResource(R.string.phase3_battery_info),
                    onClick = {
                        context.startPhase3Settings(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                        )
                    },
                )
            }
        }
        item {
            PreferenceGroup(R.string.library_settings_gestures) {
                ToggleSetting(
                    title = stringResource(R.string.library_double_tap),
                    checked = settings.doubleTapEnabled,
                    onChange = { value -> onUpdate { it.copy(doubleTapEnabled = value) } },
                )
                HorizontalDivider()
                ToggleSetting(
                    title = stringResource(R.string.library_horizontal_swipe),
                    checked = settings.swipeSeekEnabled,
                    onChange = { value -> onUpdate { it.copy(swipeSeekEnabled = value) } },
                )
                HorizontalDivider()
                ToggleSetting(
                    title = stringResource(R.string.library_vertical_swipe),
                    checked = settings.verticalGesturesEnabled,
                    onChange = { value -> onUpdate { it.copy(verticalGesturesEnabled = value) } },
                )
                HorizontalDivider()
                ToggleSetting(
                    title = stringResource(R.string.library_hold_speed),
                    checked = settings.holdSpeedEnabled,
                    onChange = { value -> onUpdate { it.copy(holdSpeedEnabled = value) } },
                )
                HorizontalDivider()
                ToggleSetting(
                    title = stringResource(R.string.library_pinch),
                    checked = settings.pinchZoomEnabled,
                    onChange = { value -> onUpdate { it.copy(pinchZoomEnabled = value) } },
                )
            }
        }
        item {
            PreferenceGroup(R.string.library_settings_subtitles) {
                SettingRow(
                    title = stringResource(R.string.library_subtitle_size),
                    description = stringResource(
                        R.string.library_percent,
                        (settings.subtitleScale * 100).toInt(),
                    ),
                    onClick = { dialog = ChoiceDialog.SUBTITLE_SIZE },
                )
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.library_preferred_subtitle),
                    description = stringResource(languageLabel(settings.preferredSubtitleLanguage)),
                    onClick = { dialog = ChoiceDialog.SUBTITLE_LANGUAGE },
                )
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.library_subtitle_color),
                    description = stringResource(
                        subtitleColors[settings.subtitleTextArgb] ?: R.string.library_subtitle_custom,
                    ),
                    onClick = { dialog = ChoiceDialog.SUBTITLE_COLOR },
                )
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.library_subtitle_background),
                    description = stringResource(
                        subtitleBackgrounds[settings.subtitleBackgroundArgb] ?: R.string.library_subtitle_custom,
                    ),
                    onClick = { dialog = ChoiceDialog.SUBTITLE_BACKGROUND },
                )
                HorizontalDivider()
                ToggleSetting(
                    title = stringResource(R.string.library_subtitle_outline),
                    checked = settings.subtitleEdgeEnabled,
                    onChange = { value -> onUpdate { it.copy(subtitleEdgeEnabled = value) } },
                )
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.library_subtitle_position),
                    description = stringResource(
                        R.string.library_subtitle_offset,
                        (settings.subtitleBottomPadding * 100).toInt(),
                    ),
                    onClick = { dialog = ChoiceDialog.SUBTITLE_POSITION },
                )
            }
        }
        item {
            PreferenceGroup(R.string.library_appearance) {
                SettingRow(
                    title = stringResource(R.string.library_theme),
                    description = stringResource(settings.theme.label()),
                    onClick = { dialog = ChoiceDialog.THEME },
                )
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.library_launcher_icon),
                    onClick = onAppIcon,
                )
                if (Build.VERSION.SDK_INT >= 33) {
                    HorizontalDivider()
                    SettingRow(
                        title = stringResource(R.string.library_app_language),
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APP_LOCALE_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    )
                }
            }
        }
        item {
            PerformanceSettings(model, settings)
        }
        item {
            PreferenceGroup(R.string.library_privacy) {
                ToggleSetting(
                    title = stringResource(R.string.library_private_mode),
                    description = stringResource(R.string.library_private_mode_body),
                    checked = settings.privateMode,
                    onChange = { value -> onUpdate { it.copy(privateMode = value) } },
                )
                HorizontalDivider()
                DiagnosticSettings(model, exportDiagnostics)
            }
        }
        item {
            BackupSettings(model, backupPicker)
        }
        item {
            PreferenceGroup(R.string.library_settings_help) {
                SettingRow(stringResource(R.string.library_default_player), onClick = onDefaultApps)
                HorizontalDivider()
                SettingRow(stringResource(R.string.library_about), onClick = onAbout)
            }
        }
    }
    dialog?.let {
        SettingsChoices(it, settings, onDismiss = { dialog = null }, onUpdate = onUpdate)
    }
}

@Composable
internal fun SettingsList(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }
}

@Composable
internal fun PreferenceGroup(label: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(label),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = rcmCardBorder(),
        ) { Column { content() } }
    }
}

@Composable
internal fun SettingRow(title: String, description: String? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingLabel(title, description, Modifier.weight(1f))
            Glyph(LibraryGlyph.CHEVRON, null, size = 18.dp)
        }
    }
}

@Composable
internal fun ToggleSetting(
    title: String,
    description: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .heightIn(min = 44.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingLabel(title, description, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SettingLabel(title: String, description: String?, modifier: Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (description != null) {
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class Choice(
    val title: String,
    val active: Boolean,
    val update: (AppSettings) -> AppSettings,
)

private val subtitleColors = linkedMapOf(
    0xFFFFFFFF.toInt() to R.string.library_subtitle_white,
    0xFFFFE26D.toInt() to R.string.library_subtitle_yellow,
    0xFF66EBFF.toInt() to R.string.library_subtitle_cyan,
)

private val subtitleBackgrounds = linkedMapOf(
    0x99000000.toInt() to R.string.library_subtitle_translucent,
    0xFF000000.toInt() to R.string.library_subtitle_opaque,
    0 to R.string.library_subtitle_clear,
)

@Composable
private fun SettingsChoices(
    mode: ChoiceDialog,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    val title = when (mode) {
        ChoiceDialog.THEME -> R.string.library_theme
        ChoiceDialog.SEEK -> R.string.library_seek_step
        ChoiceDialog.SUBTITLE_SIZE -> R.string.library_subtitle_size
        ChoiceDialog.SUBTITLE_COLOR -> R.string.library_subtitle_color
        ChoiceDialog.SUBTITLE_BACKGROUND -> R.string.library_subtitle_background
        ChoiceDialog.SUBTITLE_POSITION -> R.string.library_subtitle_position
        ChoiceDialog.AUDIO_LANGUAGE -> R.string.library_preferred_audio
        ChoiceDialog.SUBTITLE_LANGUAGE -> R.string.library_preferred_subtitle
    }
    val choices = when (mode) {
        ChoiceDialog.THEME -> AppTheme.entries.map { theme ->
            Choice(stringResource(theme.label()), settings.theme == theme) { it.copy(theme = theme) }
        }
        ChoiceDialog.SEEK -> listOf(5, 10, 15, 30).map { seconds ->
            Choice(stringResource(R.string.library_seconds, seconds), settings.seekSeconds == seconds) {
                it.copy(seekSeconds = seconds)
            }
        }
        ChoiceDialog.SUBTITLE_SIZE -> listOf(0.75f, 1f, 1.25f, 1.5f, 2f).map { scale ->
            Choice(stringResource(R.string.library_percent, (scale * 100).toInt()), settings.subtitleScale == scale) {
                it.copy(subtitleScale = scale)
            }
        }
        ChoiceDialog.SUBTITLE_COLOR -> subtitleColors.map { (color, label) ->
            Choice(stringResource(label), settings.subtitleTextArgb == color) { it.copy(subtitleTextArgb = color) }
        }
        ChoiceDialog.SUBTITLE_BACKGROUND -> subtitleBackgrounds.map { (color, label) ->
            Choice(stringResource(label), settings.subtitleBackgroundArgb == color) {
                it.copy(subtitleBackgroundArgb = color)
            }
        }
        ChoiceDialog.SUBTITLE_POSITION -> listOf(4, 8, 20, 35).map { percent ->
            val padding = percent / 100f
            Choice(
                stringResource(R.string.library_subtitle_offset, percent),
                settings.subtitleBottomPadding == padding,
            ) { it.copy(subtitleBottomPadding = padding) }
        }
        ChoiceDialog.AUDIO_LANGUAGE -> listOf("pt-BR", "pt", "en").map { language ->
            Choice(stringResource(languageLabel(language)), settings.preferredAudioLanguage == language) {
                it.copy(preferredAudioLanguage = language)
            }
        }
        ChoiceDialog.SUBTITLE_LANGUAGE -> listOf("pt-BR", "pt", "en").map { language ->
            Choice(stringResource(languageLabel(language)), settings.preferredSubtitleLanguage == language) {
                it.copy(preferredSubtitleLanguage = language)
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            LazyColumn(Modifier.selectableGroup().heightIn(max = 360.dp)) {
                items(choices.size) { index ->
                    val choice = choices[index]
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                            selected = choice.active,
                            role = Role.RadioButton,
                            onClick = {
                                onUpdate(choice.update)
                                onDismiss()
                            },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = choice.active, onClick = null)
                        Text(choice.title)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.library_cancel)) }
        },
    )
}

@Composable
private fun DefaultPlayerHelp() {
    val context = LocalContext.current
    var pageUnavailable by rememberSaveable { mutableStateOf(false) }
    SettingsList {
        item {
            Text(stringResource(R.string.library_default_player_help), style = MaterialTheme.typography.bodyLarge)
        }
        item {
            Button(
                colors = rcmButtonColors(),
                onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                    } catch (_: ActivityNotFoundException) {
                        pageUnavailable = true
                    }
                },
            ) {
                Text(stringResource(R.string.library_open_default_settings))
            }
        }
        if (pageUnavailable) {
            item { Text(stringResource(R.string.library_open_default_unavailable)) }
        }
    }
}

@Composable
private fun AboutContent(onLicenses: () -> Unit) {
    var showAcknowledgments by rememberSaveable { mutableStateOf(false) }
    SettingsList {
        item {
            PrimaryTabRow(selectedTabIndex = if (showAcknowledgments) 1 else 0) {
                Tab(
                    selected = !showAcknowledgments,
                    onClick = { showAcknowledgments = false },
                    text = { Text(stringResource(R.string.library_about)) },
                )
                Tab(
                    selected = showAcknowledgments,
                    onClick = { showAcknowledgments = true },
                    text = { Text(stringResource(R.string.library_acknowledgments)) },
                )
            }
        }
        if (showAcknowledgments) {
            item { Acknowledgment(R.string.acknowledgment_wilson_name, R.string.acknowledgment_wilson) }
            item { Acknowledgment(R.string.acknowledgment_lorraine_name, R.string.acknowledgment_lorraine) }
            item { Acknowledgment(R.string.acknowledgment_gabriel_name, R.string.acknowledgment_gabriel) }
            item { Acknowledgment(R.string.acknowledgment_renato_name, R.string.acknowledgment_renato) }
            return@SettingsList
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(rcmLogoResource()),
                    contentDescription = null,
                    modifier = Modifier.size(84.dp),
                )
                Column {
                    Text(stringResource(R.string.library_brand), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.library_version, BuildConfig.VERSION_NAME))
                }
            }
        }
        item {
            Text(stringResource(R.string.library_about_body), style = MaterialTheme.typography.bodyLarge)
        }
        item {
            Text(stringResource(R.string.library_about_credit), style = MaterialTheme.typography.labelLarge)
        }
        item {
            TextButton(onClick = onLicenses) { Text(stringResource(R.string.library_licenses)) }
        }
    }
}

@Composable
private fun Acknowledgment(name: Int, message: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(name),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Text(stringResource(message), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun LicensesContent() {
    val resources = LocalContext.current.resources
    val errorText = stringResource(R.string.library_licenses_unavailable)
    val notice by produceState<List<String>?>(null, resources, errorText) {
        value = withContext(Dispatchers.IO) {
            try {
                resources.openRawResource(R.raw.third_party_licenses).bufferedReader().useLines { lines ->
                    lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
                }
            } catch (_: IOException) {
                listOf(errorText)
            }
        }
    }
    val lines = notice
    if (lines == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        SettingsList {
            items(lines.size) { row -> Text(lines[row], style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

private fun AppTheme.label(): Int = when (this) {
    AppTheme.RCM_DARK -> R.string.library_theme_rcm_dark
    AppTheme.RCM_LIGHT -> R.string.library_theme_rcm_light
    AppTheme.RCM_BRAND_IMPACT -> R.string.library_theme_rcm_impact
    AppTheme.SYSTEM -> R.string.library_theme_system
    AppTheme.LIGHT -> R.string.library_theme_light
    AppTheme.DARK -> R.string.library_theme_dark
    AppTheme.AMOLED -> R.string.library_theme_amoled
    AppTheme.DYNAMIC -> R.string.library_theme_dynamic
}

private fun MediaAccess.label(): Int = when (this) {
    MediaAccess.NONE -> R.string.library_access_none
    MediaAccess.PARTIAL -> R.string.library_partial_title
    MediaAccess.FULL -> R.string.library_access_full
}

private fun languageLabel(tag: String): Int = when (tag.lowercase()) {
    "pt-br" -> R.string.library_language_pt_br
    "pt" -> R.string.library_language_pt
    "en" -> R.string.library_language_en
    else -> R.string.library_language_default
}
