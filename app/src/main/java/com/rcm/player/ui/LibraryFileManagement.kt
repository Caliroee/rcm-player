package com.rcm.player.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.TransactionTooLargeException
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rcm.player.R
import com.rcm.player.data.FileApproval
import com.rcm.player.data.FileRemoval
import com.rcm.player.data.VideoFileDetails
import com.rcm.player.data.VideoFileTarget
import com.rcm.player.data.renamedVideoName
import com.rcm.player.player.clockTime
import com.rcm.player.player.localizedNumber
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class FileApprovals {
    private val channel = Channel<FileApproval>(Channel.BUFFERED)
    val requests = channel.receiveAsFlow()
    private var waiting: CompletableDeferred<Boolean>? = null

    suspend fun ask(approval: FileApproval): Boolean = withContext(Dispatchers.Main.immediate) {
        val answer = CompletableDeferred<Boolean>()
        waiting = answer
        try {
            channel.send(approval)
            answer.await()
        } finally { waiting = null }
    }

    fun answer(allowed: Boolean) { waiting?.complete(allowed) }
}

internal data class FileFeedback(val message: Int, val changed: Int = 0, val total: Int = 0)

@Composable
internal fun SelectionBar(count: Int, onClose: () -> Unit, onActions: () -> Unit) {
    Row(Modifier.fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Glyph(LibraryGlyph.CLOSE, stringResource(R.string.file_selection_close)) }
        Text(pluralStringResource(R.plurals.file_selection_count, count, count), Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onActions) { Text(stringResource(R.string.file_selection_actions)) }
    }
}

@Composable
internal fun LibraryFileManagement(
    model: LibraryViewModel,
    selected: List<String>,
    showActions: Boolean,
    detailUri: String?,
    onDismissActions: () -> Unit,
    onDetails: (String?) -> Unit,
    onClearSelection: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val busy by model.fileBusy.collectAsStateWithLifecycle()
    val write = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), model.fileApprovals::answer)
    val system = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        model.fileApprovals.answer(it.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(model) {
        model.fileApprovals.requests.collect { approval ->
            try {
                when (approval) {
                    FileApproval.LegacyWrite -> write.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    is FileApproval.SystemDialog -> system.launch(IntentSenderRequest.Builder(approval.sender).build())
                }
            } catch (_: RuntimeException) { model.fileApprovals.answer(false) }
        }
    }
    LaunchedEffect(model) {
        model.fileFeedback.collect { feedback ->
            val message = if (feedback.total > 0) context.getString(feedback.message, feedback.changed, feedback.total)
            else context.getString(feedback.message)
            Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    if (detailUri != null) {
        val details by produceState<VideoFileDetails?>(null, detailUri) {
            value = model.repository.fileDetails(detailUri)
        }
        FileDetailsDialog(details) { onDetails(null) }
    }
    if (!showActions || selected.isEmpty()) return

    val targets by produceState<List<VideoFileTarget>?>(null, selected) { value = model.repository.fileTargets(selected) }
    val items = targets
    val single = items?.singleOrNull()
    val canShare = items != null && items.size == selected.size && items.all { it.canShare }
    val removal = items?.takeIf { it.size == selected.size }?.map { it.removal }?.distinct()?.singleOrNull()
    var rename by rememberSaveable(selected) { mutableStateOf(false) }
    var confirm by rememberSaveable(selected) { mutableStateOf<FileRemoval?>(null) }
    when {
        rename && single != null -> {
            val original = single.record.name
            val dot = original.lastIndexOf('.')
            val stem = if (dot in 1 until original.lastIndex) original.substring(0, dot) else original
            var newName by rememberSaveable(original) { mutableStateOf(stem) }
            val valid = renamedVideoName(newName, original) != null
            AlertDialog(
                onDismissRequest = { rename = false },
                title = { Text(stringResource(R.string.file_rename)) },
                text = {
                    OutlinedTextField(newName, { newName = it }, label = { Text(stringResource(R.string.file_new_name)) },
                        suffix = { Text(original.removePrefix(stem)) }, singleLine = true, isError = !valid)
                },
                confirmButton = {
                    TextButton(enabled = valid && !busy, onClick = {
                        model.renameVideo(selected.single(), newName)
                        onDismissActions()
                        onClearSelection()
                    }) { Text(stringResource(R.string.file_rename)) }
                },
                dismissButton = { TextButton(onClick = { rename = false }) { Text(stringResource(R.string.library_cancel)) } },
            )
        }
        confirm != null -> {
            val mode = requireNotNull(confirm)
            val label = removalLabel(mode)
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text(stringResource(label)) },
                text = { Text(pluralStringResource(
                    if (mode == FileRemoval.TRASH) R.plurals.file_trash_confirm else R.plurals.file_delete_confirm,
                    selected.size, selected.size,
                )) },
                confirmButton = {
                    TextButton(enabled = !busy, onClick = {
                        model.removeVideos(selected, mode)
                        onDismissActions()
                        onClearSelection()
                    }) { Text(stringResource(label)) }
                },
                dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.library_cancel)) } },
            )
        }
        else -> AlertDialog(
            onDismissRequest = onDismissActions,
            title = { Text(stringResource(R.string.file_selection_actions)) },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    if (items == null) CircularProgressIndicator()
                    if (canShare) TextButton(enabled = !busy, onClick = {
                        scope.launch {
                            val send = model.repository.shareVideos(selected)
                            if (send != null) {
                                try {
                                    context.startActivity(Intent.createChooser(send, null))
                                    onDismissActions()
                                    onClearSelection()
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, R.string.file_share_error, Toast.LENGTH_SHORT).show()
                                } catch (_: SecurityException) {
                                    Toast.makeText(context, R.string.file_share_error, Toast.LENGTH_SHORT).show()
                                } catch (_: TransactionTooLargeException) {
                                    Toast.makeText(context, R.string.file_share_error, Toast.LENGTH_SHORT).show()
                                }
                            } else Toast.makeText(context, R.string.file_share_error, Toast.LENGTH_SHORT).show()
                        }
                    }) { Text(stringResource(R.string.file_share)) }
                    if (single?.canRename == true) {
                        TextButton(enabled = !busy, onClick = { rename = true }) { Text(stringResource(R.string.file_rename)) }
                    }
                    if (removal != null) {
                        TextButton(enabled = !busy, onClick = { confirm = removal }) { Text(stringResource(removalLabel(removal))) }
                    }
                    if (single != null) TextButton(onClick = {
                        onDismissActions()
                        onDetails(selected.single())
                    }) { Text(stringResource(R.string.player_details)) }
                    if (items != null && (removal == null || !canShare || (selected.size == 1 && single?.canRename != true))) {
                        Text(stringResource(R.string.file_limited_actions), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismissActions) { Text(stringResource(R.string.player_close)) } },
        )
    }
}

@Composable
private fun FileDetailsDialog(details: VideoFileDetails?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_details)) },
        text = {
            if (details == null) {
                Text(stringResource(R.string.file_details_unavailable))
            } else {
                val item = details.item
                Column(Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.file_details_path, details.path))
                    Text(stringResource(R.string.file_details_size, Formatter.formatShortFileSize(context, item.sizeBytes)))
                    if (item.durationMs > 0) Text(stringResource(R.string.player_details_duration, clockTime(item.durationMs)))
                    if (item.width > 0 && item.height > 0) Text(stringResource(R.string.player_details_resolution, item.width, item.height))
                    details.frameRate?.let {
                        val label = if (details.estimatedFrameRate) R.string.file_details_fps_estimate else R.string.player_details_fps
                        Text(stringResource(label, localizedNumber(it)))
                    }
                    details.bitrate?.takeIf { it >= 1_000 }?.let { Text(stringResource(R.string.player_details_bitrate, it / 1_000)) }
                    Text(stringResource(R.string.file_details_tracks), style = MaterialTheme.typography.titleSmall)
                    if (details.tracks.isEmpty()) Text(stringResource(R.string.file_details_unavailable))
                    for ((index, track) in details.tracks.withIndex()) {
                        Text(if (track.language.isNullOrBlank() || track.language == "und") {
                            stringResource(R.string.file_details_track, index + 1, track.mime)
                        } else stringResource(R.string.file_details_track_language, index + 1, track.mime, track.language))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.player_close)) } },
    )
}

private fun removalLabel(mode: FileRemoval): Int = when (mode) {
    FileRemoval.TRASH -> R.string.file_trash
    FileRemoval.DELETE -> R.string.file_delete
}
