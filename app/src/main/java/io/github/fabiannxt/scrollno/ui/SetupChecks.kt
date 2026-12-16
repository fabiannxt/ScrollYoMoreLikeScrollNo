package io.github.fabiannxt.scrollno.ui

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings as AndroidSettings
import io.github.fabiannxt.scrollno.logic.SetupState
import io.github.fabiannxt.scrollno.logic.otherVariantPackage
import io.github.fabiannxt.scrollno.service.BlockerService

/** Liest den Einrichtungs-Stand vom Handy. Braucht keine Berechtigungen. */
object SetupChecks {

    fun read(context: Context): SetupState = SetupState(
        serviceEnabled = BlockerService.isEnabled(context),
        restrictedAllowed = restrictedSettingsAllowed(context),
        batteryUnrestricted = batteryUnrestricted(context),
        otherVariantActive = otherVariantActive(context),
    )

    /**
     * „Eingeschränkte Einstellungen“ (ab Android 13) – über den App-Op des Systems.
     * null, wenn es sich nicht feststellen lässt.
     */
    private fun restrictedSettingsAllowed(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return try {
            val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            when (ops.unsafeCheckOpNoThrow("android:access_restricted_settings", Process.myUid(), context.packageName)) {
                AppOpsManager.MODE_ALLOWED -> true
                AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED -> false
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun batteryUnrestricted(context: Context): Boolean = try {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName)
    } catch (_: Exception) {
        false
    }

    private fun otherVariantActive(context: Context): Boolean {
        val other = otherVariantPackage(context.packageName)
        val enabled = AndroidSettings.Secure.getString(
            context.contentResolver,
            AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.split(':').any { ComponentName.unflattenFromString(it)?.packageName == other }
    }
}
