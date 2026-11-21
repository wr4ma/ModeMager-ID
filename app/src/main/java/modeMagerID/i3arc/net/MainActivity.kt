package modeMagerID.i3arc.net

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.delay
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.ui.dashboard.DashboardScreen
import modeMagerID.i3arc.net.ui.history.HistoryScreen
import modeMagerID.i3arc.net.ui.settings.SettingsScreen
import modeMagerID.i3arc.net.ui.splash.SplashScreen
import modeMagerID.i3arc.net.ui.theme.ModeMagerTheme
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private lateinit var vm: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppRepository.init(applicationContext)
        vm = ViewModelProvider(this)[MainViewModel::class.java]
        setContent {
            ModeMagerTheme(themeMode = vm.settings.themeMode) {
                AppRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }
}

@Composable
fun AppRoot(vm: MainViewModel) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(2000)
            showSplash = false
        }
    }
    Crossfade(targetState = showSplash, animationSpec = tween(500)) { splash ->
        if (splash) {
            SplashScreen()
        } else {
            MainApp(vm)
        }
    }
}

private data class TabItem(val label: String, val icon: ImageVector)

@Composable
fun MainApp(vm: MainViewModel) {
    val c = ModeTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        TabItem("Home", Icons.Filled.Home),
        TabItem("History", Icons.AutoMirrored.Filled.List),
        TabItem("Settings", Icons.Filled.Settings)
    )

    val gradientBottom = lerp(c.background, c.accent, 0.05f)
    val backgroundBrush = Brush.verticalGradient(listOf(c.background, gradientBottom))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            NavigationBar(
                containerColor = c.glassSurface,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = c.glassBorder,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(
                            topStart = 22.dp,
                            topEnd = 22.dp
                        )
                    )
            ) {
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = c.accent,
                            selectedTextColor = c.accent,
                            indicatorColor = c.glassSurfaceAlt,
                            unselectedIconColor = c.textSecondary,
                            unselectedTextColor = c.textSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = tab,
            animationSpec = tween(250),
            modifier = Modifier.padding(innerPadding)
        ) { t ->
            when (t) {
                0 -> DashboardScreen(vm = vm)
                1 -> HistoryScreen(vm = vm)
                else -> SettingsScreen(vm = vm)
            }
        }
    }
    }
}
