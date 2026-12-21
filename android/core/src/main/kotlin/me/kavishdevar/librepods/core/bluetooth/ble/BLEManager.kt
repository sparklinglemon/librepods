package me.kavishdevar.librepods.core.bluetooth.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.bluetooth.verifyRPA
import me.kavishdevar.librepods.core.data.apple.AccessoryState
import me.kavishdevar.librepods.core.data.apple.DeviceColor
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.core.devices.Battery
import me.kavishdevar.librepods.core.devices.BatteryComponent
import me.kavishdevar.librepods.core.devices.BatterySource
import me.kavishdevar.librepods.core.devices.BatteryStatus
import me.kavishdevar.librepods.core.devices.ComponentStatus
import me.kavishdevar.librepods.core.devices.ConnectionState
import me.kavishdevar.librepods.core.devices.Device
import me.kavishdevar.librepods.core.devices.DeviceComponent
import me.kavishdevar.librepods.core.devices.DeviceComponentState
import me.kavishdevar.librepods.core.devices.format
import me.kavishdevar.librepods.core.devices.hasSameState
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

@SuppressLint("MissingPermission")
class BLEManager(
    private val context: Context,
    private val scope: CoroutineScope,

    private val getDevices: () -> Map<MacAddress, Device<*, *, *>>,

    private val diagnostics: NearbyDiagnostics,
    private val onBudsSeen: (AppleDevice, Boolean) -> Unit,
) {
    companion object {
        private const val TAG = "BLEManager"
    }

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        context.getSystemService(BluetoothManager::class.java)?.adapter
    }

    private val rpasByPublicMac = mutableMapOf<MacAddress, MutableSet<MacAddress>>()
    private val caseAddressByPublicMac = mutableMapOf<MacAddress, MutableSet<MacAddress>>()
    private val rejectedRandomMac = mutableSetOf<MacAddress>()

    data class ScanConfig(val mode: Int, val reportDelay: Long = 0L)

    private var retryAvailable = true
    private var activeConfig: ScanConfig? = null
    private var activeCallback: ScanCallback? = null
    private val starts = ArrayDeque<Long>()
    private var pendingStart: Job? = null

    private val lastSeenMap = ConcurrentHashMap<MacAddress, Long>()
    private val timeoutDuration = 5.seconds
    private var connectionTimeoutJob: Job? = null

    private fun recordSighting(mac: MacAddress) {
        lastSeenMap[mac] = SystemClock.elapsedRealtime()
        if (connectionTimeoutJob?.isActive == true) return
        // Keep expiring sightings across scan changes, then sleep until the next result.
        connectionTimeoutJob = scope.launch(Dispatchers.Main) {
            while (lastSeenMap.isNotEmpty()) {
                delay(timeoutDuration / 2)
                val now = SystemClock.elapsedRealtime()
                for ((address, seen) in lastSeenMap) {
                    if (now - seen <= timeoutDuration.inWholeMilliseconds) continue
                    lastSeenMap.remove(address)
                    val device = getDevices()[address]
                    if (device is AppleDevice && device.connectionState.value == ConnectionState.AVAILABLE) {
                        device.updateConnectionState(ConnectionState.DISCONNECTED)
                    }
                }
            }
        }
    }

    // Called on the main thread, like ScanCallback. Null suspends discovery.
    fun configure(config: ScanConfig?) {
        pendingStart?.cancel()
        pendingStart = null
        if (config == null) {
            diagnostics.scanError = null
            retryAvailable = true
        }
        if (activeConfig == config) return
        stop()
        if (config == null) return
        val bleScanner = bluetoothAdapter?.bluetoothLeScanner ?: return

        // Avoid exhausting the scan start quota during rapid screen or settings changes.
        val now = SystemClock.elapsedRealtime()
        while (starts.isNotEmpty() && now - starts.first() >= 31_000L) starts.removeFirst()
        if (starts.size >= 5) {
            pendingStart = scope.launch(Dispatchers.Main) {
                delay(31_000L - (now - starts.first()))
                pendingStart = null
                configure(config)
            }
            return
        }

        val scanSettings = ScanSettings.Builder()
            .setScanMode(config.mode)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .setNumOfMatches(ScanSettings.MATCH_NUM_MAX_ADVERTISEMENT)
            .setReportDelay(config.reportDelay)
            .build()

        // Match the standard 25-byte proximity payload, including variants with
        // different pairing flags. Identity is still checked against bonded devices.
        val budsFilter = ScanFilter.Builder()
            .setManufacturerData(0x004C, byteArrayOf(0x07, 0x19))
            .build()

        val pairedBudsFilter = ScanFilter.Builder()
            .setManufacturerData(0x004C, byteArrayOf(7, 0, 1), byteArrayOf(-1, 0, -1))
            .build()
        val chargingCaseFilter = ScanFilter.Builder()
            .setManufacturerData(
                0x004C,
                byteArrayOf(0x07, 0x00, 0x06),
                byteArrayOf(0xFF.toByte(), 0x00, 0xFF.toByte())
            )
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (activeCallback === this) processScanResult(result)
            }

            override fun onBatchScanResults(results: List<ScanResult?>?) {
                if (activeCallback === this) results?.filterNotNull()?.forEach { processScanResult(it) }
            }

            override fun onScanFailed(errorCode: Int) {
                if (activeCallback !== this) return
                Log.e(TAG, "BLE scan failed: $errorCode")
                scanFailed(config, errorCode)
            }
        }
        try {
            starts.addLast(now)
            bleScanner.startScan(listOf(budsFilter, chargingCaseFilter, pairedBudsFilter), scanSettings, callback)
            activeCallback = callback
            activeConfig = config
            diagnostics.scanning = true
            diagnostics.scanError = null
        } catch (e: Exception) {
            Log.e(TAG, "error starting BLE scan", e)
            scanFailed(config, -1)
        }
    }

    private fun scanFailed(config: ScanConfig, error: Int) {
        stop()
        diagnostics.scanError = error
        if (!retryAvailable) return
        retryAvailable = false
        pendingStart = scope.launch(Dispatchers.Main) {
            delay(31_000L)
            pendingStart = null
            configure(config)
        }
    }

    fun stop() {
        diagnostics.scanning = false
        pendingStart?.cancel()
        pendingStart = null
        val callback = activeCallback ?: return
        activeCallback = null
        activeConfig = null
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(callback)
        } catch (e: Exception) {
            Log.e(TAG, "error stopping BLE scan", e)
        }
    }

    private val irkMap = mutableMapOf<MacAddress, ByteArray>()
    private val encKeyMap = mutableMapOf<MacAddress, ByteArray>()

    // Run on the scan callback thread, including when keys arrive after the first scan.
    fun updateKeys(address: MacAddress, irk: ByteArray?, encKey: ByteArray?) {
        if (irk?.size == 16 && !irk.contentEquals(irkMap[address])) {
            irkMap[address] = irk
            rpasByPublicMac.remove(address)
        }
        diagnostics.identities = irkMap.size
        if (encKey?.size == 16) encKeyMap[address] = encKey
        diagnostics.identitiesWithBatteryKey = irkMap.keys.count { it in encKeyMap }
        rejectedRandomMac.clear()
    }

    private fun processScanResult(result: ScanResult) {
        diagnostics.results++
        val data = result.scanRecord?.getManufacturerSpecificData(0x004C) ?: return
        val payload = ProximityPayload.classify(data) ?: return
        retryAvailable = true
        val macAddress = MacAddress(result.device.address)
        if (payload == ProximityPayload.CASE) {
            if (macAddress !in rejectedRandomMac && !handleAppleCaseAdvertisement(macAddress, data)) {
                rejectedRandomMac.add(macAddress)
            }
            return
        }
        diagnostics.broadcasts++
        if (macAddress in rejectedRandomMac) return
        val deviceMac = resolveDeviceMac(macAddress) ?: return
        handleResolvedAppleBudsAdvertisement(deviceMac, data)
    }

    // Read-only: a diagnostic sighting must never populate the scanner's rejection
    // cache, refresh proximity, or initiate a connection.
    fun matchesPairedDevice(address: String): Boolean {
        val devices = getDevices()
        if (devices.keys.any { it.value.equals(address, ignoreCase = true) }) return true
        return irkMap.any { (device, irk) -> device in devices && verifyRPA(address, irk) }
    }

    private fun resolveDeviceMac(bleMac: MacAddress): MacAddress? {
        val devices = getDevices()
        var deviceMac: MacAddress? = devices[bleMac]?.macAddress

        if (deviceMac == null) {
            rpasByPublicMac.forEach { (address, addresses) ->
                if (addresses.contains(bleMac)) deviceMac = address
            }
        }

        if (deviceMac == null) {
            irkMap.forEach { (macAddress, irk) ->
                if (verifyRPA(bleMac.value, irk)) {
                    Log.i(TAG, "new RPA verified for device ${macAddress.toRedactedString()}")
                    deviceMac = macAddress
                    rpasByPublicMac.getOrPut(macAddress) { mutableSetOf() }.add(bleMac)
                }
            }
        }

        if (deviceMac == null) {
            rejectedRandomMac.add(bleMac)
        }

        return devices[deviceMac]?.macAddress
    }

    @Suppress("unused", "UnusedVariable")
    private fun handleResolvedAppleBudsAdvertisement(
        publicMac: MacAddress,
        data: ByteArray
    ) {
        // Only the detailed battery readings need the payload key. The device
        // identity has already been resolved and the activity flags are public.
        val plaintext = encKeyMap[publicMac]?.let { key ->
            try {
                @SuppressLint("GetInstance")
                val cipher = Cipher.getInstance("AES/ECB/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
                cipher.doFinal(data.copyOfRange(data.size - 16, data.size))
            } catch (_: java.security.GeneralSecurityException) {
                null
            }
        }

        recordSighting(publicMac)
        diagnostics.matched++
        diagnostics.lastMatchMs = SystemClock.elapsedRealtime()
        val status = data[5].toInt() and 0xFF
        val lid = data[8].toInt() and 0xFF
        val color = DeviceColor.fromProximity(data[9])
        val state = AccessoryState.fromProximity(data[10])

        val primaryLeft = ((status shr 5) and 0x01) == 1
        val thisInCase = ((status shr 6) and 0x01) == 1
        val xorFactor = primaryLeft xor thisInCase

        val isLeftInEar = if (xorFactor) (status and 0x08) != 0 else (status and 0x02) != 0
        val isRightInEar = if (xorFactor) (status and 0x02) != 0 else (status and 0x08) != 0

        diagnostics.lastState = state.name
        val wearing = isLeftInEar || isRightInEar
        diagnostics.inEar = wearing
        val isFlipped = !primaryLeft

        val leftByteIndex = if (isFlipped) 2 else 1
        val rightByteIndex = if (isFlipped) 1 else 2

        val batteries = buildSet<Battery> {
            if (plaintext == null) return@buildSet
            for ((component, index) in listOf(
                BatteryComponent.CASE to 3,
                BatteryComponent.LEFT to leftByteIndex,
                BatteryComponent.RIGHT to rightByteIndex
            )) {
                val raw = plaintext[index].toInt() and 0xFF
                if (raw == 0xFF) continue
                val charging = raw and 0x80 != 0
                add(
                    Battery(
                        component = component,
                        level = raw and 0x7F,
                        status = if (charging) BatteryStatus.CHARGING else BatteryStatus.NOT_CHARGING,
                        source = BatterySource.BUDS_ADVERT,
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }

        val caseCanBeOpen = !wearing && (thisInCase || batteries.any {
            it.component != BatteryComponent.CASE && it.status == BatteryStatus.CHARGING
        })
        val lidOpen = ((lid shr 3) and 0x01) == 0 && caseCanBeOpen

        val device = (getDevices()[publicMac] as? AppleDevice)

        if (device != null) {
            val previousState = device.state.value

            val updates = batteries.associateBy { it.component }
            val merged = (previousState.battery.filterNot { it.component in updates } + updates.values).toSet()

            val budInCase = batteries.find { it.component == BatteryComponent.LEFT }?.status != BatteryStatus.CHARGING ||
                    batteries.find { it.component == BatteryComponent.LEFT }?.status != BatteryStatus.OPTIMIZED_CHARGING ||
                    batteries.find { it.component == BatteryComponent.RIGHT }?.status != BatteryStatus.CHARGING ||
                    batteries.find { it.component == BatteryComponent.RIGHT }?.status != BatteryStatus.OPTIMIZED_CHARGING

            device.updateState { state ->
                state.copy(
                    battery = merged
                )
            }

            if (!previousState.battery.hasSameState(merged)) {
                Log.d(
                    TAG,
                    "battery changed for ${device.macAddress.toRedactedString()}: ${device.state.value.battery.format()}"
                )
            }

            if ((previousState.primaryComponent != if (primaryLeft) DeviceComponent.LEFT else DeviceComponent.RIGHT) && !budInCase) {
                device.updateState { state ->
                    state.copy(
                        primaryComponent = if (primaryLeft) DeviceComponent.LEFT else DeviceComponent.RIGHT
                    )
                }
                Log.d(TAG, "primary component changed for ${device.macAddress.toRedactedString()}: ${if (primaryLeft) DeviceComponent.LEFT else DeviceComponent.RIGHT}")
            }

            if (previousState.state != state) {
                device.updateState { appleState ->
                    appleState.copy(
                        state = state
                    )
                }
                Log.d(TAG, "state changed for ${device.macAddress.toRedactedString()}: $state")
            }

            if (previousState.caseLidOpen != lidOpen) {
                device.updateState {
                    it.copy(
                        caseLidOpen = lidOpen
                    )
                }
                Log.d(TAG, "case lid open changed for ${device.macAddress.toRedactedString()}: $lidOpen")
            }

            if (device.metadata.value.color != color) {
                device.updateMetadata {
                    it.copy(
                        color = color
                    )
                }
            }

            if (device.connectionState.value == ConnectionState.DISCONNECTED) {
                device.updateConnectionState(ConnectionState.AVAILABLE)
            }

            if (device.connectionState.value != ConnectionState.CONNECTED) {
                val leftCharging = batteries.any { it.component == BatteryComponent.LEFT && it.status == BatteryStatus.CHARGING }
                val rightCharging = batteries.any { it.component == BatteryComponent.RIGHT && it.status == BatteryStatus.CHARGING }

                device.updateState {
                    it.copy(
                        componentState = setOf(
                            DeviceComponentState(
                                component = DeviceComponent.LEFT,
                                status = if (isLeftInEar) ComponentStatus.IN_EAR else if (leftCharging || (primaryLeft && thisInCase)) ComponentStatus.IN_CASE else ComponentStatus.OUT_OF_EAR
                            ),
                            DeviceComponentState(
                                component = DeviceComponent.RIGHT,
                                status = if (isRightInEar) ComponentStatus.IN_EAR else if (rightCharging || (!primaryLeft && thisInCase)) ComponentStatus.IN_CASE else ComponentStatus.OUT_OF_EAR
                            )
                        )
                    )
                }
            }
            onBudsSeen(device, caseCanBeOpen)
        } else {
            Log.w(
                TAG,
                "that's weird! (device is not apple but has magic keys?)"
            )
            Log.d(
                TAG,
                "received advertisement from ${publicMac.toRedactedString()}: " +
                    "lidOpen=$lidOpen, state=${if (state == AccessoryState.Unknown) data[10].toHexString() else state}, " +
                    "isLeftInEar=$isLeftInEar, isRightInEar=$isRightInEar" + ", batteries=$batteries"
            )
        }
    }

    private fun handleAppleCaseAdvertisement(caseMac: MacAddress, data: ByteArray): Boolean {
        var offset = 0
        while (offset + 2 <= data.size) {
            val kind = data[offset].toInt() and 0xFF
            val rawLength = data[offset + 1].toInt() and 0xFF
            val length = rawLength and 0x1F
            val payloadStart = offset + 2
            val payloadEnd = payloadStart + length

            if (payloadEnd > data.size) break

            if (kind == 0x07 && length >= 17 && data[payloadStart] == 0x06.toByte()) {
                val encrypted = data.copyOfRange(payloadStart + 1, payloadStart + 17)

                for ((publicMac, key) in encKeyMap.toMap()) {
                    val plaintext = try {
                        @SuppressLint("GetInstance")
                        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
                        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
                        cipher.doFinal(encrypted)
                    } catch (_: Exception) {
                        continue
                    }

                    if (!isValidCasePlaintext(plaintext)) continue

                    val oldCaseMac = caseAddressByPublicMac[publicMac]?.firstOrNull()
                    if (oldCaseMac != caseMac) {
                        caseAddressByPublicMac[publicMac] = mutableSetOf(caseMac)
                        if (oldCaseMac != null) {
                            caseAddressByPublicMac[publicMac]?.add(oldCaseMac)
                        }
                    }

                    rejectedRandomMac.remove(caseMac)

                    val batteries = buildSet {
                        for ((component, index) in listOf(
                            BatteryComponent.CASE to 3,
                            BatteryComponent.LEFT to 4,
                            BatteryComponent.RIGHT to 5
                        )) {
                            val raw = plaintext[index].toInt() and 0xFF
                            if (raw == 0xFF) continue
                            val charging = raw and 0x80 != 0
                            add(
                                Battery(
                                    component,
                                    raw and 0x7F,
                                    if (charging) BatteryStatus.CHARGING else BatteryStatus.NOT_CHARGING,
                                    BatterySource.CASE_ADVERT,
                                    System.currentTimeMillis()
                                )
                            )
                        }
                    }

                    if (batteries.isNotEmpty()) {
                        val device = (getDevices()[publicMac] as? AppleDevice) ?: continue
                        val previousState = device.state.value

                        val updates = batteries.associateBy { it.component }
                        val merged = (previousState.battery.filterNot { it.component in updates } + updates.values).toSet()

                        device.updateState { state ->
                            state.copy(
                                battery = merged
                            )
                        }

                        if (!previousState.battery.hasSameState(merged)) {
                            Log.d(
                                TAG,
                                "battery changed for ${device.macAddress.toRedactedString()} from case: ${device.state.value.battery.format()}"
                            )
                        }
                    }

                    return true
                }
            }
            offset = payloadEnd
        }
        return false
    }

    private fun isValidCasePlaintext(pt: ByteArray): Boolean {
        if (pt.size != 16) return false
        if (pt[1] != 0x20.toByte() || pt[15] != 0.toByte()) return false
        return (3..5).all { index ->
            val battery = pt[index].toInt() and 0xFF
            battery == 0xFF || (battery and 0x7F) <= 100
        }
    }

    fun getCandidateDevicesForProxConnect(): List<Pair<AppleDevice, AccessoryState>> {
        val now = SystemClock.elapsedRealtime()
        return getDevices().values
            .filterIsInstance<AppleDevice>()
            .mapNotNull { device ->
                val lastSeen = lastSeenMap[device.macAddress] ?: return@mapNotNull null
                val accState = device.state.value.state

                val isFresh = (now - lastSeen) <= timeoutDuration.inWholeMilliseconds
                val isNotConnectedLocally = device.connectionState.value != ConnectionState.CONNECTED &&
                    device.connectionState.value != ConnectionState.CONNECTING
                val hasBudInEar = device.state.value.componentState.any { it.status == ComponentStatus.IN_EAR }

                if (isFresh && isNotConnectedLocally && hasBudInEar) {
                    device to accState
                } else {
                    null
                }
            }
    }
}
