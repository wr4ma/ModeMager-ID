package modeMagerID.i3arc.net.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import modeMagerID.i3arc.net.util.healAccessibility

/**
 * Saat HP menyala / aplikasi di-update, pastikan Accessibility Service masuk daftar aktif lagi
 * (hanya bekerja jika izin WRITE_SECURE_SETTINGS sudah di-grant via adb).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        healAccessibility(context.applicationContext, restartIfZombie = false)
    }
}
