package com.voltix.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltix.app.service.MonitorService
import com.voltix.app.ui.VoltixViewModel
import com.voltix.app.ui.screens.HistoryScreen
import com.voltix.app.ui.screens.HomeScreen
import com.voltix.app.ui.screens.SettingsScreen
import com.voltix.app.ui.screens.ToolsScreen
import com.voltix.app.ui.theme.VoltixTheme

class MainActivity : ComponentActivity() {

    private val container get() = (application as VoltixApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container.monitor.start()
        if (container.settings.value.serviceEnabled) MonitorService.start(this)
        setContent {
            VoltixTheme {
                VoltixRoot()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.monitor.setUiVisible(true)
    }

    override fun onStop() {
        container.monitor.setUiVisible(false)
        super.onStop()
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Ana sayfa", Icons.Filled.Home),
    HISTORY("Geçmiş", Icons.Filled.DateRange),
    TOOLS("Araçlar", Icons.Filled.Build),
    SETTINGS("Ayarlar", Icons.Filled.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoltixRoot(vm: VoltixViewModel = viewModel()) {
    NotificationPermissionRequest()
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(if (tab == Tab.HOME) "Voltix" else tab.label) }) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.HOME -> HomeScreen(vm)
                Tab.HISTORY -> HistoryScreen(vm)
                Tab.TOOLS -> ToolsScreen(vm)
                Tab.SETTINGS -> SettingsScreen(vm)
            }
        }
    }
}

@Composable
private fun NotificationPermissionRequest() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
