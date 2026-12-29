package com.shyam.autotypex1.bluetooth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedPrefsRecentDeviceRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences(
        "autotype_recent_devices_prefs",
        Context.MODE_PRIVATE
    )

    @Before
    fun clearPreferences() {
        preferences.edit().clear().commit()
    }

    @After
    fun restorePreferences() {
        preferences.edit().clear().commit()
    }

    @Test
    fun `persists more than five saved devices`() {
        val repository = SharedPrefsRecentDeviceRepository(context)
        val devices = (1..12).map { index ->
            BluetoothDeviceInfo(
                name = "Device $index",
                address = "00:00:00:00:00:${index.toString(16).padStart(2, '0')}",
                isPaired = true,
                deviceType = DeviceType.LAPTOP
            )
        }

        devices.forEachIndexed { index, device ->
            repository.recordConnected(device, timestampMillis = index.toLong())
        }

        assertEquals(12, repository.recentDevices.value.size)
        assertEquals(
            devices.reversed().map { it.address },
            SharedPrefsRecentDeviceRepository(context).recentDevices.value.map { it.address }
        )
    }
}
