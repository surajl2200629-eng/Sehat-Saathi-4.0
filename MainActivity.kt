package com.sehatsaathi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.health.connect.client.PermissionController
import com.sehatsaathi.app.health.HealthConnectManager
import com.sehatsaathi.app.ui.screens.SehatSaathiRoot
import com.sehatsaathi.app.ui.theme.SehatSaathiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val hcManager = HealthConnectManager(this)
        val dao = (application as SehatSaathiApp).database.dao()

        setContent {
            var isDarkMode by remember { mutableStateOf(true) }
            val scope = rememberCoroutineScope()

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = PermissionController.createRequestPermissionResultContract()
            ) {
                scope.launch {
                    val synced = hcManager.syncLastNDays(days = 30)
                    if (synced.isNotEmpty()) dao.upsertHealthRecords(synced)
                }
            }

            SehatSaathiTheme(darkTheme = isDarkMode) {
                SehatSaathiRoot(
                    isDarkMode = isDarkMode,
                    onToggleTheme = { isDarkMode = !isDarkMode },
                    onRequestHealthPermissions = {
                        permissionLauncher.launch(hcManager.requiredPermissions)
                    },
                    onSyncNow = {
                        scope.launch {
                            val synced = hcManager.syncLastNDays(days = 30)
                            if (synced.isNotEmpty()) dao.upsertHealthRecords(synced)
                        }
                    }
                )
            }
        }
    }
}
