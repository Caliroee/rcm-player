package com.rcm.player.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.rcm.player.R

@Composable
internal fun PlayerQueueDialog(player: Player, state: PlayerUiState, onAdd: () -> Unit, onDismiss: () -> Unit) {
    val timeline = state.timeline
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_queue)) },
        text = {
            Column {
                if (state.shuffle) {
                    Text(stringResource(R.string.player_queue_shuffle), style = MaterialTheme.typography.bodySmall)
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(timeline.windowCount) { index ->
                        val item = timeline.getWindow(index, Timeline.Window()).mediaItem
                        val title = item.mediaMetadata.title?.toString() ?: stringResource(R.string.player_title)
                        val current = index == state.currentIndex
                        val canMove = !state.shuffle && index != state.currentIndex + 1
                        var expanded by remember(item.mediaId) { mutableStateOf(false) }
                        fun stillInQueue() = index < player.mediaItemCount && player.getMediaItemAt(index).mediaId == item.mediaId

                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                Modifier.weight(1f).heightIn(min = 48.dp).clickable {
                                    if (stillInQueue()) {
                                        if (index != player.currentMediaItemIndex) player.seekToDefaultPosition(index)
                                        player.play()
                                        onDismiss()
                                    }
                                }.padding(vertical = 10.dp),
                            ) {
                                Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (current) Text(
                                    stringResource(R.string.player_queue_current),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            if (!current) {
                                Box {
                                    val actionsLabel = stringResource(R.string.player_queue_actions, title)
                                    TextButton(
                                        onClick = { expanded = true },
                                        modifier = Modifier.semantics { contentDescription = actionsLabel },
                                    ) { Text(stringResource(R.string.player_queue_options)) }
                                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                        if (canMove) DropdownMenuItem(
                                            text = { Text(stringResource(R.string.player_queue_play_next)) },
                                            onClick = {
                                                expanded = false
                                                val playing = player.currentMediaItemIndex
                                                if (stillInQueue() && index != playing && !player.shuffleModeEnabled) {
                                                    player.moveMediaItem(index, if (index < playing) playing else playing + 1)
                                                }
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.player_queue_remove)) },
                                            onClick = {
                                                expanded = false
                                                if (stillInQueue() && index != player.currentMediaItemIndex) player.removeMediaItem(index)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.player_close)) } },
        dismissButton = { TextButton(onClick = onAdd) { Text(stringResource(R.string.player_queue_add)) } },
    )
}
