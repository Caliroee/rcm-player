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

// O Media3 1.11.1 prefixa IDs de grupo ao enviar as faixas ao MediaController.
private val sessionTrackGroupPrefix = Regex("^[0-9a-z]+-")

internal fun playerTrackKey(controllerKey: String?): String? =
    controllerKey?.replaceFirst(sessionTrackGroupPrefix, "")

internal fun <T> List<T>.findSavedTrack(savedKey: String?, keyOf: (T) -> String): T? {
    if (savedKey == null) return null
    firstOrNull { keyOf(it) == savedKey }?.let { return it }
    // Versões anteriores salvaram a chave com o prefixo transitório da sessão.
    val originalKey = playerTrackKey(savedKey)
    return firstOrNull { keyOf(it) == originalKey }
}
