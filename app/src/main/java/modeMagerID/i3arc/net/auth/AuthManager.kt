package modeMagerID.i3arc.net.auth

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.service.FloatingPanel
import org.json.JSONObject

data class AuthSession(
    val user: String,
    val password: String,
    val role: String,
    val mode: String,
    val expireDate: String,
    val allowDebug: Boolean,
    val verifiedAt: Long
) {
    val isLord: Boolean
        get() = allowDebug || role.equals("Lord", ignoreCase = true)

    val isTrial: Boolean
        get() = role.equals("Trial", ignoreCase = true) || mode.equals("trial", ignoreCase = true)
}

data class AuthResult(
    val ok: Boolean,
    val message: String = "",
    val status: String = ""
)

object AuthManager {
    private const val PREF_FILE = "modemager_auth_session"
    private const val APPS_SCRIPT_URL = "https://script.google.com/macros/s/AKfycbyc5lfTjkFqCpjRB70Wq_4ack9Nq6ZyBqP3pa-JRB7sEs-JKQ9nzBYaIpqwNox97XAA/exec"
    private const val APP_CLIENT_TOKEN = "MMID_CLIENT_2026_V1"

    var session by mutableStateOf<AuthSession?>(null)
        private set

    var isCheckingSession by mutableStateOf(false)
        private set

    var sessionWarning by mutableStateOf<String?>(null)
        private set

    private var appContext: Context? = null
    private var lastBgCheckAt = 0L

    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val loaded = loadSavedSession(app)
        if (loaded != null && isLocallyExpired(loaded.expireDate)) {
            logout(app, reason = "Masa aktif akun sudah habis. Silakan login ulang.")
            return
        }
        session = loaded
        enforceRoleRestrictions()
    }

    val isAuthorized: Boolean
        get() = session != null

    val isLord: Boolean
        get() = session?.isLord == true

    fun parseExpiryMillis(expireDate: String): Long? {
        val clean = expireDate.trim()
        if (clean.isEmpty() || clean.equals("LIFETIME", ignoreCase = true) || clean.equals("UNLIMITED", ignoreCase = true)) {
            return null
        }

        clean.toLongOrNull()?.let { num ->
            return if (num < 10_000_000_000L) num * 1000L else num
        }

        try {
            return Instant.parse(clean).toEpochMilli()
        } catch (_: Exception) {
        }
        try {
            return OffsetDateTime.parse(clean).toInstant().toEpochMilli()
        } catch (_: Exception) {
        }

        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm",
            "dd-MM-yyyy HH:mm:ss",
            "dd-MM-yyyy HH:mm",
            "yyyy-MM-dd",
            "dd/MM/yyyy",
            "dd-MM-yyyy"
        )
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US).apply {
                    timeZone = tz
                    isLenient = false
                }
                val parsed = sdf.parse(clean) ?: continue
                return if (p == "yyyy-MM-dd" || p == "dd/MM/yyyy" || p == "dd-MM-yyyy") {
                    parsed.time + (24L * 60L * 60L * 1000L) - 1000L
                } else {
                    parsed.time
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun isLocallyExpired(expireDate: String): Boolean {
        val clean = expireDate.trim()
        if (clean.equals("EXPIRED", ignoreCase = true)) return true
        val expMs = parseExpiryMillis(clean) ?: return false
        return System.currentTimeMillis() >= expMs
    }

    fun checkLocalExpiry(context: Context): Boolean {
        val s = session ?: return true
        if (isLocallyExpired(s.expireDate)) {
            logout(context, reason = "Masa aktif akun sudah habis. Silakan login ulang.")
            return true
        }
        return false
    }

    fun formatRemainingTime(expireDate: String, nowMs: Long = System.currentTimeMillis()): String {
        val clean = expireDate.trim()
        if (clean.isEmpty() || clean.equals("LIFETIME", ignoreCase = true) || clean.equals("UNLIMITED", ignoreCase = true)) {
            return "Lifetime"
        }
        if (clean.equals("EXPIRED", ignoreCase = true)) return "Expired"
        val expMs = parseExpiryMillis(clean) ?: return clean
        val diff = expMs - nowMs
        if (diff <= 0L) return "Expired"
        val totalSeconds = diff / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val mins = (totalSeconds % 3_600L) / 60L
        val secs = totalSeconds % 60L
        return when {
            days > 0L -> "Sisa ${days}h ${hours}j"
            hours > 0L -> "Sisa ${hours}j ${mins}m"
            mins > 0L -> "Sisa ${mins}m ${secs}d"
            else -> "Sisa ${maxOf(1L, secs)}d"
        }
    }

    @SuppressLint("HardwareIds")
    fun getDeviceId(context: Context): String {
        return try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?.takeIf { it.isNotBlank() } ?: "UNKNOWN_DEVICE"
        } catch (_: Exception) {
            "UNKNOWN_DEVICE"
        }
    }

    fun getAppVersion(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.3"
        } catch (_: Exception) {
            "1.3"
        }
    }

    private fun enforceRoleRestrictions() {
        val s = session
        if (s == null || !s.isLord) {
            if (AppRepository.settings.debugMode) {
                AppRepository.updateSettings { st -> st.copy(debugMode = false) }
            }
        }
    }

    suspend fun loginMember(context: Context, user: String, password: String): AuthResult {
        val u = user.trim()
        val p = password.trim()
        if (u.isEmpty() || p.isEmpty()) {
            return AuthResult(false, "User dan Password wajib diisi.")
        }
        return authenticate(context, action = "login", mode = "normal", user = u, password = p)
    }

    suspend fun loginTrial(context: Context, trialCode: String): AuthResult {
        val code = trialCode.trim()
        if (code.isEmpty()) {
            return AuthResult(false, "Kode Trial wajib diisi.")
        }
        return authenticate(context, action = "login", mode = "trial", user = code, password = code)
    }

    suspend fun startSessionWatcher(context: Context) {
        val app = context.applicationContext
        while (session != null) {
            if (checkLocalExpiry(app)) break
            verifySavedSession(app, force = false)
            delay(1_000L)
        }
    }

    suspend fun verifySavedSession(context: Context, force: Boolean = false) {
        val current = session ?: return
        if (checkLocalExpiry(context)) return

        val now = System.currentTimeMillis()
        if (!force && now - lastBgCheckAt < 15_000L) return
        if (isCheckingSession) return

        isCheckingSession = true
        lastBgCheckAt = now
        try {
            val res = sendAuthRequest(
                context = context,
                action = "check",
                mode = current.mode,
                user = current.user,
                password = current.password
            ) ?: return

            if (!res.optBoolean("ok", false)) {
                return
            }

            val authorized = res.optBoolean("authorized", false)
            if (authorized) {
                val role = res.optString("role", current.role).ifBlank { current.role }
                val resolvedUser = res.optString("user", current.user).ifBlank { current.user }
                val expire = res.optString("expire_date", current.expireDate)
                if (isLocallyExpired(expire)) {
                    logout(context, reason = "Masa aktif akun sudah habis. Silakan login ulang.")
                    return
                }
                val allowDebug = res.optBoolean("allow_debug", role.equals("Lord", ignoreCase = true))
                val updated = current.copy(
                    user = resolvedUser,
                    role = role,
                    expireDate = expire,
                    allowDebug = allowDebug,
                    verifiedAt = System.currentTimeMillis()
                )
                saveSession(context, updated)
                sessionWarning = null
                enforceRoleRestrictions()
            } else {
                val status = res.optString("status", "")
                val msg = res.optString("message", "Sesi tidak valid atau masa aktif telah berakhir.")
                if (status.isBlank() || status.uppercase(Locale.US) in setOf(
                        "BANNED",
                        "EXPIRED",
                        "INACTIVE",
                        "NOT_FOUND",
                        "DEVICE_MISMATCH",
                        "INVALID_CREDENTIALS",
                        "UNAUTHORIZED"
                    )
                ) {
                    logout(context, reason = msg)
                }
            }
        } finally {
            isCheckingSession = false
        }
    }

    private suspend fun authenticate(
        context: Context,
        action: String,
        mode: String,
        user: String,
        password: String
    ): AuthResult {
        val json = sendAuthRequest(context, action, mode, user, password)
            ?: return AuthResult(false, "Gagal terhubung ke server. Periksa koneksi internet.")

        val ok = json.optBoolean("ok", false)
        val authorized = json.optBoolean("authorized", false)
        val status = json.optString("status", json.optString("error", "AUTH_FAILED"))
        val msg = json.optString("message", "Autentikasi gagal.")

        if (!ok || !authorized) {
            return AuthResult(false, msg, status)
        }

        val resolvedUser = json.optString("user", user).ifBlank { user }
        val role = json.optString("role", if (mode == "trial") "Trial" else "User")
        val expire = json.optString("expire_date", "")
        if (isLocallyExpired(expire)) {
            return AuthResult(false, "Masa aktif akun sudah habis.", "EXPIRED")
        }
        val allowDebug = json.optBoolean("allow_debug", role.equals("Lord", ignoreCase = true))

        val newSession = AuthSession(
            user = resolvedUser,
            password = password,
            role = role,
            mode = mode,
            expireDate = expire,
            allowDebug = allowDebug,
            verifiedAt = System.currentTimeMillis()
        )
        saveSession(context, newSession)
        sessionWarning = null
        lastBgCheckAt = System.currentTimeMillis()
        enforceRoleRestrictions()
        return AuthResult(true, msg.ifBlank { "Berhasil masuk" }, status)
    }

    fun logout(context: Context, reason: String? = null) {
        val app = context.applicationContext
        app.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit().clear().apply()
        session = null
        sessionWarning = reason
        AppRepository.updateMonitoring(false)
        if (AppRepository.settings.debugMode) {
            AppRepository.updateSettings { st -> st.copy(debugMode = false) }
        }
        FloatingPanel.hide(app)
    }

    private fun saveSession(context: Context, s: AuthSession) {
        session = s
        context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit()
            .putString("user", s.user)
            .putString("password", s.password)
            .putString("role", s.role)
            .putString("mode", s.mode)
            .putString("expireDate", s.expireDate)
            .putBoolean("allowDebug", s.allowDebug)
            .putLong("verifiedAt", s.verifiedAt)
            .apply()
    }

    private fun loadSavedSession(context: Context): AuthSession? {
        val p = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val user = p.getString("user", null)?.takeIf { it.isNotBlank() } ?: return null
        val pass = p.getString("password", null)?.takeIf { it.isNotBlank() } ?: return null
        val role = p.getString("role", "User") ?: "User"
        val mode = p.getString("mode", "normal") ?: "normal"
        val expire = p.getString("expireDate", "") ?: ""
        val allowDebug = p.getBoolean("allowDebug", role.equals("Lord", ignoreCase = true))
        val verifiedAt = p.getLong("verifiedAt", 0L)
        return AuthSession(user, pass, role, mode, expire, allowDebug, verifiedAt)
    }

    private suspend fun sendAuthRequest(
        context: Context,
        action: String,
        mode: String,
        user: String,
        password: String
    ): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("action", action)
                .put("app_token", APP_CLIENT_TOKEN)
                .put("mode", mode)
                .put("user", user)
                .put("password", password)
                .put("device_id", getDeviceId(context))
                .put("app_version", getAppVersion(context))
                .toString()

            val bodyBytes = payload.toByteArray(Charsets.UTF_8)
            var currentUrl = APPS_SCRIPT_URL
            var redirects = 0

            while (redirects < 6) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12_000
                    readTimeout = 15_000
                    instanceFollowRedirects = false
                    setRequestProperty("Cache-Control", "no-cache")
                    if (redirects == 0) {
                        requestMethod = "POST"
                        doOutput = true
                        setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                    } else {
                        requestMethod = "GET"
                    }
                }

                if (redirects == 0) {
                    conn.outputStream.use { it.write(bodyBytes) }
                }

                val code = conn.responseCode
                if (code in 301..308) {
                    val location = conn.getHeaderField("Location") ?: break
                    conn.disconnect()
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                } else if (code in 200..299) {
                    val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    conn.disconnect()
                    return@withContext JSONObject(text)
                } else {
                    conn.disconnect()
                    return@withContext null
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}
