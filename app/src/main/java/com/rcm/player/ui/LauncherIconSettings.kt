package com.rcm.player.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rcm.player.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LauncherIcon(val alias: String, val label: Int, val resource: Int) {
    DARK("LauncherDark", R.string.library_theme_rcm_dark, R.mipmap.ic_launcher),
    LIGHT("LauncherLight", R.string.library_theme_rcm_light, R.mipmap.ic_launcher_light),
    IMPACT("LauncherImpact", R.string.library_theme_rcm_impact, R.mipmap.ic_launcher_impact);

    fun component(context: Context) = ComponentName(context.packageName, "com.rcm.player.$alias")
}

private fun Context.isLauncherEnabled(icon: LauncherIcon): Boolean =
    when (packageManager.getComponentEnabledSetting(icon.component(this))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == LauncherIcon.DARK
        else -> false
    }

private fun Context.applyLauncherIcon(icon: LauncherIcon) {
    val changes = LauncherIcon.entries.filter { isLauncherEnabled(it) != (it == icon) }
    val enable = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    val disable = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    val flags = PackageManager.DONT_KILL_APP
    if (Build.VERSION.SDK_INT >= 33) {
        if (changes.isNotEmpty()) packageManager.setComponentEnabledSettings(changes.map {
            PackageManager.ComponentEnabledSetting(it.component(this), if (it == icon) enable else disable, flags)
        })
    } else {
        // Ativa primeiro a nova entrada para que a gaveta sempre mantenha um atalho.
        if (icon in changes) packageManager.setComponentEnabledSetting(icon.component(this), enable, flags)
        changes.filterNot { it == icon }.forEach {
            packageManager.setComponentEnabledSetting(it.component(this), disable, flags)
        }
    }
}

@Composable
internal fun LauncherIconSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<LauncherIcon?>(null) }
    var applying by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        selected = withContext(Dispatchers.IO) { LauncherIcon.entries.firstOrNull(context::isLauncherEnabled) }
    }
    SettingsList {
        item { Text(stringResource(R.string.library_launcher_icon_help), style = MaterialTheme.typography.bodyMedium) }
        item {
            PreferenceGroup(R.string.library_launcher_styles) {
                Column(Modifier.selectableGroup()) {
                    LauncherIcon.entries.forEach { option ->
                        if (option != LauncherIcon.DARK) HorizontalDivider()
                        val preview = remember(context, option) {
                            Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888).also { bitmap ->
                                context.getDrawable(option.resource)?.apply {
                                    setBounds(0, 0, bitmap.width, bitmap.height)
                                    draw(Canvas(bitmap))
                                }
                            }.asImageBitmap()
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).selectable(
                                selected = selected == option,
                                enabled = !applying,
                                role = Role.RadioButton,
                                onClick = {
                                    applying = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            try {
                                                context.applyLauncherIcon(option)
                                                context.publishContinueWatchingShortcut(option.component(context), option.resource)
                                                true
                                            } catch (_: RuntimeException) {
                                                false
                                            }
                                        }
                                        if (result) selected = option
                                        failed = !result
                                        applying = false
                                    }
                                },
                            ).padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(preview, contentDescription = null, modifier = Modifier.size(48.dp))
                            Text(stringResource(option.label), modifier = Modifier.weight(1f))
                            RadioButton(selected = selected == option, onClick = null, enabled = !applying)
                        }
                    }
                }
            }
        }
        if (failed) item { Text(stringResource(R.string.library_launcher_icon_error), color = MaterialTheme.colorScheme.error) }
    }
}
