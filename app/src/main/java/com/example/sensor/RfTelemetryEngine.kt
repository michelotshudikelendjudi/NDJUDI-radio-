package com.example.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult as BleScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult as WifiScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.telephony.CellInfo
import android.telephony.CellInfoCdma
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.local.AlertLogEntity
import com.example.data.local.FieldNoteEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.CellularSummary
import com.example.data.model.ChannelOccupancy
import com.example.data.model.EmfReading
import com.example.data.model.EmitterKind
import com.example.data.model.HardwareAuditItem
import com.example.data.model.MonitoredZone
import com.example.data.model.NetworkTelemetry
import com.example.data.model.PermissionStatusState
import com.example.data.model.RadioStation
import com.example.data.model.RfEmitter
import com.example.data.model.SecurityLevel
import com.example.data.model.SentinelThresholdConfig
import com.example.data.model.ThreatAssessment
import com.example.data.model.ThreatLevel
import com.example.data.model.UsbSdrDeviceInfo
import com.example.data.model.ZoneBriefing
import com.example.data.model.ZoneEventItem
import com.example.data.model.ZoneWeatherSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

class RfTelemetryEngine(private val context: Context) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val magnetometer = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val telephonyManager =
        appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _emfReading = MutableStateFlow(
        EmfReading(
            isAvailable = magnetometer != null,
            sensorName = magnetometer?.name ?: "Aucun magnétomètre"
        )
    )
    val emfReading: StateFlow<EmfReading> = _emfReading.asStateFlow()

    private val bleCache = ConcurrentHashMap<String, RfEmitter>()
    private var bleScanner: BluetoothLeScanner? = null
    private var isBleScanning = false
    private var emfBaselineAccumulator = 0f
    private var emfSampleCount = 0
    private var peakEmf = 0f

    private val bleCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: BleScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val permissions = readPermissionStatus()
            val safeName = try {
                if (permissions.bluetoothConnectGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    result.scanRecord?.deviceName ?: device.name
                } else {
                    result.scanRecord?.deviceName
                }
            } catch (_: SecurityException) {
                result.scanRecord?.deviceName
            }?.takeIf { it.isNotBlank() } ?: "Balise BLE"

            val uuids = result.scanRecord?.serviceUuids
                ?.joinToString(", ") { it.uuid.toString().take(8).uppercase(Locale.US) }
                .orEmpty()
            val txPower = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                result.txPower != BleScanResult.TX_POWER_NOT_PRESENT
            ) result.txPower else null
            val connectable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (result.isConnectable) "Connectable" else "Diffusion"
            } else {
                "Annonce"
            }

            bleCache[address] = RfEmitter(
                id = "ble_$address",
                displayName = safeName,
                address = address,
                kind = EmitterKind.BLE,
                rssiDbm = result.rssi,
                frequencyMhz = 2402,
                channel = null,
                channelWidthMhz = 2,
                security = SecurityLevel.BLE_PUBLIC,
                capabilities = if (uuids.isNotBlank()) "$connectable · UUID $uuids" else connectable,
                txPowerDbm = txPower,
                extraDetail = "BLE ADV · RSSI ${result.rssi} dBm",
                lastSeenMs = System.currentTimeMillis()
            )
        }

        override fun onScanFailed(errorCode: Int) {
            isBleScanning = false
        }
    }

    fun startMagnetometer() {
        val sensor = magnetometer ?: return
        try {
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        } catch (_: Exception) {
        }
    }

    fun stopMagnetometer() {
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleScan() {
        val perms = readPermissionStatus()
        if (!perms.bluetoothScanGranted || isBleScanning) return
        try {
            val adapter = bluetoothManager?.adapter ?: return
            if (!adapter.isEnabled) return
            val scanner = adapter.bluetoothLeScanner ?: return
            bleScanner = scanner
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, bleCallback)
            isBleScanning = true
        } catch (_: SecurityException) {
            isBleScanning = false
        } catch (_: IllegalStateException) {
            isBleScanning = false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleScan() {
        if (!isBleScanning) return
        try {
            bleScanner?.stopScan(bleCallback)
        } catch (_: Exception) {
        } finally {
            isBleScanning = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_MAGNETIC_FIELD) return
        val x = event.values.getOrNull(0) ?: return
        val y = event.values.getOrNull(1) ?: return
        val z = event.values.getOrNull(2) ?: return
        val mag = sqrt(x * x + y * y + z * z)
        if (mag > peakEmf) peakEmf = mag

        if (emfSampleCount < 30) {
            emfBaselineAccumulator += mag
            emfSampleCount++
        }
        val baseline = if (emfSampleCount > 0) emfBaselineAccumulator / emfSampleCount else 45f

        _emfReading.value = EmfReading(
            xMicroTesla = x,
            yMicroTesla = y,
            zMicroTesla = z,
            magnitudeMicroTesla = mag,
            baselineMicroTesla = baseline,
            peakMicroTesla = peakEmf,
            isAvailable = true,
            sensorName = magnetometer?.name ?: "Magnétomètre",
            timestampMs = System.currentTimeMillis()
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun resetEmfPeak() {
        peakEmf = _emfReading.value.magnitudeMicroTesla
        emfBaselineAccumulator = _emfReading.value.magnitudeMicroTesla
        emfSampleCount = if (emfBaselineAccumulator > 0f) 1 else 0
        _emfReading.value = _emfReading.value.copy(
            peakMicroTesla = peakEmf,
            baselineMicroTesla = if (emfBaselineAccumulator > 0f) emfBaselineAccumulator else 45f
        )
    }

    fun readPermissionStatus(): PermissionStatusState {
        fun granted(perm: String): Boolean =
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED

        val btScan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            granted(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            granted(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        val btConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            granted(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            true
        }
        return PermissionStatusState(
            fineLocationGranted = granted(Manifest.permission.ACCESS_FINE_LOCATION),
            coarseLocationGranted = granted(Manifest.permission.ACCESS_COARSE_LOCATION),
            bluetoothScanGranted = btScan,
            bluetoothConnectGranted = btConnect,
            readPhoneStateGranted = granted(Manifest.permission.READ_PHONE_STATE)
        )
    }

    fun requiredRuntimePermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list += Manifest.permission.BLUETOOTH_SCAN
            list += Manifest.permission.BLUETOOTH_CONNECT
        }
        return list.toTypedArray()
    }

    @Suppress("DEPRECATION")
    fun readNetworkTelemetry(): NetworkTelemetry {
        val airplane = try {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        } catch (_: Exception) {
            false
        }
        val cm = connectivityManager ?: return NetworkTelemetry(isAirplaneMode = airplane)
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val isEth = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val isBt = caps?.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) == true
        val isMetered = caps?.let { !it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) } ?: false
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
        val upKbps = try { caps?.linkUpstreamBandwidthKbps ?: 0 } catch (_: Exception) { 0 }

        val transport = when {
            airplane && !isWifi -> "Mode avion"
            isWifi -> "Wi-Fi"
            isCell -> "Cellulaire"
            isEth -> "Ethernet"
            isBt -> "Bluetooth PAN"
            caps != null -> "Liaison active"
            else -> "Déconnecté"
        }

        var wifiSsid = ""
        var linkSpeed = 0
        var freq = 0
        var rssi: Int? = null
        if (isWifi && wifiManager != null) {
            try {
                val info = wifiManager.connectionInfo
                if (info != null) {
                    val rawSsid = info.ssid?.removeSurrounding("\"") ?: ""
                    wifiSsid = if (rawSsid == "<unknown ssid>") "" else rawSsid
                    linkSpeed = info.linkSpeed.coerceAtLeast(0)
                    freq = info.frequency.coerceAtLeast(0)
                    rssi = if (info.rssi in -126..-1) info.rssi else null
                }
            } catch (_: SecurityException) {
            }
        }

        return NetworkTelemetry(
            isConnected = caps != null,
            transportLabel = transport,
            isWifiConnected = isWifi,
            isCellularConnected = isCell,
            isVpnActive = isVpn,
            isMetered = isMetered,
            isAirplaneMode = airplane,
            downstreamKbps = downKbps,
            upstreamKbps = upKbps,
            wifiSsid = wifiSsid,
            wifiLinkSpeedMbps = linkSpeed,
            wifiFrequencyMhz = freq,
            wifiRssiDbm = rssi
        )
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun triggerWifiScanAndRead(
        trustedAddresses: Set<String>,
        triggerHardwareScan: Boolean
    ): List<RfEmitter> {
        val perms = readPermissionStatus()
        val wm = wifiManager ?: return emptyList()
        if (!perms.fineLocationGranted) return emptyList()

        if (triggerHardwareScan) {
            try {
                wm.startScan()
            } catch (_: Exception) {
            }
        }

        val connectedBssid = try {
            wm.connectionInfo?.bssid?.uppercase(Locale.US)
        } catch (_: Exception) {
            null
        }

        val results: List<WifiScanResult> = try {
            wm.scanResults.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }

        return results.mapNotNull { sr ->
            val bssid = sr.BSSID?.uppercase(Locale.US) ?: return@mapNotNull null
            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()?.removeSurrounding("\"").orEmpty()
            } else {
                sr.SSID.orEmpty()
            }.ifBlank { "<SSID masqué>" }

            val freq = sr.frequency
            val kind = when {
                freq >= 5925 -> EmitterKind.WIFI_6
                freq >= 5000 -> EmitterKind.WIFI_5
                else -> EmitterKind.WIFI_24
            }
            val channel = frequencyToWifiChannel(freq)
            val widthMhz = when (sr.channelWidth) {
                WifiScanResult.CHANNEL_WIDTH_40MHZ -> 40
                WifiScanResult.CHANNEL_WIDTH_80MHZ -> 80
                WifiScanResult.CHANNEL_WIDTH_160MHZ -> 160
                WifiScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
                else -> 20
            }
            val caps = sr.capabilities.orEmpty()
            val security = parseWifiSecurity(caps)
            val isConnected = connectedBssid != null && connectedBssid == bssid

            RfEmitter(
                id = "wifi_$bssid",
                displayName = ssid,
                address = bssid,
                kind = kind,
                rssiDbm = sr.level,
                frequencyMhz = freq,
                channel = channel,
                channelWidthMhz = widthMhz,
                security = security,
                capabilities = caps.ifBlank { "[ESS]" },
                isConnected = isConnected,
                isTrusted = trustedAddresses.contains(bssid),
                extraDetail = "Canal ${channel ?: "—"} · ${widthMhz} MHz",
                lastSeenMs = System.currentTimeMillis()
            )
        }
    }

    fun snapshotBleEmitters(trustedAddresses: Set<String>): List<RfEmitter> {
        val cutoff = System.currentTimeMillis() - 45_000L
        bleCache.entries.removeIf { it.value.lastSeenMs < cutoff }
        return bleCache.values.map { emitter ->
            emitter.copy(isTrusted = trustedAddresses.contains(emitter.address))
        }
    }

    @SuppressLint("MissingPermission")
    fun readCellularTelemetry(trustedAddresses: Set<String>): Pair<CellularSummary, List<RfEmitter>> {
        val tm = telephonyManager ?: return CellularSummary() to emptyList()
        val perms = readPermissionStatus()
        val operator = tm.networkOperatorName.orEmpty().ifBlank { "Aucun opérateur" }
        val country = tm.simCountryIso.orEmpty().uppercase(Locale.US)
        val mccMnc = tm.networkOperator.orEmpty()

        val networkType = if (perms.readPhoneStateGranted) {
            try {
                mapNetworkType(tm.dataNetworkType)
            } catch (_: SecurityException) {
                "Autorisation requise"
            }
        } else {
            "Autorisation requise"
        }

        val dataState = when (tm.dataState) {
            TelephonyManager.DATA_CONNECTED -> "Connecté"
            TelephonyManager.DATA_CONNECTING -> "Connexion…"
            TelephonyManager.DATA_SUSPENDED -> "Suspendu"
            TelephonyManager.DATA_DISCONNECTED -> "Déconnecté"
            else -> "Inconnu"
        }

        val cellEmitters = mutableListOf<RfEmitter>()
        if (perms.fineLocationGranted) {
            val cells: List<CellInfo> = try {
                tm.allCellInfo.orEmpty()
            } catch (_: SecurityException) {
                emptyList()
            }
            cells.forEachIndexed { idx, info ->
                val emitter = cellInfoToEmitter(info, idx, operator, trustedAddresses)
                if (emitter != null) cellEmitters += emitter
            }
        }

        val servingDbm = cellEmitters.firstOrNull { it.isConnected }?.rssiDbm
            ?: cellEmitters.maxByOrNull { it.rssiDbm }?.rssiDbm

        val summary = CellularSummary(
            operatorName = operator,
            simCountryIso = country,
            networkType = networkType,
            dataStateLabel = dataState,
            cellCount = cellEmitters.size,
            servingDbm = servingDbm,
            mccMnc = mccMnc,
            isAvailable = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        )
        return summary to cellEmitters
    }

    private fun cellInfoToEmitter(
        info: CellInfo,
        index: Int,
        operator: String,
        trustedAddresses: Set<String>
    ): RfEmitter? {
        val role = if (info.isRegistered) "Active" else "Voisine"
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info is CellInfoNr -> {
                val strength = info.cellSignalStrength as? CellSignalStrengthNr
                val dbm = strength?.dbm ?: -120
                val id = info.cellIdentity.toString().hashCode().and(0xFFFF)
                val addr = "NR-$id-$index"
                RfEmitter(
                    id = "cell_$addr",
                    displayName = "$operator 5G NR ($role)",
                    address = addr,
                    kind = EmitterKind.CELLULAR,
                    rssiDbm = dbm.coerceIn(-140, -30),
                    frequencyMhz = 3500,
                    channel = null,
                    channelWidthMhz = null,
                    security = SecurityLevel.CELL_NET,
                    capabilities = "5G NR · Cellule $role",
                    isConnected = info.isRegistered,
                    isTrusted = trustedAddresses.contains(addr),
                    extraDetail = "Cellule NR · $dbm dBm"
                )
            }
            info is CellInfoLte -> {
                val ci = info.cellIdentity.ci.takeIf { it != Int.MAX_VALUE }
                val pci = info.cellIdentity.pci.takeIf { it != Int.MAX_VALUE }
                val tac = info.cellIdentity.tac.takeIf { it != Int.MAX_VALUE }
                val earfcn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    info.cellIdentity.earfcn.takeIf { it != Int.MAX_VALUE }
                } else null
                val dbm = info.cellSignalStrength.dbm
                val addr = "LTE-${ci ?: pci ?: index}"
                RfEmitter(
                    id = "cell_$addr",
                    displayName = "$operator LTE ($role)",
                    address = addr,
                    kind = EmitterKind.CELLULAR,
                    rssiDbm = dbm.coerceIn(-140, -30),
                    frequencyMhz = earfcnToApproxMhz(earfcn),
                    channel = earfcn,
                    channelWidthMhz = null,
                    security = SecurityLevel.CELL_NET,
                    capabilities = "LTE · PCI ${pci ?: "—"} · TAC ${tac ?: "—"}",
                    isConnected = info.isRegistered,
                    isTrusted = trustedAddresses.contains(addr),
                    extraDetail = "$role · CI ${ci ?: "—"} · EARFCN ${earfcn ?: "—"}"
                )
            }
            info is CellInfoWcdma -> {
                val cid = info.cellIdentity.cid.takeIf { it != Int.MAX_VALUE }
                val dbm = info.cellSignalStrength.dbm
                val addr = "WCDMA-${cid ?: index}"
                RfEmitter(
                    id = "cell_$addr",
                    displayName = "$operator 3G ($role)",
                    address = addr,
                    kind = EmitterKind.CELLULAR,
                    rssiDbm = dbm.coerceIn(-120, -30),
                    frequencyMhz = 2100,
                    channel = null,
                    channelWidthMhz = 5,
                    security = SecurityLevel.CELL_NET,
                    capabilities = "WCDMA · Cellule $role",
                    isConnected = info.isRegistered,
                    isTrusted = trustedAddresses.contains(addr),
                    extraDetail = "$role · CID ${cid ?: "—"}"
                )
            }
            info is CellInfoGsm -> {
                val cid = info.cellIdentity.cid.takeIf { it != Int.MAX_VALUE }
                val dbm = info.cellSignalStrength.dbm
                val addr = "GSM-${cid ?: index}"
                RfEmitter(
                    id = "cell_$addr",
                    displayName = "$operator 2G GSM ($role)",
                    address = addr,
                    kind = EmitterKind.CELLULAR,
                    rssiDbm = dbm.coerceIn(-120, -30),
                    frequencyMhz = 900,
                    channel = null,
                    channelWidthMhz = null,
                    security = SecurityLevel.CELL_NET,
                    capabilities = "GSM · Cellule $role",
                    isConnected = info.isRegistered,
                    isTrusted = trustedAddresses.contains(addr),
                    extraDetail = "$role · CID ${cid ?: "—"}"
                )
            }
            info is CellInfoCdma -> {
                val sid = info.cellIdentity.systemId.takeIf { it != Int.MAX_VALUE }
                val dbm = info.cellSignalStrength.dbm
                val addr = "CDMA-${sid ?: index}"
                RfEmitter(
                    id = "cell_$addr",
                    displayName = "$operator CDMA ($role)",
                    address = addr,
                    kind = EmitterKind.CELLULAR,
                    rssiDbm = dbm.coerceIn(-120, -30),
                    frequencyMhz = 850,
                    channel = null,
                    channelWidthMhz = null,
                    security = SecurityLevel.CELL_NET,
                    capabilities = "CDMA · Cellule $role",
                    isConnected = info.isRegistered,
                    isTrusted = trustedAddresses.contains(addr),
                    extraDetail = "$role · SID ${sid ?: "—"}"
                )
            }
            else -> null
        }
    }

    fun computeChannelOccupancy(emitters: List<RfEmitter>): List<ChannelOccupancy> {
        val grouped = emitters
            .filter {
                (it.kind == EmitterKind.WIFI_24 || it.kind == EmitterKind.WIFI_5) &&
                    it.channel != null
            }
            .groupBy { (if (it.kind == EmitterKind.WIFI_24) "2.4 GHz" else "5 GHz") to (it.channel ?: 0) }

        return grouped.map { (key, list) ->
            ChannelOccupancy(
                bandLabel = key.first,
                channel = key.second,
                centerFreqMhz = list.first().frequencyMhz,
                count = list.size,
                peakRssiDbm = list.maxOf { it.rssiDbm }
            )
        }.sortedWith(compareBy({ it.bandLabel }, { it.channel }))
    }

    fun analyzeAnomalies(
        emitters: List<RfEmitter>,
        emf: EmfReading,
        network: NetworkTelemetry,
        config: SentinelThresholdConfig,
        trustedAddresses: Set<String>
    ): Pair<List<RfEmitter>, Pair<ThreatAssessment, List<AlertLogEntity>>> {
        val generatedAlerts = mutableListOf<AlertLogEntity>()
        val flagMap = mutableMapOf<String, MutableList<String>>()
        fun addFlag(address: String, flag: String) {
            flagMap.getOrPut(address) { mutableListOf() }.add(flag)
        }

        val wifiBySsid = emitters
            .filter {
                it.kind != EmitterKind.BLE &&
                    it.kind != EmitterKind.CELLULAR &&
                    !it.displayName.startsWith("<SSID")
            }
            .groupBy { it.displayName }

        if (config.flagDuplicateSsid) {
            wifiBySsid.forEach { (ssid, aps) ->
                val securities = aps.map { it.security }.distinct()
                if (aps.size >= 2 && securities.size > 1) {
                    val untrusted = aps.filterNot { trustedAddresses.contains(it.address) }
                    if (untrusted.isNotEmpty()) {
                        untrusted.forEach { addFlag(it.address, "Sécurité mixte") }
                        generatedAlerts += AlertLogEntity(
                            signatureKey = "dup_ssid_$ssid",
                            severity = AlertSeverity.CRITICAL.name,
                            category = "EVIL_TWIN",
                            title = "Sécurité mixte sur « $ssid »",
                            detail = "${aps.size} points d'accès partagent le SSID « $ssid » avec des modes de chiffrement différents (${securities.joinToString { it.label }}).",
                            emitterAddress = untrusted.first().address,
                            signalMetric = "${untrusted.maxOf { it.rssiDbm }} dBm"
                        )
                    }
                }
            }
        }

        emitters.forEach { em ->
            val trusted = trustedAddresses.contains(em.address)
            if (config.flagOpenWifi && em.kind != EmitterKind.BLE && em.kind != EmitterKind.CELLULAR) {
                if (em.security == SecurityLevel.OPEN || em.security == SecurityLevel.WEP) {
                    addFlag(em.address, if (em.security == SecurityLevel.OPEN) "Réseau ouvert" else "WEP obsolète")
                    if (!trusted) {
                        generatedAlerts += AlertLogEntity(
                            signatureKey = "open_${em.address}",
                            severity = if (em.isConnected) AlertSeverity.CRITICAL.name else AlertSeverity.WARNING.name,
                            category = "WIFI_SECURITY",
                            title = "Wi-Fi ${em.security.label} : ${em.displayName}",
                            detail = if (em.isConnected) {
                                "Connecté actuellement au réseau non chiffré ${em.address}."
                            } else {
                                "Point d'accès ${em.security.label} (${em.address}) détecté sur le canal ${em.channel ?: "—"}."
                            },
                            emitterAddress = em.address,
                            signalMetric = "${em.rssiDbm} dBm"
                        )
                    }
                }
            }

            if (!trusted && em.kind != EmitterKind.CELLULAR && em.rssiDbm >= config.proximityRssiThresholdDbm) {
                addFlag(em.address, "Proximité forte")
                generatedAlerts += AlertLogEntity(
                    signatureKey = "prox_${em.address}",
                    severity = AlertSeverity.INFO.name,
                    category = "PROXIMITY",
                    title = "Émetteur proche (${em.kind.shortLabel}) : ${em.displayName}",
                    detail = "Signal ${em.rssiDbm} dBm supérieur au seuil (${config.proximityRssiThresholdDbm} dBm).",
                    emitterAddress = em.address,
                    signalMetric = "${em.rssiDbm} dBm"
                )
            }
        }

        if (emf.isAvailable && emf.magnitudeMicroTesla >= config.emfSpikeThresholdUt) {
            generatedAlerts += AlertLogEntity(
                signatureKey = "emf_spike_${(emf.magnitudeMicroTesla / 10).toInt()}",
                severity = if (emf.magnitudeMicroTesla >= config.emfSpikeThresholdUt * 1.4f) {
                    AlertSeverity.CRITICAL.name
                } else {
                    AlertSeverity.WARNING.name
                },
                category = "EMF_SPIKE",
                title = "Pic de flux magnétique détecté",
                detail = String.format(
                    Locale.US,
                    "Champ ambiant à %.1f µT (seuil %.0f µT, référence %.1f µT).",
                    emf.magnitudeMicroTesla,
                    config.emfSpikeThresholdUt,
                    emf.baselineMicroTesla
                ),
                signalMetric = String.format(Locale.US, "%.1f µT", emf.magnitudeMicroTesla)
            )
        }

        val annotated = emitters.map { em ->
            em.copy(threatFlags = flagMap[em.address].orEmpty())
        }

        val hasCritical = generatedAlerts.any { it.severity == AlertSeverity.CRITICAL.name }
        val hasWarning = generatedAlerts.any { it.severity == AlertSeverity.WARNING.name }
        val hasInfo = generatedAlerts.any { it.severity == AlertSeverity.INFO.name }

        val assessment = when {
            network.isAirplaneMode && !network.isWifiConnected -> ThreatAssessment(
                level = ThreatLevel.NOMINAL,
                headline = "Silence radio actif",
                summary = "Mode avion activé. Les radios Wi-Fi et cellulaires sont coupées.",
                activeFlagCount = 0
            )
            hasCritical -> ThreatAssessment(
                level = ThreatLevel.CRITICAL,
                headline = "Anomalie détectée",
                summary = generatedAlerts.first { it.severity == AlertSeverity.CRITICAL.name }.title,
                activeFlagCount = generatedAlerts.size
            )
            hasWarning -> ThreatAssessment(
                level = ThreatLevel.WARNING,
                headline = "Prudence recommandée",
                summary = generatedAlerts.first { it.severity == AlertSeverity.WARNING.name }.title,
                activeFlagCount = generatedAlerts.size
            )
            hasInfo -> ThreatAssessment(
                level = ThreatLevel.ELEVATED,
                headline = "Activité RF élevée",
                summary = "${generatedAlerts.size} indicateur(s) de proximité au-dessus du seuil.",
                activeFlagCount = generatedAlerts.size
            )
            emitters.isNotEmpty() || emf.isAvailable -> ThreatAssessment(
                level = ThreatLevel.NOMINAL,
                headline = "Espace aérien nominal",
                summary = "${emitters.size} émetteur(s) suivi(s) · champ ${String.format(Locale.US, "%.1f", emf.magnitudeMicroTesla)} µT.",
                activeFlagCount = 0
            )
            else -> ThreatAssessment(
                level = ThreatLevel.NOMINAL,
                headline = "Mode veille",
                summary = "Autorisez les capteurs radio pour balayer les bandes locales ou utilisez l'onglet 500 km.",
                activeFlagCount = 0
            )
        }

        return annotated to (assessment to generatedAlerts)
    }

    fun buildHardwareAudit(permissions: PermissionStatusState): List<HardwareAuditItem> {
        val pm = appContext.packageManager
        val hasWifi = pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
        val hasBle = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val hasCell = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val has5Ghz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try { wifiManager?.is5GHzBandSupported == true } catch (_: Exception) { false }
        } else hasWifi
        val has6Ghz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try { wifiManager?.is6GHzBandSupported == true } catch (_: Exception) { false }
        } else false
        val btEnabled = try { bluetoothManager?.adapter?.isEnabled == true } catch (_: Exception) { false }

        return listOf(
            HardwareAuditItem(
                id = "wifi",
                label = "Radio Wi-Fi",
                statusText = when {
                    !hasWifi -> "Absente"
                    wifiManager?.isWifiEnabled == true -> "Activée"
                    else -> "Désactivée"
                },
                isAvailable = hasWifi && wifiManager?.isWifiEnabled == true,
                detail = buildString {
                    append(if (hasWifi) "Matériel 802.11 présent" else "Pas de Wi-Fi")
                    if (has5Ghz) append(" · 5 GHz")
                    if (has6Ghz) append(" · 6 GHz")
                }
            ),
            HardwareAuditItem(
                id = "ble",
                label = "Scanner Bluetooth LE",
                statusText = when {
                    !hasBle -> "Absent"
                    !btEnabled -> "Éteint"
                    !permissions.bluetoothScanGranted -> "Non autorisé"
                    else -> "Actif"
                },
                isAvailable = hasBle && btEnabled && permissions.bluetoothScanGranted,
                detail = if (hasBle) "Écoute passive des annonces BLE" else "BLE non pris en charge"
            ),
            HardwareAuditItem(
                id = "cell",
                label = "Modem cellulaire",
                statusText = when {
                    !hasCell -> "Absent"
                    !permissions.readPhoneStateGranted -> "Limité"
                    else -> "Prêt"
                },
                isAvailable = hasCell,
                detail = if (hasCell) "Lecteur de cellules actives et voisines" else "Pas de téléphonie"
            ),
            HardwareAuditItem(
                id = "mag",
                label = "Magnétomètre (EMF)",
                statusText = if (magnetometer != null) "Actif" else "Absent",
                isAvailable = magnetometer != null,
                detail = magnetometer?.let { "${it.vendor} · ${it.name}" } ?: "Aucun capteur magnétique"
            ),
            HardwareAuditItem(
                id = "loc",
                label = "Autorisation localisation",
                statusText = if (permissions.fineLocationGranted) "Accordée" else "Requise",
                isAvailable = permissions.fineLocationGranted,
                detail = "Nécessaire pour Wi-Fi BSSID, cellules et GPS 500 km"
            )
        )
    }

    fun triggerCriticalHaptic() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(180)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun buildExportReport(
        emitters: List<RfEmitter>,
        emf: EmfReading,
        network: NetworkTelemetry,
        cellular: CellularSummary,
        alerts: List<AlertLogEntity>,
        notes: List<FieldNoteEntity>,
        zone: MonitoredZone,
        radiusKm: Int,
        stations: List<RadioStation>,
        zoneEvents: List<ZoneEventItem>,
        weather: ZoneWeatherSnapshot? = null,
        aiBriefing: ZoneBriefing? = null,
        usbDevices: List<UsbSdrDeviceInfo> = emptyList()
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.FRANCE)
        val sb = StringBuilder()
        sb.appendLine("NDJUDI RADIO SENTINEL — RAPPORT DE SITUATION & TÉLÉMÉTRIE")
        sb.appendLine("Généré le : ${fmt.format(Date())}")
        sb.appendLine(
            String.format(
                Locale.US,
                "Zone longue portée : %s (%s) · %.4f, %.4f · Rayon %d km",
                zone.name,
                zone.countryCode,
                zone.latitude,
                zone.longitude,
                radiusKm
            )
        )
        sb.appendLine("Liaison : ${network.transportLabel} | VPN : ${network.isVpnActive} | Débit desc. : ${network.downstreamKbps} kbps")
        sb.appendLine("Cellulaire : ${cellular.operatorName} (${cellular.networkType}) | Cellules : ${cellular.cellCount}")
        sb.appendLine(
            String.format(
                Locale.US,
                "Flux EMF : %.1f µT (Pic %.1f µT, Référence %.1f µT)",
                emf.magnitudeMicroTesla,
                emf.peakMicroTesla,
                emf.baselineMicroTesla
            )
        )
        val sdrs = usbDevices.filter { it.isKnownSdr }
        sb.appendLine(
            "Récepteur SDR USB OTG : " + if (sdrs.isEmpty()) "Aucun branché"
            else sdrs.joinToString { "${it.sdrTypeLabel} (${it.vidPidHex})" }
        )
        weather?.let { w ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    "Météo zone : %s · %.0f°C · Vent %.0f km/h (rafales %.0f km/h) · Pluie %.1f mm",
                    w.conditionLabel,
                    w.temperatureC,
                    w.windSpeedKmh,
                    w.windGustsKmh,
                    w.precipitationMm
                )
            )
        }
        aiBriefing?.let { b ->
            sb.appendLine()
            sb.appendLine("--- SYNTHÈSE IA DE ZONE (${b.threatLevel.label}) ---")
            sb.appendLine(b.headline)
            sb.appendLine(b.situationSummary)
            if (b.radioContext.isNotBlank()) sb.appendLine("Contexte radio : ${b.radioContext}")
            if (b.recommendedAction.isNotBlank()) sb.appendLine("Recommandation : ${b.recommendedAction}")
        }
        sb.appendLine()
        sb.appendLine("--- STATIONS RADIO LONGUE PORTÉE (${stations.size}) ---")
        stations.take(25).forEach { s ->
            val d = s.distanceKm?.let { "${it.toInt()} km (${s.bearingLabel})" } ?: "régional"
            sb.appendLine("${s.name} | ${s.country} | $d | ${s.language} | ${s.bitrateKbps} kbps")
        }
        sb.appendLine()
        sb.appendLine("--- ÉVÉNEMENTS DE ZONE (${zoneEvents.size}) ---")
        zoneEvents.take(20).forEach { e ->
            sb.appendLine("[${e.kind.label} / ${e.severity.label}] ${e.title}")
        }
        sb.appendLine()
        sb.appendLine("--- ÉMETTEURS LOCAUX (${emitters.size}) ---")
        emitters.sortedByDescending { it.rssiDbm }.forEach { em ->
            sb.appendLine("${em.kind.shortLabel} | ${em.displayName} | ${em.address} | ${em.rssiDbm} dBm | ${em.frequencyMhz} MHz | ${em.security.label}")
        }
        sb.appendLine()
        sb.appendLine("--- ALERTES ENREGISTRÉES (${alerts.size}) ---")
        alerts.take(50).forEach { a ->
            sb.appendLine("[${fmt.format(Date(a.timestampMs))}] ${a.severity} | ${a.title} | ${a.signalMetric}")
        }
        if (notes.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("--- NOTES DE TERRAIN (${notes.size}) ---")
            notes.take(30).forEach { n ->
                sb.appendLine("[${fmt.format(Date(n.timestampMs))}] ${n.title} : ${n.body}")
            }
        }
        return sb.toString()
    }

    fun shareReport(reportText: String) {
        shareText("Rapport Ndjudi Radio Sentinel", reportText)
    }

    fun shareText(subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(chooser)
    }

    private fun parseWifiSecurity(caps: String): SecurityLevel {
        val up = caps.uppercase(Locale.US)
        return when {
            up.contains("WPA3") || up.contains("SAE") -> SecurityLevel.WPA3
            up.contains("WPA2") || up.contains("RSN") -> SecurityLevel.WPA2
            up.contains("WPA") -> SecurityLevel.WPA
            up.contains("WEP") -> SecurityLevel.WEP
            up.contains("ESS") && !up.contains("PSK") && !up.contains("EAP") -> SecurityLevel.OPEN
            else -> SecurityLevel.UNKNOWN
        }
    }

    private fun frequencyToWifiChannel(freqMhz: Int): Int? = when {
        freqMhz == 2484 -> 14
        freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
        freqMhz in 5160..5885 -> (freqMhz - 5000) / 5
        freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
        else -> null
    }

    private fun earfcnToApproxMhz(earfcn: Int?): Int {
        if (earfcn == null) return 1800
        return when (earfcn) {
            in 0..599 -> 2100
            in 1200..1949 -> 1800
            in 2400..2649 -> 850
            in 2750..3449 -> 2600
            in 3450..3799 -> 900
            in 5000..5179 -> 700
            in 6150..6449 -> 800
            else -> 1900
        }
    }

    @Suppress("DEPRECATION")
    private fun mapNetworkType(type: Int): String = when (type) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA -> "3G HSPA"
        TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
        TelephonyManager.NETWORK_TYPE_EDGE -> "2G EDGE"
        TelephonyManager.NETWORK_TYPE_GPRS -> "2G GPRS"
        TelephonyManager.NETWORK_TYPE_GSM -> "2G GSM"
        TelephonyManager.NETWORK_TYPE_CDMA,
        TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A -> "CDMA"
        else -> "Aucune donnée"
    }
}
