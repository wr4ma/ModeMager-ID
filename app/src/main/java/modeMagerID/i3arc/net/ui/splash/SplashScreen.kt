package modeMagerID.i3arc.net.ui.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.ui.theme.ModeTheme

@Composable
fun SplashScreen() {
    val c = ModeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "ModeMager", color = c.accent, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text(text = "inDrive Assistant", color = c.textSecondary, fontSize = 13.sp)
        }
    }
}
