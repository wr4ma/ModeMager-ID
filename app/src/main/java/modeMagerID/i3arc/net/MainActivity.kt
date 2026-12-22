package modeMagerID.i3arc.net

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import modeMagerID.i3arc.net.update.AppUpdateManager
import modeMagerID.i3arc.net.update.AutoUpdateHandler
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.ui.bookkeeping.BookkeepingScreen
import modeMagerID.i3arc.net.ui.dashboard.DashboardScreen
import modeMagerID.i3arc.net.ui.settings.SettingsScreen
import modeMagerID.i3arc.net.ui.splash.SplashScreen
import modeMagerID.i3arc.net.ui.theme.ModeMagerTheme
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.util.healAccessibility
import modeMagerID.i3arc.net.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private lateinit var vm: MainViewModel
    private val healHandler = Handler(Looper.getMainLooper())

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val healTask = Runnable {
        // Jika service tercatat aktif tapi tidak terhubung (zombie) atau hilang dari daftar
        // (efek force-stop MIUI), nyalakan ulang otomatis bila izin adb sudah diberikan.
        healAccessibility(applicationContext, restartIfZombie = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppRepository.init(applicationContext)
        vm = ViewModelProvider(this)[MainViewModel::class.java]
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            ModeMagerTheme(themeMode = vm.settings.themeMode) {
                AppRoot(vm)
                AutoUpdateHandler()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
        AppUpdateManager.startBackgroundChecker(applicationContext)
        AppUpdateManager.resumePendingInstallIfPermitted(applicationContext)
        lifecycleScope.launch {
            AppUpdateManager.checkForUpdate(applicationContext, manual = false)
        }
        // Beri waktu 1,5 dtk agar sistem sempat menyambungkan service sebelum dicek.
        healHandler.removeCallbacks(healTask)
        healHandler.postDelayed(healTask, 1500)
    }

    override fun onPause() {
        healHandler.removeCallbacks(healTask)
        super.onPause()
    }
}

@Composable
fun AppRoot(vm: MainViewModel) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(900)
            showSplash = false
        }
    }
    Crossfade(targetState = showSplash, animationSpec = tween(250), label = "splash") { splash ->
        if (splash) SplashScreen() else MainApp(vm)
    }
}

private data class TabItem(val label: String, val icon: ImageVector)

@Composable
fun MainApp(vm: MainViewModel) {
    val c = ModeTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = remember {
        listOf(
            TabItem("Home", Icons.Filled.Home),
            TabItem("Pembukuan", Icons.AutoMirrored.Filled.List),
            TabItem("Pengaturan", Icons.Filled.Settings)
        )
    }

    Scaffold(
        containerColor = c.background,
        bottomBar = {
            Column(Modifier.background(c.surface)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(c.border)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    tabs.forEachIndexed { index, item ->
                        NavItem(
                            item = item,
                            selected = tab == index,
                            modifier = Modifier.weight(1f),
                            onClick = { tab = index }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = tab,
            animationSpec = tween(160),
            label = "tabs",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { t ->
            when (t) {
                0 -> DashboardScreen(vm = vm)
                1 -> BookkeepingScreen()
                else -> SettingsScreen(vm = vm)
            }
        }
    }
}

@Composable
private fun NavItem(item: TabItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ModeTheme.colors
    val bg by animateColorAsState(
        if (selected) c.accent.copy(alpha = 0.16f) else Color.Transparent, tween(180), label = "navBg"
    )
    val fg by animateColorAsState(if (selected) c.accent else c.textSecondary, tween(180), label = "navFg")
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(item.icon, contentDescription = item.label, tint = fg)
        Text(
            text = item.label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
