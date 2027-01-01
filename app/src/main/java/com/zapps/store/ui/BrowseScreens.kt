package com.zapps.store.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zapps.store.core.Session
import com.zapps.store.data.StoreApp
import com.zapps.store.data.fetch

@Composable
fun AppList(apps: List<StoreApp>, go: (String) -> Unit, emptyText: String) {
    if (apps.isEmpty()) Empty(emptyText)
    else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(apps, key = { it._id }) { app -> AppRow(app, onClick = { go("app/${app._id}") }) }
    }
}

@Composable
fun BrowseScreen(go: (String) -> Unit) {
    var type by rememberSaveable { mutableStateOf("Apps") }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    var sort by rememberSaveable { mutableStateOf("Popular") }
    val catalog = load(Unit) { fetch { apps() } }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("zApps Store") {
            IconButton(catalog.reload) { Icon(Icons.Rounded.Refresh, "Refresh", tint = Blue) }
            IconButton({ go(if (Session.user.value == null) "signin" else "liked") }) { Icon(Icons.Rounded.Favorite, "Liked apps", tint = Blue) }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, placeholder = { Text("Search apps and games") }
            )
            Chips(listOf("Apps", "Games"), type) { type = it; category = "All" }
            Chips(listOf("Popular", "Newest", "Top rated"), sort) { sort = it }
        }
        LoadedContent(catalog) { all ->
            val ofType = all.filter { it.type == if (type == "Games") "game" else "app" }
            val categories = listOf("All") + ofType.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
            val shown = ofType
                .filter { category == "All" || it.category == category }
                .filter { app ->
                    query.isBlank() || listOf(app.name, app.description, app.category, app.developerName, app.tags.joinToString(" "))
                        .any { it.contains(query.trim(), ignoreCase = true) }
                }
                .let { list ->
                    when (sort) {
                        "Newest" -> list.sortedByDescending { it.createdAt }
                        "Top rated" -> list.sortedByDescending { it.averageRating }
                        else -> list.sortedByDescending { it.downloadCount }
                    }
                }
            Column {
                if (categories.size > 2) Box(Modifier.padding(horizontal = 16.dp)) { Chips(categories, category) { category = it } }
                Text("${shown.size} result(s)", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = Muted, fontSize = 12.sp)
                AppList(shown, go, "No ${type.lowercase()} match your search.")
            }
        }
    }
}

@Composable
fun LikedAppsScreen(back: () -> Unit, go: (String) -> Unit) {
    val liked = load(Unit) { fetch { likedApps() } }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Liked apps", back)
        LoadedContent(liked) { AppList(it, go, "You have not liked any apps yet.") }
    }
}

@Composable
fun DeveloperProfileScreen(id: String, back: () -> Unit, go: (String) -> Unit) {
    val profile = load(id) { fetch { developer(id) } }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Developer", back)
        LoadedContent(profile) { developer ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Panel {
                        Avatar(developer.avatar, developer.name, 64)
                        Text(developer.name, fontSize = 20.sp)
                        if (developer.bio.isNotBlank()) Text(developer.bio, color = Muted)
                        if (developer.githubUserName.isNotBlank()) Text("GitHub: ${developer.githubUserName}", color = Muted)
                        if (developer.address.isNotBlank()) Text(developer.address, color = Muted)
                        if (developer.joinedAt.isNotBlank()) Text("Joined ${developer.joinedAt.take(10)}", color = Muted, fontSize = 12.sp)
                    }
                }
                item { SectionLabel("Published") }
                items(developer.publishedApps, key = { it._id }) { app -> AppRow(app, onClick = { go("app/${app._id}") }) }
            }
        }
    }
}
