package com.benegedeniz.budsdynamiceq.service

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.util.PermissionManager

class BluetoothConnectReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        val prefs = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
        val savedMacAddress = prefs.getString("saved_mac_address", null)
        if (device == null || savedMacAddress == null || device.address != savedMacAddress) return

        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val autoConnect = prefs.getBoolean("auto_connect", true)
                if (!autoConnect) return
                // BLUETOOTH_CONNECT only: SCAN / notification-listener access
                // are unrelated to connecting and must not gate this.
                if (!PermissionManager.hasBluetoothConnectPermission(context)) {
                    Log.w(TAG, "ACL connected but BLUETOOTH_CONNECT not granted; skipping.")
                    return
                }
                // Android 12+ may refuse a background FGS start here
                // (ForegroundServiceStartNotAllowedException). startBudsService
                // catches it; the next app-open / ACL event retries instead
                // of the receiver crashing.
                PermissionManager.startBudsService(
                    context,
                    action = "com.benegedeniz.budsdynamiceq.AUTO_CONNECT"
                )
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                // Stop the reconnect loop hammering RFCOMM while the buds are
                // in their case, but leave the service alive for the next
                // ACL_CONNECTED. No self-stop.
                ServiceLocator.provideBudsController(context).onAclDisconnected()
            }
        }
    }

    companion object {
        private const val TAG = "BluetoothConnectReceiver"
    }
}
