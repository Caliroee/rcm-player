package com.rcm.player.player

import androidx.media3.common.Format
import androidx.media3.common.Tracks

internal data class PlayerTrack(val group: Tracks.Group, val index: Int) {
    val format: Format get() = group.getTrackFormat(index)
    val key: String get() = "${group.mediaTrackGroup.id}:$index:${format.id.orEmpty()}:${format.language.orEmpty()}"
    val selected: Boolean get() = group.isTrackSelected(index)
}

internal fun Tracks.choices(type: Int) = groups.filter { it.type == type }.flatMap { group ->
    (0 until group.length).filter { group.isTrackSupported(it) }.map { PlayerTrack(group, it) }
}
