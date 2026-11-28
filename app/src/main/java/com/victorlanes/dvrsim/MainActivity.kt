package com.victorlanes.dvrsim

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.victorlanes.dvrsim.ui.cameras.CamerasScreen
import com.victorlanes.dvrsim.ui.cameras.CamerasViewModel
import com.victorlanes.dvrsim.ui.live.LiveScreen
import com.victorlanes.dvrsim.ui.network.NetworkScreen
import com.victorlanes.dvrsim.ui.network.NetworkViewModel
import com.victorlanes.dvrsim.ui.storage.StorageScreen
import com.victorlanes.dvrsim.ui.storage.StorageViewModel
import com.victorlanes.dvrsim.ui.theme.Accent
import com.victorlanes.dvrsim.ui.theme.SimuladorDVRTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { SimuladorDVRTheme { AppRoot() } }
    }
}

private sealed class Dest(val route: String, val label: String, val icon: ImageVector) {
    data object Live : Dest("live", "Ao Vivo", Icons.Filled.Videocam)
    data object Cameras : Dest("cameras", "Câmeras", Icons.Filled.GridView)
    data object Network : Dest("network", "Rede", Icons.Filled.Router)
    data object Storage : Dest("storage", "Armazém", Icons.Filled.Storage)
}

@Composable
private fun AppRoot() {
    val nav = rememberNavController()
    val items = listOf(Dest.Live, Dest.Cameras, Dest.Network, Dest.Storage)

    val app = LocalContext.current.applicationContext as App
    val camerasVm: CamerasViewModel = viewModel()
    val storageVm: StorageViewModel = viewModel()
    val networkVm: NetworkViewModel = viewModel()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val backStack by nav.currentBackStackEntryAsState()
                val current = backStack?.destination
                items.forEach { dest ->
                    val selected = current?.hierarchy?.any { it.route == dest.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(dest.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                }
            }
        }
    ) { pad ->
        NavHost(
            navController = nav,
            startDestination = Dest.Live.route,
            modifier = Modifier.fillMaxSize().padding(pad)
        ) {
            composable(Dest.Live.route) { LiveScreen(camerasVm, app.libVlc) }
            composable(Dest.Cameras.route) { CamerasScreen(camerasVm) }
            composable(Dest.Network.route) { NetworkScreen(networkVm) }
            composable(Dest.Storage.route) { StorageScreen(storageVm) }
        }
    }
}
