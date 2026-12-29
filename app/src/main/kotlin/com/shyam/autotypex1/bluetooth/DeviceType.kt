package com.shyam.autotypex1.bluetooth

import android.bluetooth.BluetoothClass
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.shyam.autotypex1.R

/**
 * Simplified device category derived from [BluetoothClass].
 */
enum class DeviceType(
    @DrawableRes val iconRes: Int,
    @StringRes val labelRes: Int
) {
    LAPTOP(R.drawable.ic_device_laptop, R.string.device_type_laptop),
    DESKTOP(R.drawable.ic_device_desktop, R.string.device_type_desktop),
    COMPUTER(R.drawable.ic_device_desktop, R.string.device_type_computer),
    PHONE(R.drawable.ic_device_phone, R.string.device_type_phone),
    AUDIO(R.drawable.ic_device_audio, R.string.device_type_audio),
    PERIPHERAL(R.drawable.ic_device_peripheral, R.string.device_type_peripheral),
    WEARABLE(R.drawable.ic_device_wearable, R.string.device_type_wearable),
    UNKNOWN(R.drawable.ic_bluetooth, R.string.device_type_unknown);

    companion object {
        fun fromBluetoothClass(bluetoothClass: BluetoothClass?): DeviceType {
            if (bluetoothClass == null) return UNKNOWN
            return when (bluetoothClass.deviceClass) {
                BluetoothClass.Device.COMPUTER_LAPTOP -> LAPTOP
                BluetoothClass.Device.COMPUTER_DESKTOP,
                BluetoothClass.Device.COMPUTER_SERVER -> DESKTOP
                else -> when (bluetoothClass.majorDeviceClass) {
                    BluetoothClass.Device.Major.COMPUTER -> COMPUTER
                    BluetoothClass.Device.Major.PHONE -> PHONE
                    BluetoothClass.Device.Major.AUDIO_VIDEO -> AUDIO
                    BluetoothClass.Device.Major.PERIPHERAL -> PERIPHERAL
                    BluetoothClass.Device.Major.WEARABLE -> WEARABLE
                    else -> UNKNOWN
                }
            }
        }
    }
}
