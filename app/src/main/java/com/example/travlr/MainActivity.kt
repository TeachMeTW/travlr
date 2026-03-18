package com.example.travlr

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.travlr.ui.screen.DataScreen
import com.example.travlr.ui.screen.HomeScreen
import com.example.travlr.ui.screen.LogScreen
import com.example.travlr.ui.screen.MapScreen
import com.example.travlr.ui.screen.WrappedScreen
import com.example.travlr.ui.theme.TravlrTheme
import com.example.travlr.util.UnitPreferences
import com.example.travlr.util.UnitSystem

val LocalUnitSystem = compositionLocalOf { UnitSystem.METRIC }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TravlrTheme {
                TravlrApp()
            }
        }
    }
}

@Composable
fun TravlrApp() {
    val context = LocalContext.current
    val unitSystem by UnitPreferences.unitSystemFlow(context).collectAsState(initial = UnitSystem.METRIC)
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    CompositionLocalProvider(LocalUnitSystem provides unitSystem) {
        NavigationSuiteScaffold(
            navigationSuiteItems = {
                AppDestinations.entries.forEach { dest ->
                    item(
                        icon = {
                            Icon(dest.icon, contentDescription = dest.label)
                        },
                        label = { Text(dest.label) },
                        selected = currentRoute == dest.route,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.startDestinationId) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        ) {
            NavHost(
                navController = navController,
                startDestination = AppDestinations.HOME.route
            ) {
                composable(AppDestinations.HOME.route) { HomeScreen() }
                composable(AppDestinations.DATA.route) { DataScreen() }
                composable(AppDestinations.MAP.route) { MapScreen() }
                composable(AppDestinations.WRAPPED.route) { WrappedScreen() }
                composable(AppDestinations.LOG.route) { LogScreen() }
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
    val route: String,
) {
    HOME("Home", Icons.Default.Home, "home"),
    DATA("Data", Icons.AutoMirrored.Filled.List, "data"),
    MAP("Map", Icons.Default.Place, "map"),
    WRAPPED("Wrapped", Icons.Default.Star, "wrapped"),
    LOG("Log", Icons.Default.Info, "log"),
}
