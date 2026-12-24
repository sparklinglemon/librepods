package me.kavishdevar.librepods.presentation.screens.settings

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.data.app.ConnectionFeedback
import me.kavishdevar.librepods.presentation.components.primitives.StyledListItem
import me.kavishdevar.librepods.services.ConnectionAlerts

@Composable
internal fun ConnectionPreferences(mode: ConnectionFeedback, update: (ConnectionFeedback) -> Unit) {
    val context = LocalContext.current
    val manager = context.getSystemService(NotificationManager::class.java)
    val labels = mapOf(
        ConnectionFeedback.SYSTEM to R.string.connection_system,
        ConnectionFeedback.POPUPS to R.string.connection_popups,
        ConnectionFeedback.OFF to R.string.off
    )
    var open by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf<Intent?>(null) }
    val uri = "package:${context.packageName}".toUri()
    LifecycleResumeEffect(mode) {
        link = when {
            mode == ConnectionFeedback.POPUPS && !Settings.canDrawOverlays(context) ->
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, uri)
            mode != ConnectionFeedback.SYSTEM -> null
            !manager.areNotificationsEnabled() -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            manager.getNotificationChannel(ConnectionAlerts.CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE ->
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, ConnectionAlerts.CHANNEL)
            else -> null
        }
        onPauseOrDispose {}
    }
    StyledListItem(
        contentText = stringResource(R.string.connection_feedback),
        supportingText = stringResource(labels.getValue(mode)),
        onClick = { open = true }
    )
    link?.let { intent ->
        Spacer(Modifier.height(8.dp))
        StyledListItem(
            contentText = stringResource(if (mode == ConnectionFeedback.POPUPS)
                R.string.connection_overlay_access else R.string.connection_blocked),
            onClick = {
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
                }
            }
        )
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.connection_feedback)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Text(stringResource(R.string.connection_help))
                labels.forEach { (choice, label) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(choice == mode, role = Role.RadioButton) {
                                update(choice)
                                open = false
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == choice, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(label))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } }
    )
}
