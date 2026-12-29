package com.shyam.autotypex1.bluetooth

import android.content.Context
import com.shyam.autotypex1.core.validation.InputValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [SharedPreferences]-backed implementation of [RecentDeviceRepository].
 */
class SharedPrefsRecentDeviceRepository(
    context: Context
) : RecentDeviceRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _recentDevices = MutableStateFlow(loadEntries())
    override val recentDevices: StateFlow<List<RecentDeviceEntry>> = _recentDevices.asStateFlow()

    override fun recordConnected(device: BluetoothDeviceInfo, timestampMillis: Long) {
        val safeName = InputValidation.sanitizeDeviceName(device.name)
        val updated = (_recentDevices.value.filterNot { it.address == device.address } +
            RecentDeviceEntry(
                address = device.address,
                name = safeName,
                deviceType = device.deviceType,
                connectedAtMillis = timestampMillis
            ))
            .sortedByDescending { it.connectedAtMillis }
        saveEntries(updated)
        _recentDevices.value = updated
    }

    override fun remove(address: String) {
        val updated = _recentDevices.value.filterNot { it.address == address }
        saveEntries(updated)
        _recentDevices.value = updated
    }

    override fun pruneUnpaired(pairedAddresses: Set<String>) {
        val updated = _recentDevices.value.filter { it.address in pairedAddresses }
        if (updated.size != _recentDevices.value.size) {
            saveEntries(updated)
            _recentDevices.value = updated
        }
    }

    private fun loadEntries(): List<RecentDeviceEntry> {
        val raw = prefs.getString(KEY_RECENT_DEVICES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull { line -> parseLine(line) }
            .sortedByDescending { it.connectedAtMillis }
            .toList()
    }

    private fun parseLine(line: String): RecentDeviceEntry? {
        val tabParts = line.split(FIELD_SEPARATOR)
        if (tabParts.size == 4) {
            val address = tabParts[0].trim()
            val name = InputValidation.sanitizeDeviceName(tabParts[1])
            val type = DeviceType.entries.firstOrNull { it.name == tabParts[2].trim() } ?: DeviceType.UNKNOWN
            val timestamp = tabParts[3].trim().toLongOrNull() ?: return null
            if (address.isEmpty()) return null
            return RecentDeviceEntry(address, name, type, timestamp)
        }
        // Backward compatibility for legacy address|timestamp lines.
        val legacyParts = line.split("|")
        if (legacyParts.size == 2) {
            val address = legacyParts[0].trim()
            val timestamp = legacyParts[1].trim().toLongOrNull() ?: return null
            if (address.isEmpty()) return null
            return RecentDeviceEntry(address, InputValidation.UNKNOWN_DEVICE_NAME, DeviceType.UNKNOWN, timestamp)
        }
        return null
    }

    private fun saveEntries(entries: List<RecentDeviceEntry>) {
        val serialized = entries.joinToString(LINE_SEPARATOR) {
            val cleanName = InputValidation.sanitizeDeviceName(it.name)
            "${it.address}$FIELD_SEPARATOR$cleanName$FIELD_SEPARATOR${it.deviceType.name}$FIELD_SEPARATOR${it.connectedAtMillis}"
        }
        prefs.edit().putString(KEY_RECENT_DEVICES, serialized).apply()
    }

    private companion object {
        const val PREFS_NAME = "autotype_recent_devices_prefs"
        const val KEY_RECENT_DEVICES = "recent_devices"
        const val FIELD_SEPARATOR = "\t"
        const val LINE_SEPARATOR = "\n"
    }
}
