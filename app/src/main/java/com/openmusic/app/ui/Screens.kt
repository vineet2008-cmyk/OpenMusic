package com.openmusic.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.openmusic.app.data.*
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
private fun Heading(text: String) = Text(text, Modifier.padding(16.dp, 20.dp, 16.dp, 10.dp),
    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

@Composable
fun SongRow(t: Track, p: PlayerState) = ListItem(
    leadingContent = { Artwork(t, Modifier.size(48.dp)) },
    headlineContent = { Text(t.title, maxLines = 1) }, supportingContent = { Text(t.artist, maxLines = 1) },
    modifier = Modifier.clickable { p.play(t) })

@Composable
fun HomeScreen(p: PlayerState) = LazyColumn {
    item { Text("Open Music", Modifier.padding(16.dp), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold) }
    item { Heading("Recently Added") }
    if (p.library.isEmpty()) item { Text("No music found. Add audio files and allow access.", Modifier.padding(16.dp)) }
    items(p.library.sortedByDescending { it.added }.take(10), key = { it.id }) { SongRow(it, p) }
    items(listOf("Recently Played", "Made For You", "Top Picks", "Your Heavy Rotation",
        "Based On Your Listening", "Recommended Albums", "Favourite Artists", "Personalized Playlists")) {
        Heading(it); Text("Coming with listening history", Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
fun LibraryScreen(p: PlayerState) = LazyColumn {
    item { Heading("Songs (${p.library.size})") }
    items(p.library, key = { it.id }) { SongRow(it, p) }
}

@Composable
fun SearchScreen(dao: SearchDao, p: PlayerState) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val history by remember { dao.observe() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    fun save(text: String, type: SearchType) { scope.launch { dao.record(text, type) } }

    Column {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(16.dp),
            placeholder = { Text("Songs, artists, albums") }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { save(query, SearchType.QUERY) }))
        LazyColumn {
            if (query.isBlank()) {
                item { Heading("Recent Searches") }
                if (history.isEmpty()) item { Text("No searches yet", Modifier.padding(16.dp)) }
                else item { TextButton({ confirm = true }) { Text("Clear Search History") } }
                items(history, key = { it.id }) { e ->
                    ListItem(headlineContent = { Text(e.text) },
                        supportingContent = { Text("${e.type.name.lowercase()} · ${e.count}× · " +
                            DateFormat.getDateTimeInstance().format(Date(e.lastSearchedAt))) },
                        modifier = Modifier.clickable { query = e.text; save(e.text, e.type) })
                }
            } else {
                val matches = p.library.filter { t -> listOf(t.title, t.artist, t.album).any { it.contains(query.trim(), true) } }
                if (matches.isEmpty()) item { Text("No results", Modifier.padding(16.dp)) }
                fun section(title: String, type: SearchType, rows: List<Pair<String, Track>>) {
                    if (rows.isEmpty()) return
                    item { Heading(title) }
                    items(rows) { (label, track) ->
                        ListItem(headlineContent = { Text(label) }, modifier = Modifier.clickable {
                            save(label, type); p.play(track) })
                    }
                }
                section("Songs", SearchType.SONG, matches.map { it.title to it })
                section("Artists", SearchType.ARTIST, matches.distinctBy { it.artist }.map { it.artist to it })
                section("Albums", SearchType.ALBUM, matches.distinctBy { it.album }.map { it.album to it })
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Clear search history?") },
        text = { Text("This permanently deletes all saved searches.") },
        confirmButton = { TextButton({ scope.launch { dao.clearByUser() }; confirm = false }) { Text("Delete") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
}
