package dev.`fun`.dot

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Build

/** What Android itself knows about the paired buds. */
@SuppressLint("MissingPermission")
object Buds {
    fun device(context: Context, name: String): BluetoothDevice? = runCatching {
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter
        adapter.bondedDevices.first { it.name == name || (Build.VERSION.SDK_INT >= 30 && it.alias == name) }
    }.getOrNull()

    /** Android has no public call for this, so it may be unavailable on some phones. */
    fun battery(context: Context, name: String): Int? = runCatching {
        val device = device(context, name) ?: return null
        BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as Int
    }.getOrNull()?.takeIf { it in 0..100 }
}
