package com.benegedeniz.budsdynamiceq.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.benegedeniz.budsdynamiceq.util.PermissionManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == "android.intent.action.QUICKBOOT_POWERON") {
            val prefs = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
            val startOnBoot = prefs.getBoolean("start_on_boot", false)
            val hasSavedDevice = prefs.getString("saved_mac_address", null) != null

            // BLUETOOTH_CONNECT only, and never let a refused background
            // FGS start crash the receiver.
            if (startOnBoot && hasSavedDevice &&
                PermissionManager.hasBluetoothConnectPermission(context)
            ) {
                if (!PermissionManager.startBudsService(context)) {
                    Log.w(TAG, "Boot FGS start refused; will retry on ACL connect / app open.")
                }
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
