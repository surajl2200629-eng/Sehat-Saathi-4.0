package com.sehatsaathi.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sehatsaathi.app.SehatSaathiApp
import com.sehatsaathi.app.data.local.ChatMessageEntity
import com.sehatsaathi.app.data.remote.AiChatRequest
import com.sehatsaathi.app.data.remote.BackendClient
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

@Composable
fun AiCoachScreen(modifier: Modifier = Modifier) {
    val dao = (LocalContext.current.applicationContext as SehatSaathiApp).database.dao()
    val history by dao.observeChatHistory().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI Coach (Hinglish / Hindi / English)", style = MaterialTheme.typography.titleLarge)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(history) { msg ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = (if (msg.role == "user") "Aap: " else "Coach: ") + msg.text,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Workout, diet ya study motivation poochein...") },
                modifier = Modifier.weight(1f)
            )
            Button(enabled = !loading && input.isNotBlank(), onClick = {
                val question = input.trim()
                input = ""
                loading = true
                errorMsg = null
                scope.launch {
                    dao.insertMessage(ChatMessageEntity(UUID.randomUUID().toString(), "user", question, "hinglish", Instant.now().toString()))
                    runCatching {
                        BackendClient.api.chat(AiChatRequest(message = question, language = "hinglish"))
                    }.onSuccess { res ->
                        dao.insertMessage(ChatMessageEntity(UUID.randomUUID().toString(), "assistant", res.reply, "hinglish", Instant.now().toString()))
                    }.onFailure { err ->
                        errorMsg = "Online AI abhi unavailable hai: ${err.localizedMessage}"
                    }
                    loading = false
                }
            }) {
                Text(if (loading) "..." else "Send")
            }
        }
    }
}
