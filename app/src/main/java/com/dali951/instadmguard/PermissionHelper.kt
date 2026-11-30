package com.dali951.instadmguard

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.ContextCompat

data class SystemPermissionsStatus(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val canInstallUnknownApps: Boolean = false,
    val instagramInstalled: Boolean = false
)

object PermissionHelper {

    fun queryStatus(context: Context): SystemPermissionsStatus {
        return SystemPermissionsStatus(
            accessibilityEnabled = isAccessibilityServiceEnabled(context),
            overlayGranted = Settings.canDrawOverlays(context),
            batteryUnrestricted = isIgnoringBatteryOptimizations(context),
            notificationsGranted = hasNotificationPermission(context),
            canInstallUnknownApps = canInstallPackages(context),
            instagramInstalled = isInstagramInstalled(context)
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (InstagramGuardService.isServiceConnectedLive) return true

        val expectedComponent = ComponentName(context, InstagramGuardService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentStr = splitter.next()
            val enabledComponent = ComponentName.unflattenFromString(componentStr)
            if (enabledComponent != null && enabledComponent == expectedComponent) {
                return true
            }
        }
        return false
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun isInstagramInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(InstagramGuardService.INSTAGRAM_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppDetailsSettings(context: Context) {
        launchSafe(
            context,
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        )
    }

    fun openAccessibilitySettings(context: Context) {
        launchSafe(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openOverlayPermissionSettings(context: Context) {
        launchSafe(
            context,
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        )
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val directIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(directIntent)
        } catch (_: Exception) {
            launchSafe(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            launchSafe(
                context,
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    fun openInstagramNotificationSettings(context: Context) {
        if (!isInstagramInstalled(context)) {
            Toast.makeText(
                context,
                "Install the official Instagram app first to configure its notification channels.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val notifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, InstagramGuardService.INSTAGRAM_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(notifIntent)
        } catch (_: Exception) {
            launchSafe(
                context,
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${InstagramGuardService.INSTAGRAM_PACKAGE}")
                )
            )
        }
    }

    fun launchInstagram(context: Context) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(InstagramGuardService.INSTAGRAM_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(launchIntent)
            } catch (_: Exception) {
                Toast.makeText(context, "Unable to launch Instagram.", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(
                context,
                "Official Instagram app (com.instagram.android) is not installed.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun launchSafe(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open system settings screen.", Toast.LENGTH_SHORT).show()
        }
    }
}
