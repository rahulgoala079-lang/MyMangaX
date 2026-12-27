package com.mangadost.app.ui.screens

import com.mangadost.app.routeArg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.MangaApi
import com.mangadost.app.Prefs
import com.mangadost.app.Sources
import com.mangadost.app.rememberApi
import com.mangadost.app.ui.components.EmptyState
import com.mangadost.app.ui.components.ErrorState
import com.mangadost.app.ui.components.FilterChipRow
import com.mangadost.app.ui.components.LoadingGrid
import com.mangadost.app.ui.components.MangaGrid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(nav: NavHostController, initialQuery: String) {
    val ctx = LocalContext.current
    var source by remember { mutableStateOf(Prefs.source(ctx)) }
    var query by remember { mutableStateOf(initialQuery) }
    var submitted by remember { mutableStateOf(initialQuery) }
    var attempt by remember { mutableStateOf(0) }

    val res = rememberApi("search-$source-$submitted-$attempt") {
        if (submitted.isBlank()) emptyList() else MangaApi.search(source, submitted)
    }

    val sourceOptions = listOf(Sources.ALL to "All sources") + Sources.labels

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = "Search manga, authors",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { submitted = query.trim() }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (query.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable {
                                            query = ""
                                            submitted = ""
                                        }
                                        .padding(2.dp),
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
                FilterChipRow(
                    options = sourceOptions,
                    selectedKey = source,
                    onSelect = {
                        source = it
                        Prefs.setSource(ctx, it)
                    },
                )
                Spacer(Modifier.size(4.dp))
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val error = res.error
            val list = res.data ?: emptyList()
            when {
                submitted.isBlank() -> EmptyState(
                    title = "Find your next read",
                    subtitle = "Search by title or author. Pick “All sources” to search MangaDex and Atsu together.",
                    icon = Icons.Default.Search,
                )
                res.loading -> LoadingGrid()
                error != null -> ErrorState(error, onRetry = { attempt++ })
                list.isEmpty() -> EmptyState(
                    title = "No results found",
                    subtitle = "Check the spelling, or try a different source.",
                    icon = Icons.Default.Search,
                )
                else -> MangaGrid(
                    mangas = list,
                    onOpen = { m -> nav.navigate("detail/${m.source}/${routeArg(m.id)}") },
                )
            }
        }
    }
}
