package com.rcm.player.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.rcm.player.data.MediaAccess

internal fun Context.currentMediaAccess(): MediaAccess = when {
    Build.VERSION.SDK_INT >= 33 && hasPermission(Manifest.permission.READ_MEDIA_VIDEO) ->
        MediaAccess.FULL
    Build.VERSION.SDK_INT >= 34 && hasPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ->
        MediaAccess.PARTIAL
    Build.VERSION.SDK_INT < 33 && hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE) ->
        MediaAccess.FULL
    else -> MediaAccess.NONE
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
