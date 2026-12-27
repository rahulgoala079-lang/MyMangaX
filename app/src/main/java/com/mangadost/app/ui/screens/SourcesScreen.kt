package com.mangadost.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.KotatsuSources
import com.mangadost.app.Prefs
import com.mangadost.app.Sources
import com.mangadost.app.ui.components.FilterChipRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("en") }
    val list = KotatsuSources.all().filter { s ->
        (query.isBlank() || s.title.contains(query, ignoreCase = true)) &&
            (lang == "all" || s.locale.startsWith(lang))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Sources") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                singleLine = true,
                label = { Text("Search sources") },
            )
            FilterChipRow(
                options = listOf(
                    "en" to "English",
                    "all" to "All",
                    "ja" to "Japanese",
                    "ru" to "Russian",
                ),
                selectedKey = lang,
                onSelect = { lang = it },
            )
            Text(
                "${list.size} sources · tap to open, ☆ to pin",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.name }) { s ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                Prefs.setSource(ctx, Sources.ktSourceId(s.name))
                                nav.navigate("explore") {
                                    popUpTo("explore") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${s.locale} · ${s.contentType.name.lowercase()}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TextButton(onClick = { KotatsuSources.togglePin(ctx, s.name) }) {
                            Text(if (KotatsuSources.isPinned(s.name)) "★" else "☆")
                        }
                    }
                }
            }
        }
    }
}
