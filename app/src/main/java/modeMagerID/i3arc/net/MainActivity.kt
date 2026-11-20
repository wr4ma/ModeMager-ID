package modeMagerID.i3arc.net

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import modeMagerID.i3arc.net.ui.theme.ModeMagerTheme
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.ui.theme.ThemeMode
import modeMagerID.i3arc.net.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = viewModel()
            ModeMagerTheme(themeMode = vm.settings.themeMode) {
                MainApp(vm)
            }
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
        PlaceholderScreen(
            title = tabs[tab].label,
            vm = vm,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Composable
private fun PlaceholderScreen(title: String, vm: MainViewModel, modifier: Modifier) {
    val c = ModeTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = c.accent,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Order contoh: ${vm.total} · lolos ${vm.passedCount} · ditolak ${vm.rejectedCount}",
            color = c.textSecondary,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(24.dp))
        Text(text = "Tema", color = c.textPrimary, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.values().forEach { mode ->
                OutlinedButton(
                    onClick = { vm.updateSettings { it.copy(themeMode = mode) } }
                ) {
                    Text(mode.name, color = c.textPrimary)
                }
            }
        }
    }
}
