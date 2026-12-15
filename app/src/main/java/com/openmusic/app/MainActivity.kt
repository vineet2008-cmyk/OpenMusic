package com.openmusic.app

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.openmusic.app.data.scanLibrary
import kotlinx.coroutines.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.openmusic.app.data.AppDatabase
import com.openmusic.app.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = AppDatabase.get(this).searchDao()
        setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFFB18CFF), background = Color(0xFF0B0B0F), surface = Color(0xFF15151C))) {
                val player = remember { PlayerState() }
                var allowed by remember { mutableStateOf(false) }
                val audio = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    allowed = checkSelfPermission(audio) == PackageManager.PERMISSION_GRANTED
                }
                val wanted = if (Build.VERSION.SDK_INT >= 33) arrayOf(audio, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(audio)
                LaunchedEffect(Unit) { ask.launch(wanted) }
                DisposableEffect(Unit) { player.connect(applicationContext); onDispose { player.release() } }
                LaunchedEffect(allowed) {
                    if (allowed) { player.library = withContext(Dispatchers.IO) { scanLibrary(applicationContext) }; player.sync() }
                }
                LaunchedEffect(player.playing) { while (player.playing) { player.tick(); delay(500) } }
                var tab by rememberSaveable { mutableStateOf(0) }
                var full by rememberSaveable { mutableStateOf(false) }
                val tabs = listOf("Home" to Icons.Default.Home, "New" to Icons.Default.GridView,
                    "Radio" to Icons.Default.Sensors, "Library" to Icons.Default.LibraryMusic, "Search" to Icons.Default.Search)
                Box {
                    Scaffold(bottomBar = {
                        Column {
                            if (!allowed) TextButton({ ask.launch(wanted) }) { Text("Allow music access") }
                            MiniPlayer(player) { full = true }
                            NavigationBar {
                                tabs.forEachIndexed { i, (name, icon) ->
                                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                                        icon = { Icon(icon, null) }, label = { Text(name) })
                                }
                            }
                        }
                    }) { pad ->
                        Box(Modifier.padding(pad).fillMaxSize()) {
                            when (tab) {
                                0 -> HomeScreen(player)
                                3 -> LibraryScreen(player)
                                4 -> SearchScreen(dao, player)
                                else -> Text("${tabs[tab].first}: coming next", Modifier.align(Alignment.Center))
                            }
                        }
                    }
                    AnimatedVisibility(full, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                        BackHandler { full = false }
                        NowPlaying(player) { full = false }
                    }
                }
            }
        }
    }
}
