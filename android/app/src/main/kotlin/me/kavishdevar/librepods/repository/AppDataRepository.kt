package me.kavishdevar.librepods.repository

import me.kavishdevar.librepods.data.app.ConnectionFeedback
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.database.app.SettingsBackup
import me.kavishdevar.librepods.database.apple.AppleDao
import me.kavishdevar.librepods.database.app.AppSettingsDao
import me.kavishdevar.librepods.database.app.AppSettingsEntity
import me.kavishdevar.librepods.database.app.AppStateDao
import me.kavishdevar.librepods.database.app.AppStateEntity

class AppDataRepository(
    private val settingsDao: AppSettingsDao,
    private val stateDao: AppStateDao,
    private val appleDao: AppleDao,
) {
    private val initialized = CompletableDeferred<Unit>()

    suspend fun awaitInitialized() {
        initialized.await()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val settingsLock = Mutex()
    private val _settings = MutableStateFlow(AppSettingsEntity())
    val settings: StateFlow<AppSettingsEntity> = _settings.asStateFlow()

    private val _state = MutableStateFlow(AppStateEntity())
    val state: StateFlow<AppStateEntity> = _state.asStateFlow()

    init {
        scope.launch {
            val saved = settingsDao.get()
            val state = stateDao.get()
            _state.value = state ?: AppStateEntity()
            val current = saved ?: AppSettingsEntity()
            _settings.value = if (current.accessibilitySettings.connectionFeedback == null) {
                val mode = ConnectionFeedback.migrate(saved != null || state != null, appleDao.getAll().map {
                    it.settings.showIslandPopup to it.settings.showBottomSheetPopup
                })
                current.withFeedback(mode).also { settingsDao.upsert(it) }
            } else current
            initialized.complete(Unit)
        }
    }

    private fun AppSettingsEntity.withFeedback(mode: ConnectionFeedback) =
        copy(accessibilitySettings = accessibilitySettings.copy(connectionFeedback = mode))

    fun updateSettings(
        transform: (AppSettingsEntity) -> AppSettingsEntity
    ) {
        val newSettings = transform(_settings.value)

        _settings.value = newSettings

        scope.launch {
            settingsLock.withLock { settingsDao.upsert(_settings.value) }
        }
    }

    suspend fun snapshot(devices: List<AppleDevice>): SettingsBackup {
        val saved = appleDao.getAll().associate { it.macAddress to it.settings }
        val live = devices.associate { it.macAddress to it.settings.value }
        return SettingsBackup(app = settings.value, devices = saved + live)
    }

    suspend fun restore(backup: SettingsBackup, devices: List<AppleDevice>) {
        settingsLock.withLock {
            val app = if (backup.app.accessibilitySettings.connectionFeedback == null) {
                backup.app.withFeedback(ConnectionFeedback.migrate(true, backup.devices.values.map {
                    it.showIslandPopup to it.showBottomSheetPopup
                }))
            } else backup.app
            appleDao.restoreSettings(app, backup.devices)
            _settings.value = app
            devices.forEach { device ->
                backup.devices[device.macAddress]?.let { restored ->
                    device.updateSettings { restored }
                }
            }
        }
    }

    fun updateState(
        transform: (AppStateEntity) -> AppStateEntity
    ) {
        val newState = transform(_state.value)

        _state.value = newState

        scope.launch {
            stateDao.upsert(newState)
        }
    }

    fun resetAppSettings() {
        updateSettings { AppSettingsEntity().withFeedback(ConnectionFeedback.SYSTEM) }
    }
}
