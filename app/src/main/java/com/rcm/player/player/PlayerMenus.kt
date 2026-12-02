package com.rcm.player.player

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import com.rcm.player.R
import java.util.Locale
import kotlin.math.roundToInt

private val PlayerSpeeds = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f, 3.5f, 4f)

@Composable
internal fun PlayerMenu(
    panel: PlayerPanel,
    state: PlayerUiState,
    aspect: VideoAspect,
    orientation: VideoOrientation,
    autoAdvance: Boolean,
    segment: PlaybackSegment?,
    adjustments: PlaybackAdjustments,
    sleepAt: Long,
    player: Player,
    onShow: (PlayerPanel) -> Unit,
    onDismiss: () -> Unit,
    onAspect: (VideoAspect) -> Unit,
    onOrientation: (VideoOrientation) -> Unit,
    onTrack: (Int, String?) -> Unit,
    onChooseSubtitle: () -> Unit,
    onAddToQueue: () -> Unit,
    onSegment: (SegmentAction) -> Unit,
    onAdjustment: (PlaybackAdjustment, Int) -> Unit,
    onSaveFrame: () -> Unit,
    onAutoAdvance: (Boolean) -> Unit,
    onSpeed: (Float) -> Unit,
    onRepeat: (Int, Boolean) -> Unit,
    onSleep: (Int) -> Unit,
) {
    if (panel == PlayerPanel.QUEUE) {
        PlayerQueueDialog(player, state, onAddToQueue, onDismiss)
        return
    }
    val title = when (panel) {
        PlayerPanel.MORE -> R.string.player_options
        PlayerPanel.AUDIO -> R.string.player_audio_tracks
        PlayerPanel.SUBTITLES -> R.string.player_subtitles
        PlayerPanel.SPEED -> R.string.player_speed
        PlayerPanel.MODES -> R.string.player_modes
        PlayerPanel.ORIENTATION -> R.string.player_orientation
        PlayerPanel.ASPECT -> R.string.player_aspect
        PlayerPanel.SLEEP -> R.string.player_sleep
        PlayerPanel.DETAILS -> R.string.player_details
        PlayerPanel.SEGMENT -> R.string.player_segment
        PlayerPanel.QUEUE -> R.string.player_queue
        PlayerPanel.SUBTITLE_SYNC -> R.string.player_subtitle_sync
        PlayerPanel.VOLUME_BOOST -> R.string.player_volume_boost
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                when (panel) {
                    PlayerPanel.MORE -> {
                        MenuRow(R.string.player_audio_tracks) { onShow(PlayerPanel.AUDIO) }
                        MenuRow(R.string.player_subtitles) { onShow(PlayerPanel.SUBTITLES) }
                        MenuRow(R.string.player_segment) { onShow(PlayerPanel.SEGMENT) }
                        MenuRow(R.string.player_queue) { onShow(PlayerPanel.QUEUE) }
                        if (state.videoSize.width > 0) {
                            MenuRow(R.string.player_capture_frame) { onDismiss(); onSaveFrame() }
                        }
                        MenuRow(R.string.player_orientation) { onShow(PlayerPanel.ORIENTATION) }
                        MenuRow(R.string.player_speed) { onShow(PlayerPanel.SPEED) }
                        MenuRow(R.string.player_aspect) { onShow(PlayerPanel.ASPECT) }
                        MenuRow(R.string.player_modes) { onShow(PlayerPanel.MODES) }
                        MenuRow(R.string.player_sleep) { onShow(PlayerPanel.SLEEP) }
                        MenuRow(R.string.player_details) { onShow(PlayerPanel.DETAILS) }
                    }
                    PlayerPanel.AUDIO -> {
                        MenuRow(R.string.player_volume_boost) { onShow(PlayerPanel.VOLUME_BOOST) }
                        TrackOptions(state, C.TRACK_TYPE_AUDIO, onDismiss, onTrack)
                    }
                    PlayerPanel.SUBTITLES -> {
                        MenuRow(R.string.player_subtitle_sync) { onShow(PlayerPanel.SUBTITLE_SYNC) }
                        TrackOptions(state, C.TRACK_TYPE_TEXT, onDismiss, onTrack)
                        MenuRow(R.string.player_subtitle_open) { onDismiss(); onChooseSubtitle() }
                        Text(
                            stringResource(R.string.player_subtitle_file_format),
                            modifier = Modifier.padding(vertical = 7.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    PlayerPanel.SPEED -> PlayerSpeeds.forEach { speed ->
                        PlayerChoice(stringResource(R.string.player_speed_value, localizedNumber(speed)), state.speed == speed) {
                            onSpeed(speed)
                            onDismiss()
                        }
                    }
                    PlayerPanel.ORIENTATION -> VideoOrientation.entries.forEach { value ->
                        PlayerChoice(stringResource(value.label), orientation == value) { onOrientation(value); onDismiss() }
                    }
                    PlayerPanel.ASPECT -> VideoAspect.entries.forEach { value ->
                        PlayerChoice(stringResource(value.label), aspect == value) { onAspect(value); onDismiss() }
                    }
                    PlayerPanel.MODES -> {
                        for (mode in PlayOrder.entries) {
                            val selected = state.shuffle == mode.shuffle && state.repeatMode == mode.repeat
                            PlayerChoice(stringResource(mode.label), selected) { onRepeat(mode.repeat, mode.shuffle) }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.player_advance_automatically), modifier = Modifier.weight(1f))
                            Switch(checked = autoAdvance, onCheckedChange = onAutoAdvance)
                        }
                        MenuRow(R.string.player_sleep) { onShow(PlayerPanel.SLEEP) }
                    }
                    PlayerPanel.SLEEP -> {
                        if (sleepAt > 0) MenuRow(R.string.player_sleep_cancel) { onSleep(0); onDismiss() }
                        for (minutes in listOf(5, 10, 15, 30, 45, 60, 90)) {
                            Text(
                                text = stringResource(R.string.player_sleep_minutes, minutes),
                                modifier = Modifier.fillMaxWidth().clickable { onSleep(minutes); onDismiss() }.padding(vertical = 13.dp),
                            )
                        }
                    }
                    PlayerPanel.DETAILS -> PlayerDetails(state)
                    PlayerPanel.SEGMENT -> SegmentOptions(state.seekable, segment, onSegment)
                    PlayerPanel.QUEUE -> Unit
                    PlayerPanel.SUBTITLE_SYNC -> SubtitleSyncOptions(
                        adjustments.subtitleDelayMs,
                        state.seekable && state.tracks.isTypeSelected(C.TRACK_TYPE_TEXT),
                        onApply = { onAdjustment(PlaybackAdjustment.SUBTITLE_SYNC, it) },
                    )
                    PlayerPanel.VOLUME_BOOST -> VolumeBoostOptions(
                        adjustments.volumePercent,
                        state.tracks.isTypeSelected(C.TRACK_TYPE_AUDIO),
                        onApply = { onAdjustment(PlaybackAdjustment.VOLUME_BOOST, it) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.player_close)) } },
    )
}

@Composable
private fun SubtitleSyncOptions(delayMs: Int, enabled: Boolean, onApply: (Int) -> Unit) {
    if (!enabled) {
        Text(stringResource(R.string.player_subtitle_sync_unavailable))
        return
    }
    var draft by rememberSaveable(delayMs) { mutableIntStateOf(delayMs) }
    val limit = SubtitleSyncLimitMs / SubtitleSyncStepMs
    val title = stringResource(R.string.player_subtitle_sync)
    val status = when {
        draft < 0 -> stringResource(R.string.player_subtitle_sync_earlier, localizedNumber(-draft / 1000f))
        draft > 0 -> stringResource(R.string.player_subtitle_sync_later, localizedNumber(draft / 1000f))
        else -> stringResource(R.string.player_subtitle_sync_zero)
    }
    Text(status, style = MaterialTheme.typography.titleSmall)
    Slider(
        value = (draft / SubtitleSyncStepMs).toFloat(),
        onValueChange = { draft = it.roundToInt() * SubtitleSyncStepMs },
        valueRange = -limit.toFloat()..limit.toFloat(),
        steps = 2 * limit - 1,
        modifier = Modifier.semantics { contentDescription = title; stateDescription = status },
    )
    Text(stringResource(R.string.player_subtitle_sync_help), style = MaterialTheme.typography.bodySmall)
    FlowRow {
        TextButton(enabled = draft != 0, onClick = { draft = 0 }) {
            Text(stringResource(R.string.player_subtitle_sync_reset))
        }
        TextButton(enabled = draft != delayMs, onClick = { onApply(draft) }) {
            Text(stringResource(R.string.player_subtitle_sync_apply))
        }
    }
}

@Composable
private fun VolumeBoostOptions(percent: Int, hasAudio: Boolean, onApply: (Int) -> Unit) {
    Text(stringResource(R.string.player_volume_boost_warning), style = MaterialTheme.typography.bodyMedium)
    if (!hasAudio) Text(
        stringResource(R.string.player_volume_boost_select_audio),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
    )
    for (value in NormalVolumePercent..MaxVolumePercent step 25) {
        if (hasAudio || value == NormalVolumePercent) {
            PlayerChoice(stringResource(R.string.player_volume_boost_value, value), percent == value) { onApply(value) }
        }
    }
}

@Composable
private fun SegmentOptions(seekable: Boolean, segment: PlaybackSegment?, onSegment: (SegmentAction) -> Unit) {
    val unset = stringResource(R.string.player_segment_unset)
    Text(stringResource(R.string.player_segment_a, segment?.let { clockTime(it.startMs) } ?: unset))
    Text(stringResource(R.string.player_segment_b, segment?.endMs?.let(::clockTime) ?: unset))
    Text(
        stringResource(R.string.player_segment_help),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
    )
    FlowRow {
        TextButton(enabled = seekable, onClick = { onSegment(SegmentAction.MARK_START) }) {
            Text(stringResource(R.string.player_segment_mark_a))
        }
        TextButton(enabled = seekable && segment != null, onClick = { onSegment(SegmentAction.MARK_END) }) {
            Text(stringResource(R.string.player_segment_mark_b))
        }
        TextButton(enabled = segment != null, onClick = { onSegment(SegmentAction.CLEAR) }) {
            Text(stringResource(R.string.player_segment_clear))
        }
    }
}

private enum class PlayOrder(@StringRes val label: Int, val repeat: Int, val shuffle: Boolean = false) {
    OFF(R.string.player_repeat_off, Player.REPEAT_MODE_OFF),
    ONE(R.string.player_repeat_one, Player.REPEAT_MODE_ONE),
    ALL(R.string.player_repeat_all, Player.REPEAT_MODE_ALL),
    SHUFFLE(R.string.player_shuffle, Player.REPEAT_MODE_OFF, shuffle = true),
}

@Composable
private fun TrackOptions(state: PlayerUiState, type: Int, onDismiss: () -> Unit, onTrack: (Int, String?) -> Unit) {
    val text = type == C.TRACK_TYPE_TEXT
    val choices = state.tracks.choices(type)
    val automatic = stringResource(R.string.player_track_automatic)
    MenuRow(R.string.player_track_automatic) { onTrack(type, null); onDismiss() }
    if (text) {
        PlayerChoice(stringResource(R.string.player_subtitle_off), state.textDisabled) {
            onTrack(type, PlaybackService.CaptionsOff)
            onDismiss()
        }
    }
    if (choices.isEmpty()) Text(stringResource(R.string.player_tracks_empty), Modifier.padding(vertical = 8.dp))
    choices.forEachIndexed { index, track ->
        val language = track.format.language?.takeIf { it != "und" }?.let { Locale.forLanguageTag(it).displayLanguage }
        val name = track.format.label ?: language ?: stringResource(R.string.player_track_number, index + 1)
        PlayerChoice(name.ifBlank { automatic }, track.selected) { onTrack(type, track.key); onDismiss() }
    }
}

@Composable
internal fun PlayerDetails(state: PlayerUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        if (state.duration > 0) Text(stringResource(R.string.player_details_duration, clockTime(state.duration)))
        if (state.videoSize.width > 0 && state.videoSize.height > 0) {
            Text(stringResource(R.string.player_details_resolution, state.videoSize.width, state.videoSize.height))
        }
        val video = state.tracks.choices(C.TRACK_TYPE_VIDEO).firstOrNull { it.selected }?.format
        val audio = state.tracks.choices(C.TRACK_TYPE_AUDIO).firstOrNull { it.selected }?.format
        val videoCodec = video?.codecs ?: video?.sampleMimeType
        val audioCodec = audio?.codecs ?: audio?.sampleMimeType
        videoCodec?.let { Text(stringResource(R.string.player_details_video, it)) }
        audioCodec?.let { Text(stringResource(R.string.player_details_audio, it)) }
        video?.frameRate?.takeIf { it > 0 }?.let { Text(stringResource(R.string.player_details_fps, localizedNumber(it))) }
        video?.bitrate?.takeIf { it >= 1_000 }?.let { Text(stringResource(R.string.player_details_bitrate, it / 1_000)) }
    }
}

@Composable
private fun MenuRow(@StringRes label: Int, onClick: () -> Unit) {
    Text(stringResource(label), Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp))
}

@Composable
private fun PlayerChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(end = 12.dp))
        Text(label)
    }
}
