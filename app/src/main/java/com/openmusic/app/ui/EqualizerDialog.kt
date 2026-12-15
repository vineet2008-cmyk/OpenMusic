package com.openmusic.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.edit
import com.openmusic.app.data.*
import kotlinx.coroutines.launch

@Composable
fun EqualizerDialog(close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by remember { context.playerStore.data }.collectAsState(null)
    val saved = prefs ?: return
    AlertDialog(onDismissRequest = close, title = { Text("Equalizer") },
        text = {
            Column {
                for ((label, key) in listOf("Bass" to Keys.BASS, "Vocal clarity" to Keys.VOCAL)) {
                    val value = saved[key] ?: 0f
                    Text("$label: +${value.toInt()} dB")
                    Slider(value, { v -> scope.launch { context.playerStore.edit { it[key] = v } } }, valueRange = 0f..8f)
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Done") } })
}
