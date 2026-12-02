package com.mamadcraft.mobile.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mamadcraft.mobile.AppContainer
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.ui.screens.DashboardScreen
import com.mamadcraft.mobile.ui.screens.DetailScreen
import com.mamadcraft.mobile.ui.screens.DiagnosticsScreen
import com.mamadcraft.mobile.ui.screens.EditorScreen
import com.mamadcraft.mobile.ui.screens.ServersScreen
import com.mamadcraft.mobile.ui.screens.SettingsScreen

/** Route definitions for the whole app. */
object Routes {
    const val DASHBOARD = "dashboard"
    const val SERVERS = "servers"
    const val EDITOR_CREATE = "editor"
    const val EDITOR_EDIT = "editor?serverId={serverId}"
    const val DETAIL = "server/{serverId}"
    const val DIAGNOSTICS = "diagnostics"
    const val SETTINGS = "settings"

    fun detailRoute(serverId: String) = "server/$serverId"
    fun editorRoute(serverId: String?) = if (serverId == null) EDITOR_CREATE else "editor?serverId=$serverId"
}

private data class BottomItem(val route: String, val labelRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun MamadCraftRoot(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val topLevel = setOf(Routes.DASHBOARD, Routes.SERVERS, Routes.DIAGNOSTICS, Routes.SETTINGS)
    val bottomItems = listOf(
        BottomItem(Routes.DASHBOARD, R.string.nav_dashboard, Icons.Filled.Home),
        BottomItem(Routes.SERVERS, R.string.nav_servers, Icons.Filled.Storage),
        BottomItem(Routes.DIAGNOSTICS, R.string.nav_diagnostics, Icons.Filled.NetworkCheck),
        BottomItem(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
    )

    Scaffold(
        bottomBar = {
            if (currentRoute in topLevel) {
                NavigationBar {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.DASHBOARD) {
                DashboardScreen(
                    container = container,
                    onOpenServer = { id -> navController.navigate(Routes.detailRoute(id)) },
                    onNewServer = { navController.navigate(Routes.EDITOR_CREATE) },
                    onOpenServers = { navController.navigate(Routes.SERVERS) },
                    onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                )
            }
            composable(Routes.SERVERS) {
                ServersScreen(
                    container = container,
                    onOpenServer = { id -> navController.navigate(Routes.detailRoute(id)) },
                    onNewServer = { navController.navigate(Routes.EDITOR_CREATE) },
                )
            }
            composable(
                Routes.EDITOR_EDIT,
                arguments = listOf(navArgument("serverId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }),
            ) { entry ->
                EditorScreen(
                    container = container,
                    serverId = entry.arguments?.getString("serverId"),
                    onDone = { navController.popBackStack() },
                )
            }
            composable(
                Routes.DETAIL,
                arguments = listOf(navArgument("serverId") { type = NavType.StringType }),
            ) { entry ->
                DetailScreen(
                    container = container,
                    serverId = entry.arguments?.getString("serverId").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Routes.editorRoute(id)) },
                    onDeleted = { navController.popBackStack() },
                )
            }
            composable(Routes.DIAGNOSTICS) {
                DiagnosticsScreen(container = container)
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(container = container)
            }
        }
    }
}
