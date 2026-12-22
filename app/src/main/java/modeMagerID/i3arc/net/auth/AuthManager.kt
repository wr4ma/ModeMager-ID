package modeMagerID.i3arc.net.auth

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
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
    val verifiedAt: Long
) {
    val isLord: Boolean
        get() = role.equals("Lord", ignoreCase = true)

    val isTrial: Boolean
        get() = role.equals("Trial", ignoreCase = true) || mode.equals("trial", ignoreCase = true)
}

data class AuthResult(
    val ok: Boolean,
    val message: String = "",
    val errorCode: String = ""
)

object AuthManager {
    private const val PREF_FILE = "modemager_auth_session"
    private const val APPS_SCRIPT_URL = "https://script.google.com/macros/s/AKfycbyc5lfTjkFqCpjRB70Wq_4ack9Nq6ZyBqP3pa-JRB7sEs-JKQ9nzBYaIpqwNox97XAA/exec"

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
        session = loadSavedSession(app)
        enforceRoleRestrictions()
    }

    val isAuthorized: Boolean
        get() = session != null

    val isLord: Boolean
        get() = session?.isLord == true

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
        return authenticate(context, mode = "member", user = u, password = p)
    }

    suspend fun loginTrial(context: Context, trialCode: String): AuthResult {
        val code = trialCode.trim()
        if (code.isEmpty()) {
            return AuthResult(false, "Kode Trial wajib diisi.")
        }
        return authenticate(context, mode = "trial", user = code, password = code)
    }

    suspend fun verifySavedSession(context: Context, force: Boolean = false) {
        val current = session ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastBgCheckAt < 25_000L) return
        if (isCheckingSession) return

        isCheckingSession = true
        lastBgCheckAt = now
        try {
            val res = sendAuthRequest(
                context = context,
                mode = current.mode,
                user = current.user,
                password = current.password
            )
            if (res == null) {
                return
            }
            val ok = res.optBoolean("ok", false)
            if (ok) {
                val role = res.optString("role", current.role).ifBlank { current.role }
                val resolvedUser = res.optString("user", current.user).ifBlank { current.user }
                val expire = res.optString("expire_date", current.expireDate)
                val updated = current.copy(
                    user = resolvedUser,
                    role = role,
                    expireDate = expire,
                    verifiedAt = System.currentTimeMillis()
                )
                saveSession(context, updated)
                sessionWarning = null
                enforceRoleRestrictions()
            } else {
                val err = res.optString("error", "")
                val msg = res.optString("message", "Sesi tidak valid atau telah berakhir.")
                if (err in setOf("BANNED", "EXPIRED", "DEVICE_MISMATCH", "INVALID_CREDENTIALS", "INVALID_TRIAL")) {
                    logout(context, reason = msg)
                }
            }
        } finally {
            isCheckingSession = false
        }
    }

    private suspend fun authenticate(
        context: Context,
        mode: String,
        user: String,
        password: String
    ): AuthResult {
        val json = sendAuthRequest(context, mode, user, password)
            ?: return AuthResult(false, "Gagal terhubung ke server. Periksa koneksi internet.")

        val ok = json.optBoolean("ok", false)
        if (!ok) {
            val err = json.optString("error", "AUTH_FAILED")
            val msg = json.optString("message", "Autentikasi gagal.")
            return AuthResult(false, msg, err)
        }

        val resolvedUser = json.optString("user", user).ifBlank { user }
        val role = json.optString("role", if (mode == "trial") "Trial" else "User")
        val expire = json.optString("expire_date", "")

        val newSession = AuthSession(
            user = resolvedUser,
            password = password,
            role = role,
            mode = mode,
            expireDate = expire,
            verifiedAt = System.currentTimeMillis()
        )
        saveSession(context, newSession)
        sessionWarning = null
        lastBgCheckAt = System.currentTimeMillis()
        enforceRoleRestrictions()
        return AuthResult(true, "Berhasil masuk")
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
            .putLong("verifiedAt", s.verifiedAt)
            .apply()
    }

    private fun loadSavedSession(context: Context): AuthSession? {
        val p = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val user = p.getString("user", null)?.takeIf { it.isNotBlank() } ?: return null
        val pass = p.getString("password", null)?.takeIf { it.isNotBlank() } ?: return null
        val role = p.getString("role", "User") ?: "User"
        val mode = p.getString("mode", "member") ?: "member"
        val expire = p.getString("expireDate", "") ?: ""
        val verifiedAt = p.getLong("verifiedAt", 0L)
        return AuthSession(user, pass, role, mode, expire, verifiedAt)
    }

    private suspend fun sendAuthRequest(
        context: Context,
        mode: String,
        user: String,
        password: String
    ): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("action", "auth")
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
