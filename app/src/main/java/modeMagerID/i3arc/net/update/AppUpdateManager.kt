package modeMagerID.i3arc.net.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateUiState(
    val showDialog: Boolean = false,
    val currentVersion: Int = 1,
    val latestVersion: Int = 1,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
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

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun getInstalledVersionCode(context: Context): Int {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            PackageInfoCompat.getLongVersionCode(info).toInt()
        } catch (_: Exception) {
            1
        }
    }

    suspend fun checkForUpdate(context: Context) {
        if (_state.value.isDownloading) return

        val localVersion = getInstalledVersionCode(context)
        val remoteVersion = fetchRemoteVersion() ?: return

        if (remoteVersion > localVersion) {
            _state.value = _state.value.copy(
                showDialog = true,
                currentVersion = localVersion,
                latestVersion = remoteVersion,
                errorMessage = null
            )
        }
    }

    fun dismissDialog() {
        if (!_state.value.isDownloading) {
            _state.value = _state.value.copy(showDialog = false, errorMessage = null)
        }
    }

    suspend fun downloadAndInstall(context: Context) {
        if (_state.value.isDownloading) return

        _state.value = _state.value.copy(
            isDownloading = true,
            downloadProgress = 0f,
            errorMessage = null
        )

        val resultFile = withContext(Dispatchers.IO) {
            try {
                val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val targetApk = File(updateDir, "ModeMager-ID-update.apk")
                if (targetApk.exists()) targetApk.delete()

                val connection = openConnectionWithRedirects("$APK_URL?t=${System.currentTimeMillis()}")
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
            triggerInstall(context, resultFile)
        }
    }

    fun resumePendingInstallIfPermitted(context: Context) {
        val apk = _state.value.pendingApkFile ?: return
        if (!apk.exists()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()) {
            triggerInstall(context, apk)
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
