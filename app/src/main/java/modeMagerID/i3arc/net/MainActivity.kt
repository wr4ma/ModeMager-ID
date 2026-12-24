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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import modeMagerID.i3arc.net.auth.AuthManager
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.ui.dashboard.DashboardScreen
import modeMagerID.i3arc.net.ui.login.LoginScreen
import modeMagerID.i3arc.net.ui.settings.SettingsScreen
import modeMagerID.i3arc.net.ui.splash.SplashScreen
import modeMagerID.i3arc.net.ui.theme.ModeMagerTheme
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.update.AppUpdateManager
import modeMagerID.i3arc.net.update.AutoUpdateHandler
import modeMagerID.i3arc.net.update.ChangelogHandler
import modeMagerID.i3arc.net.util.healAccessibility
import modeMagerID.i3arc.net.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private lateinit var vm: MainViewModel
    private val healHandler = Handler(Looper.getMainLooper())

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val healTask = Runnable {
        if (AuthManager.isAuthorized) {
            healAccessibility(applicationContext, restartIfZombie = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppRepository.init(applicationContext)
        AuthManager.init(applicationContext)
        AppUpdateManager.startBackgroundChecker(applicationContext)
        vm = ViewModelProvider(this)[MainViewModel::class.java]
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            ModeMagerTheme(themeMode = vm.settings.themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppRoot(vm)
                    AutoUpdateHandler()
                }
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
        lifecycleScope.launch {
            AuthManager.verifySavedSession(applicationContext, force = false)
        }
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
    val context = LocalContext.current
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val authorized = AuthManager.isAuthorized

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(1250)
            showSplash = false
        }
    }

    LaunchedEffect(authorized) {
        if (authorized) {
            AuthManager.startSessionWatcher(context)
        }
    }

    Crossfade(
        targetState = Pair(showSplash, authorized),
        animationSpec = tween(220),
        label = "rootGate"
    ) { (splash, isAuth) ->
        when {
            splash -> SplashScreen()
            !isAuth -> LoginScreen(onSuccess = { })
            else -> {
                MainApp(vm)
                ChangelogHandler()
            }
        }
    }
}

private data class TabItem(val label: String, val icon: ImageVector)

@Composable
fun MainApp(vm: MainViewModel) {
    val c = ModeTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = remember {
        listOf(
            TabItem("HOME", Icons.Filled.Home),
            TabItem("SYS", Icons.Filled.Settings)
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
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            animationSpec = tween(110),
            label = "tabs",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { t ->
            when (t) {
                0 -> DashboardScreen(vm = vm)
                else -> SettingsScreen(vm = vm)
            }
        }
    }
}

@Composable
private fun NavItem(item: TabItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ModeTheme.colors
    val bg = if (selected) c.accent.copy(alpha = 0.14f) else Color.Transparent
    val fg = if (selected) c.accent else c.textSecondary
    val borderCol = if (selected) c.accent.copy(alpha = 0.45f) else Color.Transparent
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(6.dp))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(item.icon, contentDescription = item.label, tint = fg)
        Text(
            text = item.label,
            color = fg,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = 0.6.sp
        )
    }
}



