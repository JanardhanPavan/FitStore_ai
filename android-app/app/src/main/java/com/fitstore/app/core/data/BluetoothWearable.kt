package com.fitstore.app.core.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.location.LocationManagerCompat
import com.fitstore.app.core.domain.HeartRate
import com.fitstore.app.core.model.Beat
import com.fitstore.app.core.model.DeviceKind
import com.fitstore.app.core.model.Wearable
import com.fitstore.app.core.model.WearableProblem
import com.fitstore.app.core.model.WearableState
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private fun short(id: String): UUID = UUID.fromString("0000$id-0000-1000-8000-00805f9b34fb")

val HeartRateService: UUID = short("180d")
val HeartRateReading: UUID = short("2a37")
private val BatteryService = short("180f")
private val BatteryLevel = short("2a19")
private val SendUpdates = short("2902")

private const val SEARCH_MS = 15_000L
private const val CONNECT_MS = 20_000L
/** How long to wait for a device that went out of reach. */
private const val RETURN_MS = 180_000L
/** Without news for this long, the last number is no longer true. */
private const val STALE_MS = 10_000L

/** What Android has to allow before [BluetoothWearableRepository.scan] can work. */
val BluetoothPermissions: List<String> =
    if (Build.VERSION.SDK_INT >= 31) listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    else listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

/**
 * Reads live heart rate from any device that follows the Bluetooth heart rate standard. Everything
 * here runs on the main thread: Bluetooth answers on its own threads, so each answer is handed over first.
 */
@SuppressLint("MissingPermission") // allowed() is checked before each use, and Android may still take it back, see guarded().
@Singleton
class BluetoothWearableRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:AppScope private val scope: CoroutineScope,
) : WearableRepository {
    private val prefs = context.getSharedPreferences("wearable", Context.MODE_PRIVATE)
    private val adapter: BluetoothAdapter? get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    override val state = MutableStateFlow<WearableState>(WearableState.None())
    override val heartRate = MutableStateFlow<Beat?>(null)
    override val last = MutableStateFlow(
        prefs.getString("id", null)?.let { id ->
            val name = prefs.getString("name", null) ?: "Heart rate device"
            Wearable(id, name, DeviceKind.entries.find { it.name == prefs.getString("kind", null) } ?: DeviceKind.Other)
        },
    )

    private var search: ScanCallback? = null
    private var gatt: BluetoothGatt? = null
    private var timer: Job? = null
    private var stale: Job? = null
    /** True while connecting by itself at the start, so a failure there shows no error. */
    private var quiet = false

    private fun allowed(): Boolean {
        // Either location permission shows up as allowed on old phones, but only the fine one finds devices from Android 10.
        val needed = if (Build.VERSION.SDK_INT >= 31) BluetoothPermissions else BluetoothPermissions.take(1)
        return needed.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    /** What stops Bluetooth from working right now, if anything. */
    private fun problem(): WearableProblem? = when {
        adapter == null || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) -> WearableProblem.NoBluetooth
        !allowed() -> WearableProblem.NotAllowed
        adapter?.isEnabled != true -> WearableProblem.BluetoothOff
        Build.VERSION.SDK_INT < 31 && context.getSystemService(LocationManager::class.java)?.let(LocationManagerCompat::isLocationEnabled) == false -> WearableProblem.LocationOff
        else -> null
    }

    /** The permission can be taken away while the app is open. */
    private fun guarded(onFail: WearableProblem, block: () -> Unit) {
        try {
            block()
        } catch (_: SecurityException) {
            stop(WearableProblem.NotAllowed)
        } catch (_: RuntimeException) {
            stop(onFail)
        }
    }

    private fun stop(problem: WearableProblem?) {
        close()
        state.value = WearableState.None(problem)
    }

    private fun close() {
        timer?.cancel()
        stale?.cancel()
        search?.let { s -> runCatching { adapter?.bluetoothLeScanner?.stopScan(s) } }
        search = null
        gatt?.let { g -> runCatching { g.disconnect(); g.close() } }
        gatt = null
        heartRate.value = null
    }

    override fun scan() {
        quiet = false
        close()
        problem()?.let { return stop(it) }
        state.value = WearableState.Scanning()
        guarded(WearableProblem.CouldNotSearch) {
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val mine = this
                    scope.launch { if (search === mine) found(result) }
                }
                override fun onScanFailed(errorCode: Int) {
                    val mine = this
                    scope.launch { if (search === mine) stop(WearableProblem.CouldNotSearch) }
                }
            }
            search = callback
            known().takeIf { it.isNotEmpty() }?.let { state.value = WearableState.Scanning(it) }
            val scanner = checkNotNull(adapter?.bluetoothLeScanner)
            // No filter: most bands only say what they are once connected, so every named device nearby is listed.
            scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback)
        }
        if (search == null) return
        timer = scope.launch {
            delay(SEARCH_MS)
            val seen = (state.value as? WearableState.Scanning)?.devices.orEmpty()
            close()
            state.value = WearableState.Found(seen)
        }
    }

    /**
     * Watches and bands already paired with the phone, or connected to it through their own app. Those often stop
     * announcing themselves, so a search would not hear them.
     */
    private fun known(): List<Wearable> {
        val manager = context.getSystemService(BluetoothManager::class.java) ?: return emptyList()
        val connected = runCatching { manager.getConnectedDevices(BluetoothProfile.GATT) }.getOrNull().orEmpty()
        val bonded = runCatching { adapter?.bondedDevices }.getOrNull().orEmpty()
            .filter { runCatching { it.type }.getOrNull() in setOf(BluetoothDevice.DEVICE_TYPE_LE, BluetoothDevice.DEVICE_TYPE_DUAL) }
        return (connected + bonded).distinctBy { it.address }.mapNotNull { d ->
            val name = runCatching { d.name }.getOrNull()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val major = runCatching { d.bluetoothClass?.majorDeviceClass }.getOrNull()
            val kind = HeartRate.classify(name, major = major) ?: return@mapNotNull null
            Wearable(d.address, name, kind, live = false, paired = true)
        }
    }

    private fun found(result: ScanResult) {
        val now = state.value as? WearableState.Scanning ?: return
        val live = result.scanRecord?.serviceUuids?.any { it.uuid == HeartRateService } == true
        val name = result.scanRecord?.deviceName?.takeIf(String::isNotBlank) ?: runCatching { result.device.name }.getOrNull()?.takeIf(String::isNotBlank)
        val old = now.devices.find { it.id == result.device.address }
        if (old != null && (name == null || name == old.name) && (!live || old.live) && old.signal != null) return
        val known = name ?: old?.name
        // Only watches, bands and heart rate straps. Earbuds, phones, laptops and nameless gadgets are left out.
        val kind = HeartRate.classify(known, appearance(result), live = live || old?.live == true) ?: return
        val device = Wearable(
            result.device.address, known ?: "Heart rate device", kind,
            live = live || old?.live == true, paired = old?.paired == true, signal = result.rssi,
        )
        state.value = WearableState.Scanning(if (old == null) now.devices + device else now.devices.map { if (it.id == device.id) device else it })
    }

    /** The appearance a device announces (advertising type 0x19), if it does. */
    private fun appearance(result: ScanResult): Int? {
        val bytes = result.scanRecord?.bytes ?: return null
        var i = 0
        while (i < bytes.size) {
            val length = bytes[i].toInt() and 0xFF
            if (length == 0 || i + length >= bytes.size) return null
            if ((bytes[i + 1].toInt() and 0xFF) == 0x19 && length >= 3) return (bytes[i + 2].toInt() and 0xFF) or ((bytes[i + 3].toInt() and 0xFF) shl 8)
            i += length + 1
        }
        return null
    }

    override fun resume() {
        val device = last.value ?: return
        if (state.value !is WearableState.None || problem() != null) return
        quiet = true
        open(device, again = true)
    }

    override fun connect(device: Wearable) {
        quiet = false
        close()
        problem()?.let { return stop(it) }
        open(device, again = false)
    }

    private fun open(device: Wearable, again: Boolean) {
        state.value = WearableState.Connecting(device, again)
        guarded(WearableProblem.CouldNotConnect) {
            val remote = checkNotNull(adapter).getRemoteDevice(device.id)
            // With autoConnect, Android waits for the device to come back instead of giving up.
            gatt = checkNotNull(remote.connectGatt(context, again, Listener(device), BluetoothDevice.TRANSPORT_LE))
        }
        if (gatt == null) return
        timer?.cancel()
        timer = scope.launch {
            delay(if (again) RETURN_MS else CONNECT_MS)
            stop(if (quiet) null else WearableProblem.CouldNotConnect)
        }
    }

    override fun disconnect() {
        quiet = false
        stop(null)
    }

    override fun forget() {
        stop(null)
        last.value = null
        prefs.edit { clear() }
    }

    private fun ready(device: Wearable) {
        timer?.cancel()
        quiet = false
        state.value = WearableState.Connected(device)
        last.value = device.copy(battery = null)
        prefs.edit { putString("id", device.id); putString("name", device.name); putString("kind", device.kind.name) }
    }

    private fun reading(bytes: ByteArray) {
        val bpm = HeartRate.read(bytes)
        heartRate.value = bpm?.let { Beat(it, SystemClock.elapsedRealtime()) }
        stale?.cancel()
        if (bpm != null) stale = scope.launch { delay(STALE_MS); heartRate.value = null }
    }

    private inner class Listener(private val device: Wearable) : BluetoothGattCallback() {
        /** Runs [block] on the main thread, unless this connection was closed in the meantime. */
        private fun hand(from: BluetoothGatt, block: () -> Unit) {
            scope.launch { if (gatt === from) guarded(WearableProblem.CouldNotConnect, block) }
        }

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) = hand(g) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                check(g.discoverServices())
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val wasOn = state.value.let { it is WearableState.Connected || it is WearableState.Connecting && it.again }
                close()
                val problem = problem()
                if (wasOn && problem == null) open(device, again = true) else stop(problem ?: WearableProblem.CouldNotConnect)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = hand(g) {
            val reading = g.getService(HeartRateService)?.getCharacteristic(HeartRateReading)
            val switch = reading?.getDescriptor(SendUpdates)
            if (reading == null || switch == null) {
                stop(WearableProblem.NoHeartRate)
            } else {
                check(g.setCharacteristicNotification(reading, true))
                val on = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                if (Build.VERSION.SDK_INT >= 33) {
                    check(g.writeDescriptor(switch, on) == 0)
                } else {
                    @Suppress("DEPRECATION")
                    check(switch.setValue(on) && g.writeDescriptor(switch))
                }
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) = hand(g) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                stop(WearableProblem.CouldNotConnect)
            } else {
                ready(device)
                // One request at a time, so the battery is asked for last.
                g.getService(BatteryService)?.getCharacteristic(BatteryLevel)?.let(g::readCharacteristic)
            }
        }

        private fun battery(g: BluetoothGatt, id: UUID, value: ByteArray, status: Int) = hand(g) {
            val now = state.value
            val level = value.firstOrNull()?.toInt()?.takeIf { it in 0..100 }
            if (id == BatteryLevel && status == BluetoothGatt.GATT_SUCCESS && level != null && now is WearableState.Connected) {
                state.value = WearableState.Connected(now.device.copy(battery = level))
            }
        }

        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) = battery(g, c.uuid, value, status)

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            if (c.uuid == HeartRateReading) hand(g) { reading(value) }
        }

        // Android 12 and older call these two instead.
        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT < 33) battery(g, c.uuid, c.value?.copyOf() ?: ByteArray(0), status)
        }

        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33 && c.uuid == HeartRateReading) c.value?.copyOf()?.let { v -> hand(g) { reading(v) } }
        }
    }
}
