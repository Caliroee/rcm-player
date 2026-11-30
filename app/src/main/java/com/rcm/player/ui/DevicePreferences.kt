package com.rcm.player.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rcm.player.R
import com.rcm.player.performance.PerformanceProfile
import com.rcm.player.settings.AppSettings

@Composable
internal fun PerformanceSettings(model: LibraryViewModel, settings: AppSettings) {
    val policy by model.performance.collectAsStateWithLifecycle()
    val cacheStatus by model.cacheStatus.collectAsStateWithLifecycle()
    var profileDialog by rememberSaveable { mutableStateOf(false) }
    var cacheDialog by rememberSaveable { mutableStateOf(false) }
    PreferenceGroup(R.string.phase4_performance) {
        SettingRow(
            title = stringResource(R.string.phase4_performance_profile),
            description = stringResource(
                R.string.phase4_effective_profile,
                stringResource(settings.performanceProfile.label()),
                stringResource(policy.effectiveProfile.label()),
            ),
            onClick = { profileDialog = true },
        )
        HorizontalDivider()
        SettingRow(
            title = stringResource(R.string.phase4_cache_limit),
            description = stringResource(R.string.phase4_cache_size, policy.diskCacheLimitMb),
            onClick = { cacheDialog = true },
        )
        HorizontalDivider()
        TextButton(
            onClick = model::clearThumbnailCache,
            enabled = !cacheStatus.running,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) { Text(stringResource(R.string.phase4_clear_cache)) }
        OperationMessage(cacheStatus)
    }
    if (profileDialog) {
        PreferencePicker(
            title = stringResource(R.string.phase4_performance_profile),
            description = stringResource(R.string.phase4_performance_info),
            items = PerformanceProfile.entries.map { profile -> profile to stringResource(profile.label()) },
            selected = settings.performanceProfile,
            onDismiss = { profileDialog = false },
            select = { profile ->
                model.updateSettings { it.copy(performanceProfile = profile) }
                profileDialog = false
            },
        )
    }
    if (cacheDialog) {
        PreferencePicker(
            title = stringResource(R.string.phase4_cache_limit),
            description = stringResource(R.string.phase4_cache_info),
            items = listOf(0, 16, 32, 64, 128, 256, 512).map { size ->
                size to if (size == 0) stringResource(R.string.phase4_cache_auto)
                else stringResource(R.string.phase4_cache_size, size)
            },
            selected = settings.thumbnailCacheLimitMb,
            onDismiss = { cacheDialog = false },
            select = { size ->
                model.updateSettings { it.copy(thumbnailCacheLimitMb = size) }
                cacheDialog = false
            },
        )
    }
}

@Composable
private fun <T> PreferencePicker(
    title: String,
    description: String,
    items: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    select: (T) -> Unit,
) {
    AlertDialog(
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Text(description, Modifier.padding(bottom = 8.dp))
                items.forEach { (value, label) ->
                    PreferenceRadio(label, selected == value) { select(value) }
                }
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.library_cancel)) }
        },
    )
}

@Composable
private fun PreferenceRadio(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 8.dp))
    }
}

private fun PerformanceProfile.label(): Int = when (this) {
    PerformanceProfile.AUTO -> R.string.phase4_performance_auto
    PerformanceProfile.ECONOMY -> R.string.phase4_performance_economy
    PerformanceProfile.BALANCED -> R.string.phase4_performance_balanced
    PerformanceProfile.HIGH -> R.string.phase4_performance_high
}

@Composable
internal fun rememberBackupPicker(model: LibraryViewModel): (Boolean) -> Unit {
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) result.data?.data?.let(model::exportSettings)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) result.data?.data?.let(model::restoreSettings)
    }
    return { exportSettings ->
        try {
            if (exportSettings) export.launch(settingsDocument("rcm-player-settings.json"))
            else restore.launch(settingsDocument())
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.phase4_backup_error, Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
internal fun rememberDiagnosticsPicker(model: LibraryViewModel): () -> Unit {
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) result.data?.data?.let(model::exportDiagnostics)
    }
    return {
        try {
            export.launch(settingsDocument("rcm-player-diagnostics.json"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.phase4_backup_error, Toast.LENGTH_LONG).show()
        }
    }
}

private fun settingsDocument(filename: String? = null): Intent =
    Intent(if (filename == null) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_CREATE_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "application/json"
        putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        if (filename != null) putExtra(Intent.EXTRA_TITLE, filename)
    }

@Composable
internal fun DiagnosticSettings(model: LibraryViewModel, export: () -> Unit) {
    val status by model.diagnosticStatus.collectAsStateWithLifecycle()
    Text(
        stringResource(R.string.phase4_diagnostics_info),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
    TextButton(
        onClick = export,
        enabled = !status.running,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text(stringResource(R.string.phase4_diagnostics_export)) }
    OperationMessage(status)
}

@Composable
internal fun BackupSettings(model: LibraryViewModel, picker: (Boolean) -> Unit) {
    val status by model.backupStatus.collectAsStateWithLifecycle()
    var confirm by rememberSaveable { mutableStateOf(false) }
    PreferenceGroup(R.string.phase4_backup) {
        Text(
            stringResource(R.string.phase4_backup_info),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        TextButton(
            onClick = { picker(true) },
            enabled = !status.running,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text(stringResource(R.string.phase4_backup_export)) }
        TextButton(
            onClick = { confirm = true },
            enabled = !status.running,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text(stringResource(R.string.phase4_backup_restore)) }
        OperationMessage(status)
    }
    if (confirm) {
        AlertDialog(
            title = { Text(stringResource(R.string.phase4_backup_restore)) },
            text = { Text(stringResource(R.string.phase4_backup_confirm)) },
            onDismissRequest = { confirm = false },
            confirmButton = {
                TextButton(onClick = { confirm = false; picker(false) }) {
                    Text(stringResource(R.string.phase4_backup_select))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.library_cancel)) }
            },
        )
    }
}

@Composable
private fun OperationMessage(status: SettingsOperation) {
    val message = if (status.running) R.string.phase4_processing else status.message
    if (message != null) {
        Text(
            stringResource(message),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
