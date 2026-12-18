package me.kavishdevar.librepods.presentation.viewmodel

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.database.app.SettingsBackup
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import me.kavishdevar.librepods.data.xposed.XposedRemotePrefProvider
import me.kavishdevar.librepods.database.app.AppSettingsEntity
import me.kavishdevar.librepods.database.app.AppStateEntity
import me.kavishdevar.librepods.repository.AppDataRepository
import me.kavishdevar.librepods.services.LibrePodsAccessibilityService

data class AppUiState(
    val state: AppStateEntity = AppStateEntity(),
    val settings: AppSettingsEntity = AppSettingsEntity(),

    val accessibilityServiceAvailable: Boolean = false,
    val vendorIdHook: Boolean = false,

    val showResetDialog: Boolean = false,
)

class AppSettingsViewModel(
    private val appDataRepository: AppDataRepository,
) : ViewModel() {

    var pendingRestore by mutableStateOf<SettingsBackup?>(null)
        private set
    var backupBusy by mutableStateOf(false)
        private set
    var backupMessage by mutableStateOf<Int?>(null)
        private set

    fun clearBackupMessage() { backupMessage = null }
    fun cancelRestore() { pendingRestore = null }

    private fun transfer(error: Int, operation: suspend () -> Unit) {
        if (backupBusy) return
        backupBusy = true
        viewModelScope.launch {
            try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                backupMessage = error
            } finally {
                backupBusy = false
            }
        }
    }

    fun exportSettings(resolver: ContentResolver, uri: Uri, devices: List<AppleDevice>) =
        transfer(R.string.export_failed) {
            withContext(Dispatchers.IO) {
                val bytes = appDataRepository.snapshot(devices).encode()
                checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
            }
            backupMessage = R.string.export_complete
        }

    fun previewRestore(resolver: ContentResolver, uri: Uri) = transfer(R.string.backup_invalid) {
        pendingRestore = withContext(Dispatchers.IO) {
            checkNotNull(resolver.openInputStream(uri)).use { SettingsBackup.read(it) }
        }
    }

    fun confirmRestore(devices: List<AppleDevice>) = transfer(R.string.restore_failed) {
        val backup = pendingRestore ?: return@transfer
        pendingRestore = null
        appDataRepository.restore(backup, devices)
        backupMessage = R.string.restore_complete
    }

    private val xposedRemotePref = XposedRemotePrefProvider.create()

    private val vendorIdHook = MutableStateFlow(
        xposedRemotePref.getBoolean("vendor_id_hook", false)
    )

    private var _showResetDialog = MutableStateFlow(false)

    private val appData = combine(
        appDataRepository.state,
        appDataRepository.settings
    ) { appState, appSettings ->
        Pair(appState, appSettings)
    }

    private val extras = combine(
        vendorIdHook,
        LibrePodsAccessibilityService.instance,
    ) {
        Pair(vendorIdHook, LibrePodsAccessibilityService.instance)
    }

    val uiState = combine(
        appData,
        extras,
        _showResetDialog
    ) { (state, settings), (vendorIdHook, accessibilityService), _showResetDialog ->
        AppUiState(
            state = state,
            settings = settings,
            vendorIdHook = vendorIdHook.value,
            accessibilityServiceAvailable = accessibilityService.value != null,
            showResetDialog = _showResetDialog
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppUiState(
            state = appDataRepository.state.value,
            settings = appDataRepository.settings.value,
            vendorIdHook = vendorIdHook.value,
            accessibilityServiceAvailable = LibrePodsAccessibilityService.instance.value != null,
            showResetDialog = _showResetDialog.value
        )
    )

    fun updateSettings(
        transform: (AppSettingsEntity) -> AppSettingsEntity
    ) = appDataRepository.updateSettings(transform)

    fun updateState(
        transform: (AppStateEntity) -> AppStateEntity
    ) = appDataRepository.updateState(transform)

    fun setVendorIdHook(enabled: Boolean) {
        xposedRemotePref.putBoolean("vendor_id_hook", enabled)
        vendorIdHook.value = enabled
    }

    fun showResetDialog() {
        _showResetDialog.value = true
    }

    fun resetDialogDismissed() {
        _showResetDialog.value = false
    }

    fun resetAppSettings(onComplete: () -> Unit = {}) {
        appDataRepository.resetAppSettings()
        _showResetDialog.value = false
        onComplete()
    }
}
