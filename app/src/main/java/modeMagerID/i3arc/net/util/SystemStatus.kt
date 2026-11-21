package modeMagerID.i3arc.net.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

const val INDRIVE_PACKAGE_NAME = "sinet.startup.inDriver"

fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(':').any { it.startsWith(context.packageName + "/") }
}

fun canDrawOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:" + context.packageName)
    )
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

/**
 * Minta sistem agar tidak membatasi baterai aplikasi ini, supaya Accessibility Service
 * tidak dimatikan saat aplikasi pindah ke latar belakang. Beberapa HP (mis. Xiaomi/MIUI)
 * masih butuh izin tambahan manual (Autostart / No restrictions) di aplikasi Keamanan bawaan.
 */
@SuppressLint("BatteryLife")
fun requestIgnoreBatteryOptimizations(context: Context) {
    val intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:" + context.packageName)
    )
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

/** Membuka aplikasi inDrive. Mengembalikan false jika tidak terpasang. */
fun openInDrive(context: Context): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(INDRIVE_PACKAGE_NAME)
        ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    return true
}
