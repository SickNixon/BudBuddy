package com.benegedeniz.budsdynamiceq.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.benegedeniz.budsdynamiceq.service.BudsService

object PermissionManager {
    private const val TAG = "PermissionManager"

    /**
     * The only permission auto-connect actually needs. The old gate also
     * required BLUETOOTH_SCAN and notification-listener access, so losing
     * either unrelated permission silently killed auto-connect.
     */
    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Start BudsService as a foreground service, swallowing the background
     * start restrictions instead of crashing the caller.
     *
     * Since Android 12, starting an FGS from the background (e.g. an
     * ACL_CONNECTED receiver) throws ForegroundServiceStartNotAllowedException
     * unless an exemption applies. That exception is an IllegalStateException;
     * catching it (and SecurityException for the connectedDevice type) turns
     * a crash / dead auto-connect into a logged no-op that the next trigger
     * (app open, next ACL connect, boot) can retry.
     *
     * @return true if the start was accepted by the system.
     */
    fun startBudsService(context: Context, action: String? = null): Boolean {
        val serviceIntent = Intent(context, BudsService::class.java).apply {
            if (action != null) this.action = action
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
            true
        } catch (e: IllegalStateException) {
            // Includes ForegroundServiceStartNotAllowedException (API 31+).
            Log.w(TAG, "Foreground service start not allowed now: ${e.message}")
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Foreground service start denied: ${e.message}")
            false
        }
    }

    fun hasRequiredPermissions(context: Context): Boolean {
        val prefs = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
        val hasCompletedSetup = prefs.getBoolean("has_seen_app_intro", false)

        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (hasCompletedSetup) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            } else {
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
        val systemPerms = requiredPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        val notificationPerm = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        return systemPerms && notificationPerm
    }
}
