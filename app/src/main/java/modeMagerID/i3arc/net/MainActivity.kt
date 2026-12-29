package modeMagerID.i3arc.net

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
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

@Composable
fun MainApp(vm: MainViewModel) {
    val c = ModeTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = tab != 0) {
        tab = 0
    }

    Scaffold(
        containerColor = c.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (tab == 0) {
                        BrandGlyph(color = c.accent, modifier = Modifier.size(24.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { tab = 0 }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali",
                                tint = c.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (tab == 0) "ModeMager" else "Pengaturan",
                        color = c.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (tab == 0) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { tab = 1 }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Pengaturan",
                                tint = c.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = tab,
            animationSpec = tween(140),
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
private fun BrandGlyph(color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.22f, h * 0.12f),
            size = Size(w * 0.56f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
            style = stroke
        )
        drawLine(
            color = color,
            start = Offset(w * 0.38f, h * 0.04f),
            end = Offset(w * 0.62f, h * 0.04f),
            strokeWidth = w * 0.11f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.38f, h * 0.96f),
            end = Offset(w * 0.62f, h * 0.96f),
            strokeWidth = w * 0.11f,
            cap = StrokeCap.Round
        )
    }
}



