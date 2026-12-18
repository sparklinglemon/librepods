package me.kavishdevar.librepods.presentation.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kyant.backdrop.backdrops.LayerBackdrop
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.presentation.components.primitives.StyledConfirmationDialog
import me.kavishdevar.librepods.presentation.components.primitives.StyledList
import me.kavishdevar.librepods.presentation.components.primitives.styledListItem
import me.kavishdevar.librepods.presentation.viewmodel.AppSettingsViewModel
import java.time.LocalDate

@Composable
internal fun BackupSettings(
    viewModel: AppSettingsViewModel,
    devices: List<AppleDevice>,
    backdrop: LayerBackdrop
) {
    val context = LocalContext.current.applicationContext
    val create = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportSettings(context.contentResolver, uri, devices)
    }
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) viewModel.previewRestore(context.contentResolver, uri)
    }
    val pending = viewModel.pendingRestore
    val enabled = !viewModel.backupBusy && pending == null
    StyledList(
        title = stringResource(R.string.settings_backup),
        description = stringResource(R.string.settings_backup_description)
    ) {
        styledListItem(
            contentText = stringResource(R.string.export_settings),
            enabled = enabled,
            onClick = { create.launch("LibrePods-${LocalDate.now()}.json") }
        )
        styledListItem(
            contentText = stringResource(R.string.restore_settings),
            enabled = enabled,
            onClick = { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
        )
    }
    if (pending != null) {
        StyledConfirmationDialog(
            showDialog = remember { mutableStateOf(true) },
            title = stringResource(R.string.restore_settings),
            message = stringResource(R.string.restore_settings_confirm, pending.devices.size),
            confirmText = stringResource(R.string.restore_settings),
            dismissText = stringResource(R.string.cancel),
            onConfirm = { viewModel.confirmRestore(devices) },
            onDismiss = viewModel::cancelRestore,
            backdrop = backdrop
        )
    }
    val message = viewModel.backupMessage
    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.clearBackupMessage()
        }
    }
}
