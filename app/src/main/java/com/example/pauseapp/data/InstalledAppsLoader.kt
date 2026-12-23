package com.example.pauseapp.data

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

/**
 * Queries launcher-visible applications on the device, excluding PauseApp itself.
 */
fun loadInstalledApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    return pm.queryIntentActivities(launcherIntent, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { info ->
            val packageName = info.activityInfo.packageName
            val label = info.loadLabel(pm).toString().ifBlank { packageName }
            val icon = runCatching {
                info.loadIcon(pm).toBitmap(width = 96, height = 96).asImageBitmap()
            }.getOrNull()

            InstalledApp(
                packageName = packageName,
                label = label,
                icon = icon,
            )
        }
        .sortedBy { it.label.lowercase() }
}
