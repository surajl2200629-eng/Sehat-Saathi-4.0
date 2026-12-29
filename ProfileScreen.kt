package com.sehatsaathi.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sehatsaathi.app.SehatSaathiApp
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onRequestHealthPermissions: () -> Unit
) {
    val dao = (LocalContext.current.applicationContext as SehatSaathiApp).database.dao()
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Suraj Chauhan — Profile", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onToggleTheme, modifier = Modifier.fillMaxWidth()) {
            Text(if (isDarkMode) "Light Mode Chalu Karein" else "Dark Mode Chalu Karein")
        }
        OutlinedButton(onClick = onRequestHealthPermissions, modifier = Modifier.fillMaxWidth()) {
            Text("Manage Health Connect Permissions")
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    dao.clearHealth()
                    dao.clearRuns()
                    dao.clearMeals()
                    dao.clearChats()
                    dao.clearQueue()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Delete All Local Health Data", color = MaterialTheme.colorScheme.error)
        }
    }
}
