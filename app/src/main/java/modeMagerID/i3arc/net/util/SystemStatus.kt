package modeMagerID.i3arc.net.util

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import modeMagerID.i3arc.net.accessibility.ModeMagerAccessibilityService
import modeMagerID.i3arc.net.data.AppRepository

const val INDRIVE_PACKAGE_NAME = "sinet.startup.inDriver"
const val WRITE_SECURE_SETTINGS_PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"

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

// ---------------------------------------------------------------------------------------------
// Anti-mati: pemulihan Accessibility Service
// ---------------------------------------------------------------------------------------------

fun isMiui(): Boolean {
    val m = Build.MANUFACTURER.lowercase()
    return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")
}

fun hasSecureSettingsPermission(context: Context): Boolean =
    context.checkSelfPermission(WRITE_SECURE_SETTINGS_PERMISSION) == PackageManager.PERMISSION_GRANTED

fun adbGrantCommand(context: Context): String =
    "adb shell pm grant " + context.packageName + " " + WRITE_SECURE_SETTINGS_PERMISSION

/**
 * Android MENONAKTIFKAN Accessibility Service otomatis ketika aplikasi di-force-stop
 * (di MIUI: swipe aplikasi dari Recent Apps / "Clear all"). Aplikasi biasa tidak bisa
 * mencegahnya. Jika izin WRITE_SECURE_SETTINGS sudah di-grant sekali lewat adb, fungsi ini
 * menyalakan kembali service tanpa perlu ke Pengaturan / install ulang.
 *
 * @param restartIfZombie true = jika service tercatat aktif tapi tidak terhubung, matikan lalu
 *        nyalakan lagi.
 * @return true jika service sudah/berhasil diaktifkan lewat jalur ini.
 */
fun healAccessibility(context: Context, restartIfZombie: Boolean): Boolean {
    if (!hasSecureSettingsPermission(context)) return false
    return try {
        val cr = context.contentResolver
        val me = ComponentName(context, ModeMagerAccessibilityService::class.java).flattenToString()
        val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val list = current.split(':').filter { it.isNotEmpty() }
        val enabled = list.contains(me)

        if (enabled && AppRepository.serviceConnected) return true

        if (enabled) {
            if (!restartIfZombie) return true
            val without = list.filter { it != me }.joinToString(":")
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, without)
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, current)
                    Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                } catch (e: Exception) {
                    // abaikan
                }
            }, 500)
        } else {
            val updated = (list + me).joinToString(":")
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        }
        true
    } catch (e: Exception) {
        false
    }
}

private fun tryStart(context: Context, intent: Intent): Boolean {
    return try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }
}

fun openAppDetails(context: Context): Boolean = tryStart(
    context,
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
)

/** MIUI: Keamanan > Izin > Autostart. */
fun openMiuiAutostart(context: Context): Boolean {
    val i = Intent().setComponent(
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
    )
    return tryStart(context, i) || openAppDetails(context)
}

/** MIUI: Hemat baterai > pilih "Tanpa batasan" untuk aplikasi ini. */
fun openMiuiBatteryConfig(context: Context): Boolean {
    val i = Intent().setComponent(
        ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
    )
        .putExtra("package_name", context.packageName)
        .putExtra("package_label", "ModeMager")
    return tryStart(context, i) || openAppDetails(context)
}

/** MIUI: izin khusus aplikasi (Tampilkan pop-up saat di latar belakang, dll). */
fun openMiuiPermissionEditor(context: Context): Boolean {
    val i = Intent("miui.intent.action.APP_PERM_EDITOR")
        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
        .putExtra("extra_pkgname", context.packageName)
    return tryStart(context, i) || openAppDetails(context)
}
