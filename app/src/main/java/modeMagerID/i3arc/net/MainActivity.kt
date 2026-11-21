package modeMagerID.i3arc.net

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.ui.dashboard.DashboardScreen
import modeMagerID.i3arc.net.ui.history.HistoryScreen
import modeMagerID.i3arc.net.ui.settings.SettingsScreen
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
                MainApp(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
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

    Scaffold(
        containerColor = c.background,
        bottomBar = {
            NavigationBar(containerColor = c.surface) {
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = c.accent,
                            selectedTextColor = c.accent,
                            indicatorColor = c.surface2,
                            unselectedIconColor = c.textSecondary,
                            unselectedTextColor = c.textSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when (tab) {
            0 -> DashboardScreen(
                vm = vm,
                onOpenSettings = { tab = 2 },
                modifier = contentModifier
            )
            1 -> HistoryScreen(vm = vm, modifier = contentModifier)
            else -> SettingsScreen(vm = vm, modifier = contentModifier)
        }
    }
}
