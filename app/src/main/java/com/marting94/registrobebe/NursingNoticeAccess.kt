package com.marting94.registrobebe

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect

private fun Context.canShowNursingNotice() = canNotify() &&
    getSystemService(NotificationManager::class.java).getNotificationChannel(NURSING_CHANNEL)?.importance !=
        NotificationManager.IMPORTANCE_NONE

@Composable
internal fun NursingNoticeAccess(timer: NursingTimer, model: JournalModel) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(context.canShowNursingNotice()) }
    fun checkAccess() {
        val allowed = context.canShowNursingNotice()
        if (allowed && !enabled) model.notificationsEnabled()
        enabled = allowed
    }
    LifecycleResumeEffect(context) {
        checkAccess()
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        checkAccess()
    }
    // A refusal must not interrupt the next feed or prompt again on each resume.
    LaunchedEffect(timer.runningSince != null) {
        if (timer.runningSince != null && Build.VERSION.SDK_INT >= 33 && !context.canNotify()) {
            val prefs = context.getSharedPreferences("cronometro", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("asked", false)) {
                prefs.edit { putBoolean("asked", true) }
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    if (!enabled) {
        TextButton(onClick = {
            val settings = if (context.canNotify()) {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, NURSING_CHANNEL)
            } else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            settings.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(settings) }.onFailure {
                model.error = "Habilitá las notificaciones de Registro Bebé en los ajustes de Android."
            }
        }) { Text("Activar aviso en pantalla de bloqueo", color = Color.White) }
    }
}
