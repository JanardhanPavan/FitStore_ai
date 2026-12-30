package com.fitstore.app

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.pm.PackageManager
import android.os.Looper
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.testing.AggregationResult
import androidx.health.connect.client.testing.FakeHealthConnectClient
import androidx.health.connect.client.testing.stubs.stub
import androidx.health.connect.client.testing.FakePermissionController
import androidx.test.core.app.ApplicationProvider
import com.fitstore.app.core.data.BluetoothWearableRepository
import com.fitstore.app.core.data.HealthReader
import com.fitstore.app.core.data.HeartRateReading
import com.fitstore.app.core.data.HeartRateService
import com.fitstore.app.core.domain.HeartRate
import com.fitstore.app.core.model.DeviceKind
import com.fitstore.app.core.model.HealthData
import com.fitstore.app.core.model.WearableProblem
import com.fitstore.app.core.model.WearableState
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBluetoothGatt
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [30, 36])
class WatchTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val adapter: BluetoothAdapter get() = app.getSystemService(BluetoothManager::class.java).adapter

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test
    fun `heart rate messages are read as the standard says`() {
        assertEquals(72, HeartRate.read(bytes(0x00, 72)))
        assertEquals(180, HeartRate.read(bytes(0x00, 180)))
        assertEquals(200, HeartRate.read(bytes(0x01, 200, 0)))
        // Contact is known: worn, then not worn. More data after the number does not matter.
        assertEquals(65, HeartRate.read(bytes(0x16, 65, 0x20, 0x03)))
        assertNull(HeartRate.read(bytes(0x04, 65)))
        assertNull(HeartRate.read(bytes(0x00, 0)))
        assertNull(HeartRate.read(bytes(0x01, 72)))
        assertNull(HeartRate.read(bytes()))
    }

    @Test
    fun `device kinds go by name`() {
        assertEquals(DeviceKind.Watch, HeartRate.kindOf("Forerunner 265"))
        assertEquals(DeviceKind.Band, HeartRate.kindOf("HUAWEI Band 9"))
        assertEquals(DeviceKind.Strap, HeartRate.kindOf("Polar H10 A1B2"))
        assertEquals(DeviceKind.Other, HeartRate.kindOf("XR-22"))
        assertEquals(DeviceKind.Watch, HeartRate.kindOf("boAt Wave Call"))
        assertEquals(DeviceKind.Watch, HeartRate.kindOf("Noise ColorFit Pro 5"))
        assertEquals(DeviceKind.Band, HeartRate.kindOf("Xiaomi Smart Band 9"))
        assertEquals(DeviceKind.Other, HeartRate.kindOf("boAt Airdopes 141"))
        assertEquals(DeviceKind.Other, HeartRate.kindOf("OnePlus Buds 3"))
    }

    @Test
    fun `only watches, bands and straps are listed`() {
        assertEquals(DeviceKind.Watch, HeartRate.classify("Noise ColorFit Pro 5"))
        assertEquals(DeviceKind.Band, HeartRate.classify("Xiaomi Smart Band 9"))
        assertEquals(null, HeartRate.classify("boAt Airdopes 141"))
        assertEquals(null, HeartRate.classify("Galaxy S24", major = 0x200))
        assertEquals(null, HeartRate.classify(null))
        assertEquals(null, HeartRate.classify("[TV] Samsung"))
        // A phone that calls itself a watch in its announcement still counts by what it announces.
        assertEquals(null, HeartRate.classify("Pixel Watch helper", appearance = 0x0040))
        assertEquals(DeviceKind.Watch, HeartRate.classify("GW5", appearance = 0x00C1))
        assertEquals(DeviceKind.Watch, HeartRate.classify("XR-22", major = 0x700))
        assertEquals(DeviceKind.Strap, HeartRate.classify(null, live = true))
    }

    private fun allow() {
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE, true)
        shadowOf(adapter).setEnabled(true)
        shadowOf(adapter).setState(BluetoothAdapter.STATE_ON)
        shadowOf(app.getSystemService(android.location.LocationManager::class.java)).setLocationEnabled(true)
    }

    private fun repo() = BluetoothWearableRepository(app, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
    private fun settle(ms: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test
    fun `it says what stands in the way`() {
        val repo = repo()
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE, true)
        repo.scan()
        assertEquals(WearableState.None(WearableProblem.NotAllowed), repo.state.value)
        allow()
        shadowOf(adapter).setEnabled(false)
        shadowOf(adapter).setState(BluetoothAdapter.STATE_OFF)
        repo.scan()
        assertEquals(WearableState.None(WearableProblem.BluetoothOff), repo.state.value)
    }

    @Test
    fun `it finds a watch, reads its heart rate and comes back after losing it`() {
        allow()
        val repo = repo()
        repo.scan()
        assertEquals(WearableState.Scanning(), repo.state.value)
        val callback = shadowOf(adapter.bluetoothLeScanner).scanCallbacks.first()
        val remote = adapter.getRemoteDevice("00:11:22:33:AA:BB")
        shadowOf(remote).setName("Forerunner 265")
        callback.onScanResult(1, result(remote))
        callback.onScanResult(1, result(remote))
        settle()
        assertEquals(listOf("Forerunner 265"), (repo.state.value as WearableState.Scanning).devices.map { it.name })
        settle(15_500)
        val found = repo.state.value as WearableState.Found
        assertEquals(1, found.devices.size)

        repo.connect(found.devices.single())
        settle()
        val gatt = shadowOf(remote).bluetoothGatts.last()
        val reading = BluetoothGattCharacteristic(HeartRateReading, BluetoothGattCharacteristic.PROPERTY_NOTIFY, 0)
        reading.addDescriptor(BluetoothGattDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"), BluetoothGattDescriptor.PERMISSION_WRITE))
        val shadow = Shadow.extract<ShadowBluetoothGatt>(gatt)
        shadow.addDiscoverableService(BluetoothGattService(HeartRateService, BluetoothGattService.SERVICE_TYPE_PRIMARY).apply { addCharacteristic(reading) })
        shadow.allowCharacteristicNotification(reading)
        val answers = shadow.gattCallback
        answers.onConnectionStateChange(gatt, 0, BluetoothProfile.STATE_CONNECTED)
        settle()
        assertTrue("${repo.state.value}", repo.state.value is WearableState.Connected)
        assertEquals("Forerunner 265", repo.last.value?.name)

        @Suppress("DEPRECATION")
        fun send(bpm: Int) {
            if (android.os.Build.VERSION.SDK_INT >= 33) answers.onCharacteristicChanged(gatt, reading, bytes(0, bpm))
            else { reading.value = bytes(0, bpm); answers.onCharacteristicChanged(gatt, reading) }
            settle()
        }
        send(88)
        assertEquals(88, repo.heartRate.value?.bpm)
        // A number that is no longer true goes away.
        settle(11_000)
        assertNull(repo.heartRate.value)

        send(90)
        answers.onConnectionStateChange(gatt, 8, BluetoothProfile.STATE_DISCONNECTED)
        settle()
        assertNull(repo.heartRate.value)
        assertEquals(true, (repo.state.value as WearableState.Connecting).again)
        // Late news from the old connection changes nothing.
        send(99)
        assertNull(repo.heartRate.value)
        settle(181_000)
        assertEquals(WearableState.None(WearableProblem.CouldNotConnect), repo.state.value)
        // The next start of the app still knows the device.
        assertEquals("Forerunner 265", repo().last.value?.name)
        repo.forget()
        assertNull(repo().last.value)
    }

    @Suppress("DEPRECATION")
    private fun result(remote: android.bluetooth.BluetoothDevice) = ScanResult(remote, null, -50, 0L)

    @Test
    fun `health connect data becomes today`() = runTest {
        val now = Instant.parse("2027-03-31T15:00:00Z")
        val client = FakeHealthConnectClient(permissionController = FakePermissionController(grantAll = true))
        // No totals recorded yet.
        client.overrides.aggregate = stub(AggregationResult())
        fun at(hoursAgo: Long) = now - Duration.ofHours(hoursAgo)
        client.insertRecords(
            listOf(
                HeartRateRecord(at(3), ZoneOffset.UTC, at(2), ZoneOffset.UTC, listOf(HeartRateRecord.Sample(at(3), 90), HeartRateRecord.Sample(at(2) - Duration.ofMinutes(1), 71)), Metadata.manualEntry()),
                ExerciseSessionRecord(startTime = at(30), startZoneOffset = ZoneOffset.UTC, endTime = at(30) + Duration.ofMinutes(41), endZoneOffset = ZoneOffset.UTC, metadata = Metadata.manualEntry(), exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING),
            ),
        )
        val reader = HealthReader(client, ZoneOffset.UTC)
        assertEquals(HealthData.entries.toSet(), reader.allowed())
        val day = reader.day(now, reader.allowed())
        assertEquals(71, day.latestHeartRate)
        assertEquals("Run", day.workouts.single().name)
        assertEquals(41, day.workouts.single().minutes)
        // The rest was not recorded, so it stays unknown and is not shown as zero.
        assertNull(day.restingHeartRate)
        assertTrue(reader.day(now, emptySet()).isEmpty)
        // Steps are shared but none are recorded yet today, so the day starts at zero.
        assertEquals(0, day.steps)
    }
}
