package com.rcm.player.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.rcm.player.R
import com.rcm.player.data.MediaAccess
import com.rcm.player.data.filter.FilterConfig
import com.rcm.player.settings.HiddenVideoAccess
import com.rcm.player.data.filter.FilterProfile
import com.rcm.player.data.filter.FilterReason
import com.rcm.player.data.filter.ItemOverride
import com.rcm.player.settings.AppSettings

@Composable
internal fun MonitoredFoldersContent(
    model: LibraryViewModel,
    settings: AppSettings,
    onPickFolder: () -> Unit,
) {
    val folders by model.monitoredFolders.collectAsStateWithLifecycle(emptyList())
    val context = LocalContext.current
    var hasFilePermission by remember { mutableStateOf(allFilesGranted()) }
    LifecycleResumeEffect(Unit) {
        hasFilePermission = allFilesGranted()
        onPauseOrDispose {}
    }
    SettingsList {
        item {
            Text(stringResource(R.string.phase3_folder_picker_info))
            Button(onClick = onPickFolder, modifier = Modifier.padding(top = 12.dp), colors = rcmButtonColors()) {
                Text(stringResource(R.string.phase3_add_folder))
            }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            item {
                PreferenceGroup(R.string.phase3_advanced_mode) {
                    ToggleSetting(
                        title = stringResource(R.string.phase3_use_all_files),
                        description = stringResource(R.string.phase3_all_files_info),
                        checked = settings.useAllFiles,
                        onChange = { value -> model.updateSettings { it.copy(useAllFiles = value) } },
                    )
                    if (settings.useAllFiles) {
                        HorizontalDivider()
                        SettingRow(
                            title = stringResource(R.string.phase3_manage_all_files),
                            description = stringResource(
                                if (hasFilePermission) R.string.phase3_granted else R.string.phase3_not_granted,
                            ),
                            onClick = {
                                context.startPhase3Settings(
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.fromParts("package", context.packageName, null),
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        }
        if (folders.isEmpty()) {
            item { Text(stringResource(R.string.phase3_no_monitored_folders)) }
        }
        items(folders, key = { it.treeUri ?: it.folder.key }) { entry ->
            val folder = entry.folder
            var expanded by rememberSaveable { mutableStateOf(false) }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    val count = pluralStringResource(R.plurals.phase3_folder_count, folder.count, folder.count)
                    val path = folder.relativePath.trimEnd('/')
                    SettingRow(
                        title = if (entry.treeUri != null) folder.name else folderName(folder),
                        description = listOfNotNull(
                            path.takeIf { it.isNotEmpty() && it != folder.name },
                            count,
                            if (entry.available) null else stringResource(R.string.phase3_folder_unavailable),
                        ).joinToString("\n"),
                        onClick = { expanded = !expanded },
                    )
                    if (expanded) {
                        HorizontalDivider()
                        ToggleSetting(
                            title = stringResource(R.string.phase3_folder_enabled),
                            checked = entry.enabled && !entry.excluded,
                            onChange = { model.enableFolder(folder, it) },
                        )
                        ToggleSetting(
                            title = stringResource(R.string.phase3_include_subfolders),
                            checked = entry.recursive,
                            onChange = { model.includeSubfolders(folder, it) },
                        )
                        ToggleSetting(
                            title = stringResource(R.string.phase3_folder_excluded),
                            checked = entry.excluded,
                            onChange = { model.excludeFolder(folder, it) },
                        )
                        entry.treeUri?.let { tree ->
                            TextButton(onClick = { model.removeFolder(tree) }) {
                                Text(stringResource(R.string.phase3_remove_folder))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CatalogFilterSettings(
    config: FilterConfig,
    hiddenAccess: HiddenVideoAccess,
    update: ((FilterConfig) -> FilterConfig) -> Unit,
    onShowHidden: (Boolean) -> Unit,
    onProtectHidden: (Boolean) -> Unit,
) {
    var profileMenu by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    SettingsList {
        item {
            PreferenceGroup(R.string.phase3_filters) {
                Box {
                    SettingRow(
                        title = stringResource(R.string.phase3_filter_profile),
                        description = stringResource(config.profile.label()),
                        onClick = { profileMenu = true },
                    )
                    DropdownMenu(expanded = profileMenu, onDismissRequest = { profileMenu = false }) {
                        FilterProfile.entries.forEach { profile ->
                            DropdownMenuItem(
                                text = { Text(stringResource(profile.label())) },
                                onClick = {
                                    profileMenu = false
                                    if (profile == FilterProfile.CUSTOM && config.profile != FilterProfile.CUSTOM) {
                                        editing = true
                                    } else {
                                        update { it.copy(profile = profile) }
                                    }
                                },
                                trailingIcon = if (config.profile == profile) {
                                    { Glyph(LibraryGlyph.CHECK, null) }
                                } else null,
                            )
                        }
                    }
                }
                HorizontalDivider()
                SettingRow(
                    title = stringResource(R.string.phase3_edit_rules),
                    description = stringResource(R.string.phase3_edit_rules_info),
                    onClick = { editing = true },
                )
            }
        }
        item {
            PreferenceGroup(R.string.phase3_visibility) {
                ToggleSetting(
                    title = stringResource(R.string.phase3_show_hidden),
                    description = stringResource(R.string.phase3_show_hidden_info),
                    checked = config.showHidden && !hiddenAccess.locked,
                    onChange = onShowHidden,
                )
                HorizontalDivider()
                ToggleSetting(
                    title = stringResource(R.string.hidden_protect),
                    description = stringResource(R.string.hidden_protect_info),
                    checked = hiddenAccess.protected,
                    onChange = onProtectHidden,
                )
                HorizontalDivider()
                ToggleSetting(
                    title = stringResource(R.string.phase3_include_statuses),
                    description = stringResource(R.string.phase3_include_statuses_info),
                    checked = config.includeStatuses,
                    onChange = { value -> update { it.copy(includeStatuses = value) } },
                )
            }
        }
    }
    if (editing) {
        CustomFilterDialog(
            config = config,
            onDismiss = { editing = false },
            onSave = { duration, size, resolution, folders, globs ->
                update {
                    it.copy(
                        profile = FilterProfile.CUSTOM,
                        minimumDurationMs = duration,
                        minimumSizeBytes = size,
                        minimumResolutionPx = resolution,
                        excludedFolders = folders,
                        excludedGlobs = globs,
                    )
                }
                editing = false
            },
        )
    }
}

@Composable
private fun CustomFilterDialog(
    config: FilterConfig,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Int, List<String>, List<String>) -> Unit,
) {
    val thresholds = config.thresholds
    var duration by rememberSaveable { mutableStateOf((thresholds.minimumDurationMs / 1_000).toString()) }
    var size by rememberSaveable { mutableStateOf((thresholds.minimumSizeBytes / 1_000).toString()) }
    var resolution by rememberSaveable { mutableStateOf(thresholds.minimumResolutionPx.toString()) }
    var folders by rememberSaveable { mutableStateOf(config.excludedFolders.joinToString("\n")) }
    var globs by rememberSaveable { mutableStateOf(config.excludedGlobs.joinToString("\n")) }
    val durationValue = duration.toLongOrNull()?.takeIf { it in 0..Long.MAX_VALUE / 1_000 }
    val sizeValue = size.toLongOrNull()?.takeIf { it in 0..Long.MAX_VALUE / 1_000 }
    val resolutionValue = resolution.toIntOrNull()?.takeIf { it >= 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.phase3_edit_rules)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.phase3_threshold_help))
                ThresholdField(duration, { duration = it }, R.string.phase3_min_duration)
                ThresholdField(size, { size = it }, R.string.phase3_min_size)
                ThresholdField(resolution, { resolution = it }, R.string.phase3_min_resolution)
                OutlinedTextField(
                    value = folders,
                    onValueChange = { folders = it },
                    label = { Text(stringResource(R.string.phase3_excluded_paths)) },
                    supportingText = { Text(stringResource(R.string.phase3_excluded_paths_info)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
                OutlinedTextField(
                    value = globs,
                    onValueChange = { globs = it },
                    label = { Text(stringResource(R.string.phase3_excluded_globs)) },
                    supportingText = { Text(stringResource(R.string.phase3_excluded_globs_info)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = durationValue != null && sizeValue != null && resolutionValue != null,
                onClick = {
                    if (durationValue != null && sizeValue != null && resolutionValue != null) {
                        onSave(durationValue * 1_000, sizeValue * 1_000, resolutionValue, folders.rules(), globs.rules())
                    }
                },
            ) { Text(stringResource(R.string.phase3_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.library_cancel)) } },
    )
}

@Composable
private fun ThresholdField(value: String, onChange: (String) -> Unit, label: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}

@Composable
internal fun FilteredVideosContent(model: LibraryViewModel) {
    val pages = remember(model.repository) { model.repository.filteredVideos() }.collectAsLazyPagingItems()
    val scan by model.scanState.collectAsStateWithLifecycle()
    val refresh = pages.loadState.refresh
    val access by model.access.collectAsStateWithLifecycle()
    val alternateAccess by model.repository.hasAlternateAccess.collectAsStateWithLifecycle()
    val partialIndexReady by model.repository.isPartialIndexReady.collectAsStateWithLifecycle()
    if ((access == MediaAccess.NONE && !alternateAccess) ||
        (access == MediaAccess.PARTIAL && !partialIndexReady)
    ) {
        SettingsList { item { Text(stringResource(R.string.phase3_filtered_info)) } }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.phase3_filtered_info))
            TextButton(onClick = model::refresh, enabled = !scan.running) {
                Text(stringResource(R.string.library_refresh))
            }
        }
        if (pages.itemCount == 0) {
            item {
                when {
                    refresh is LoadState.Loading || scan.running -> CircularProgressIndicator()
                    refresh is LoadState.Error -> Button(onClick = pages::retry) {
                        Text(stringResource(R.string.library_retry))
                    }
                    else -> Text(stringResource(R.string.phase3_no_filtered_videos))
                }
            }
        }
        items(pages.itemCount, key = pages.itemKey { it.video.uri }) { index ->
            pages[index]?.let { item ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.video.name, style = MaterialTheme.typography.titleSmall)
                            item.reasons.forEach { reason ->
                                Text(
                                    stringResource(reason.label()),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        FilterItemMenu(item.video.name) { model.setOverride(item.video.uri, it) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FilterItemMenu(
    name: String,
    favorite: Boolean = false,
    onFavorite: ((Boolean) -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
    onDetails: (() -> Unit)? = null,
    onChange: (ItemOverride) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            val label = if (onFavorite != null) R.string.library_video_actions else R.string.phase3_item_options
            Glyph(LibraryGlyph.MORE, stringResource(label, name))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (onSelect != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.file_select)) }, onClick = {
                    expanded = false
                    onSelect()
                })
            }
            if (onDetails != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.player_details)) }, onClick = {
                    expanded = false
                    onDetails()
                })
            }
            if (onFavorite != null) {
                DropdownMenuItem(
                    text = {
                        Text(stringResource(if (favorite) R.string.library_remove_favorite else R.string.library_add_favorite))
                    },
                    leadingIcon = { Glyph(LibraryGlyph.STAR, null) },
                    onClick = {
                        expanded = false
                        onFavorite(!favorite)
                    },
                )
                HorizontalDivider()
            }
            ItemOverride.entries.forEach { rule ->
                DropdownMenuItem(
                    text = {
                        Text(stringResource(when (rule) {
                            ItemOverride.DEFAULT -> R.string.phase3_use_profile
                            ItemOverride.ALWAYS_SHOW -> R.string.phase3_always_show
                            ItemOverride.ALWAYS_HIDE -> R.string.phase3_always_hide
                        }))
                    },
                    onClick = {
                        expanded = false
                        onChange(rule)
                    },
                )
            }
        }
    }
}

private fun FilterProfile.label(): Int = when (this) {
    FilterProfile.STANDARD -> R.string.phase3_profile_standard
    FilterProfile.STRICT -> R.string.phase3_profile_strict
    FilterProfile.SHOW_ALL -> R.string.phase3_profile_all
    FilterProfile.CUSTOM -> R.string.phase3_profile_custom
}

private fun FilterReason.label(): Int = when (this) {
    FilterReason.STATUS_SOURCE_DISABLED -> R.string.phase3_reason_status
    FilterReason.MANUALLY_HIDDEN -> R.string.phase3_reason_manual
    FilterReason.NOMEDIA_ANCESTOR -> R.string.phase3_reason_nomedia
    FilterReason.DOT_NAME -> R.string.phase3_reason_dot
    FilterReason.TYPE_UNRECOGNIZED -> R.string.phase3_reason_type
    FilterReason.NO_VIDEO_TRACK -> R.string.phase3_reason_no_video
    FilterReason.VIDEO_TRACK_UNCONFIRMED -> R.string.phase3_reason_unconfirmed
    FilterReason.CUSTOM_EXCLUSION -> R.string.phase3_reason_custom
    FilterReason.TRASH_OR_PENDING_PATH -> R.string.phase3_reason_trash
    FilterReason.CACHE_OR_TEMP_PATH -> R.string.phase3_reason_cache
    FilterReason.OEM_THEME_OR_WALLPAPER -> R.string.phase3_reason_theme
    FilterReason.MESSENGER_ANIMATION -> R.string.phase3_reason_animation
    FilterReason.APP_OR_GAME_ASSET -> R.string.phase3_reason_asset
    FilterReason.MOTION_PHOTO_CLIP -> R.string.phase3_reason_motion
    FilterReason.BELOW_MIN_DURATION -> R.string.phase3_reason_duration
    FilterReason.BELOW_MIN_SIZE -> R.string.phase3_reason_size
    FilterReason.BELOW_MIN_RESOLUTION -> R.string.phase3_reason_resolution
}

private fun String.rules(): List<String> =
    lineSequence().map(String::trim).filter(String::isNotEmpty).distinct().toList()

internal fun allFilesGranted(): Boolean =
    Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

internal fun Context.startPhase3Settings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.phase3_settings_unavailable, Toast.LENGTH_SHORT).show()
    }
}
