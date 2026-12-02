package com.rcm.player.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.rcm.player.R

internal const val ContinueWatchingAction = "com.rcm.player.CONTINUE_WATCHING"
private const val ContinueShortcutId = "continue_watching"

internal fun Context.publishContinueWatchingShortcut(
    launcher: ComponentName? = packageManager.getLaunchIntentForPackage(packageName)?.component,
    icon: Int = R.mipmap.ic_launcher,
) {
    val shortcutManager = getSystemService(ShortcutManager::class.java) ?: return
    if (launcher == null) return
    try {
        if (shortcutManager.dynamicShortcuts.any { it.id == ContinueShortcutId && it.activity == launcher }) return
        val shortcut = ShortcutInfo.Builder(this, ContinueShortcutId)
            .setShortLabel(getString(R.string.library_continue_shortcut))
            .setActivity(launcher)
            .setIcon(Icon.createWithResource(this, icon))
            .setIntent(Intent(this, MainActivity::class.java).setAction(ContinueWatchingAction).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
            .build()
        shortcutManager.addDynamicShortcuts(listOf(shortcut))
    } catch (_: IllegalStateException) {
        // Tenta novamente na próxima abertura da biblioteca.
    } catch (_: IllegalArgumentException) {
        // O alias pode ter mudado enquanto o launcher atualizava o ícone.
    }
}
