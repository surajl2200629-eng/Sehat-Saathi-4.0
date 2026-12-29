package com.sehatsaathi.app.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

enum class SaathiTab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Activity("Activity", Icons.Rounded.DirectionsRun),
    Coach("AI Coach", Icons.Rounded.AutoAwesome),
    Nutrition("Nutrition", Icons.Rounded.Restaurant),
    Profile("Profile", Icons.Rounded.Person)
}

@Composable
fun SehatSaathiRoot(
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onRequestHealthPermissions: () -> Unit,
    onSyncNow: () -> Unit
) {
    var activeTab by remember { mutableStateOf(SaathiTab.Home) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                SaathiTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (activeTab) {
            SaathiTab.Home -> HomeScreen(modifier, onRequestHealthPermissions, onSyncNow)
            SaathiTab.Activity -> ActivityScreen(modifier)
            SaathiTab.Coach -> AiCoachScreen(modifier)
            SaathiTab.Nutrition -> NutritionScreen(modifier)
            SaathiTab.Profile -> ProfileScreen(modifier, isDarkMode, onToggleTheme, onRequestHealthPermissions)
        }
    }
}
