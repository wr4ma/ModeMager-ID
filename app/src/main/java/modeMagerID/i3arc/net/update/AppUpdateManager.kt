package modeMagerID.i3arc.net.update

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import modeMagerID.i3arc.net.MainActivity
import modeMagerID.i3arc.net.R
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

data class UpdateUiState(
    val showDialog: Boolean = false,
    val hasUpdate: Boolean = false,
    val isChecking: Boolean = false,
    val statusText: String = "Mengecek versi...",
    val currentVersion: Int = 1,
    val latestVersion: Int = 1,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val isReinstall: Boolean = false,
    val errorMessage: String? = null,
    val pendingApkFile: File? = null
)

object AppUpdateManager {
    private const val GITHUB_USER = "wr4ma"
    private const val GITHUB_REPO = "ModeMager-ID"
    private const val BRANCH = "main"

    private const val VERSION_URL =
        "https://raw.githubusercontent.com/$GITHUB_USER/$GITHUB_REPO/$BRANCH/released/Ver.wr"
    private const val APK_URL =
        "https://raw.githubusercontent.com/$GITHUB_USER/$GITHUB_REPO/$BRANCH/released/ModeMager-ID.apk"
    private const val ARCHIVE_APK_PREFIX =
        "https://raw.githubusercontent.com/$GITHUB_USER/$GITHUB_REPO/$BRANCH/released/ModeMager-ID-v"

    private const val CHECK_INTERVAL_MS = 20_000L
    private const val UPDATE_CHANNEL_ID = "modemager_updates"
    private const val UPDATE_NOTIF_ID = 1002

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backgroundStarted = AtomicBoolean(false)
    private val checkInFlight = AtomicBoolean(false)

    private var notifiedVersion: Int? = null

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun startBackgroundChecker(context: Context) {
        val appContext = context.applicationContext
        val localVer = getInstalledVersionCode(appContext)
        if (_state.value.currentVersion == 1 && localVer > 1) {
            _state.value = _state.value.copy(
                currentVersion = localVer,
                latestVersion = maxOf(_state.value.latestVersion, localVer)
            )
        }
        if (!backgroundStarted.compareAndSet(false, true)) return

        bgScope.launch {
            while (true) {
                checkForUpdate(appContext, manual = false)
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    fun getInstalledVersionCode(context: Context): Int {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            PackageInfoCompat.getLongVersionCode(info).toInt()
        } catch (_: Exception) {
            1
        }
    }

    suspend fun checkForUpdate(context: Context, manual: Boolean = false) {
        if (_state.value.isDownloading) return

        val appContext = context.applicationContext
        val localVersion = getInstalledVersionCode(appContext)

        if (_state.value.hasUpdate && _state.value.latestVersion > localVersion && !_state.value.showDialog) {
            _state.value = _state.value.copy(
                showDialog = true,
                currentVersion = localVersion,
                statusText = "Tersedia v${_state.value.latestVersion}"
            )
        }

        if (!checkInFlight.compareAndSet(false, true)) return

        try {
            if (manual || !_state.value.hasUpdate) {
                _state.value = _state.value.copy(
                    isChecking = true,
                    currentVersion = localVersion,
                    statusText = "Mengecek versi..."
                )
            }

            val remoteVersion = fetchRemoteVersion()
            if (remoteVersion == null) {
                _state.value = _state.value.copy(
                    isChecking = false,
                    currentVersion = localVersion,
                    statusText = if (_state.value.hasUpdate) {
                        "Tersedia v${_state.value.latestVersion}"
                    } else {
                        "Gagal cek versi"
                    }
                )
                if (manual) {
                    showToast(appContext, "Gagal memeriksa pembaruan. Cek koneksi internet.")
                }
                return
            }

            if (remoteVersion > localVersion) {
                _state.value = _state.value.copy(
                    showDialog = true,
                    hasUpdate = true,
                    isChecking = false,
                    statusText = "Tersedia v$remoteVersion",
                    currentVersion = localVersion,
                    latestVersion = remoteVersion,
                    errorMessage = null
                )
                if (!manual && notifiedVersion != remoteVersion && !isAppInForeground(appContext)) {
                    notifiedVersion = remoteVersion
                    postUpdateNotification(appContext, remoteVersion)
                }
            } else {
                _state.value = _state.value.copy(
                    showDialog = false,
                    hasUpdate = false,
                    isChecking = false,
                    statusText = "Versi terbaru (v$localVersion)",
                    currentVersion = localVersion,
                    latestVersion = localVersion
                )
                if (manual) {
                    showToast(appContext, "Aplikasi sudah versi terbaru (v$localVersion)")
                }
            }
        } finally {
            checkInFlight.set(false)
        }
    }

    fun openDialog() {
        _state.value = _state.value.copy(
            showDialog = true,
            isReinstall = false,
            errorMessage = null
        )
    }

    fun openReinstallDialog(context: Context) {
        val localVer = getInstalledVersionCode(context.applicationContext)
        _state.value = _state.value.copy(
            showDialog = true,
            isReinstall = true,
            currentVersion = localVer,
            downloadProgress = 0f,
            errorMessage = null
        )
    }

    fun dismissDialog() {
        if (!_state.value.isDownloading) {
            _state.value = _state.value.copy(
                showDialog = false,
                isReinstall = false,
                errorMessage = null
            )
        }
    }

    suspend fun downloadAndInstall(context: Context) {
        if (_state.value.isDownloading) return

        val appContext = context.applicationContext
        val reinstallMode = _state.value.isReinstall
        val localVer = getInstalledVersionCode(appContext)
        _state.value = _state.value.copy(
            isDownloading = true,
            downloadProgress = 0f,
            currentVersion = localVer,
            errorMessage = null
        )

        val resultFile = withContext(Dispatchers.IO) {
            try {
                val updateDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
                val targetApk = File(updateDir, if (reinstallMode) "ModeMager-ID-reinstall.apk" else "ModeMager-ID-update.apk")
                if (targetApk.exists()) targetApk.delete()

                if (reinstallMode) {
                    val sourcePath = appContext.applicationInfo.sourceDir
                        ?: appContext.applicationInfo.publicSourceDir
                    val installedApk = if (!sourcePath.isNullOrBlank()) File(sourcePath) else null
                    if (installedApk != null && installedApk.exists() && installedApk.canRead() && installedApk.length() > 0L) {
                        val totalBytes = installedApk.length()
                        installedApk.inputStream().use { input ->
                            FileOutputStream(targetApk).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var bytesCopied = 0L
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    output.write(buffer, 0, read)
                                    bytesCopied += read
                                    val progress = (bytesCopied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    _state.value = _state.value.copy(downloadProgress = progress)
                                }
                                output.flush()
                            }
                        }
                        return@withContext targetApk
                    }
                }

                val downloadUrl = if (reinstallMode) {
                    val remoteVer = fetchRemoteVersion()
                    if (remoteVer != null && remoteVer > localVer) {
                        "${ARCHIVE_APK_PREFIX}${localVer}.apk?t=${System.currentTimeMillis()}"
                    } else {
                        "$APK_URL?t=${System.currentTimeMillis()}"
                    }
                } else {
                    "$APK_URL?t=${System.currentTimeMillis()}"
                }

                val connection = openConnectionWithRedirects(downloadUrl)
                val code = connection.responseCode
                if (code !in 200..299) {
                    connection.disconnect()
                    throw IllegalStateException("APK v$localVer tidak tersedia (HTTP $code)")
                }
                val totalBytes = connection.contentLengthLong

                connection.inputStream.use { input ->
                    FileOutputStream(targetApk).use { output ->
                        val buffer = ByteArray(8 * 1024)
                        var bytesCopied = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            bytesCopied += read
                            if (totalBytes > 0) {
                                val progress = (bytesCopied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                _state.value = _state.value.copy(downloadProgress = progress)
                            }
                        }
                        output.flush()
                    }
                }
                targetApk
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isDownloading = false,
                    errorMessage = "Gagal mengunduh update: ${e.localizedMessage ?: "Cek koneksi internet"}"
                )
                null
            }
        }

        if (resultFile != null && resultFile.exists()) {
            _state.value = _state.value.copy(
                isDownloading = false,
                downloadProgress = 1f,
                pendingApkFile = resultFile
            )
            triggerInstall(appContext, resultFile)
        }
    }

    fun resumePendingInstallIfPermitted(context: Context) {
        val apk = _state.value.pendingApkFile ?: return
        if (!apk.exists()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()) {
            triggerInstall(context.applicationContext, apk)
        }
    }

    private fun triggerInstall(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }

    private fun postUpdateNotification(context: Context, version: Int) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    "Pembaruan Aplikasi",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(channel)
            }
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                UPDATE_NOTIF_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Update ModeMager v$version tersedia")
                .setContentText("Ketuk untuk memasang versi terbaru")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(UPDATE_NOTIF_ID, notif)
        } catch (_: Exception) {
        }
    }

    private fun isAppInForeground(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val procs = am.runningAppProcesses ?: return false
        return procs.any {
            it.processName == context.packageName &&
                it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }
    }

    private suspend fun showToast(context: Context, msg: String) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun fetchRemoteVersion(): Int? = withContext(Dispatchers.IO) {
        try {
            val conn = openConnectionWithRedirects("$VERSION_URL?t=${System.currentTimeMillis()}")
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText().trim().toIntOrNull() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun openConnectionWithRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val location = conn.getHeaderField("Location") ?: break
                conn.disconnect()
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return conn
            }
        }
        return (URL(currentUrl).openConnection() as HttpURLConnection)
    }
}
