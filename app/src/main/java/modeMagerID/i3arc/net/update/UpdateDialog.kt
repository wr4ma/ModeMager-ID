package modeMagerID.i3arc.net.update

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import modeMagerID.i3arc.net.ui.theme.ModeTheme

@Composable
fun AutoUpdateHandler() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by AppUpdateManager.state.collectAsState()
    val c = ModeTheme.colors

    if (uiState.showDialog) {
        AlertDialog(
            onDismissRequest = { /* Wajib update atau exit */ },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = {
                Text(
                    text = "Update Wajib (v${uiState.latestVersion})",
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Versi baru aplikasi tersedia (v${uiState.currentVersion} -> v${uiState.latestVersion}). Harap perbarui aplikasi untuk melanjutkan.",
                        color = c.textSecondary,
                        fontSize = 13.sp
                    )
                    if (uiState.isDownloading) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { uiState.downloadProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = c.accent,
                            trackColor = c.surface2
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val percent = (uiState.downloadProgress * 100).toInt()
                        Text(
                            text = "Mengunduh pembaruan... $percent%",
                            color = c.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    uiState.errorMessage?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = err,
                            color = c.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isDownloading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = c.background
                    ),
                    onClick = {
                        scope.launch {
                            AppUpdateManager.downloadAndInstall(context)
                        }
                    }
                ) {
                    Text(
                        text = if (uiState.isDownloading) "Mengunduh..." else "Update",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                if (!uiState.isDownloading) {
                    TextButton(
                        onClick = {
                            (context as? Activity)?.finishAffinity()
                        }
                    ) {
                        Text(text = "Exit", color = c.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }
}
