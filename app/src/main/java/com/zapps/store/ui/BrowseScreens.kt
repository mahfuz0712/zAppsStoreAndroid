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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zapps.store.core.Session
import com.zapps.store.data.StoreApp
import com.zapps.store.data.fetch

/** A grid of cards that fills the screen. */
@Composable
fun AppGrid(apps: List<StoreApp>, go: (String) -> Unit, emptyText: String) {
    val columns = gridColumns()
    if (apps.isEmpty()) Empty(emptyText)
    else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(apps.chunked(columns)) { row ->
            GridRow(row, columns) { app, modifier -> AppCard(app, modifier, { go("app/${app._id}") }) }
        }
    }
}

private class Shelf(val title: String, val apps: List<StoreApp>, val category: String? = null)

@Composable
private fun Featured(app: StoreApp, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        SectionLabel("Featured")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppIcon(app.icon, app.name, 84)
            Column(Modifier.weight(1f)) {
                Text(app.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.description, color = Muted, fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text("★ %.1f · %d downloads".format(app.averageRating, app.downloadCount), color = Accent, fontSize = 11.sp)
            }
        }
    }
}

/** The Apps or Games tab, by [type]. */
@Composable
fun BrowseScreen(type: String, go: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    val catalog = load(Unit) { fetch { apps() } }
    val title = if (type == "game") "Games" else "Apps"
    val columns = gridColumns()

    Column(Modifier.fillMaxSize()) {
        ScreenTitle(title) {
            IconButton(catalog.reload) { Icon(Icons.Rounded.Refresh, "Refresh", tint = Blue) }
            IconButton({ go(if (Session.user.value == null) "signin" else "liked") }) { Icon(Icons.Rounded.Favorite, "Liked apps", tint = Blue) }
        }
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), singleLine = true, shape = Cut,
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Blue) }, placeholder = { Text("Search ${title.lowercase()}") }
        )
        LoadedContent(catalog) { all ->
            val ofType = all.filter { it.type == type }
            val categories = ofType.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
            val matches = ofType
                .filter { category == "All" || it.category == category }
                .filter { app ->
                    query.isBlank() || listOf(app.name, app.description, app.category, app.developerName, app.tags.joinToString(" "))
                        .any { it.contains(query.trim(), ignoreCase = true) }
                }
            val filtering = query.isNotBlank() || category != "All"
            val popular = ofType.sortedByDescending { it.downloadCount }
            val shelves = if (filtering) emptyList() else buildList {
                add(Shelf("Popular", popular.take(12)))
                add(Shelf("New", ofType.sortedByDescending { it.createdAt }.take(12)))
                add(Shelf("Top rated", ofType.filter { it.reviewCount > 0 }.sortedByDescending { it.averageRating }.take(12)))
                categories.forEach { name -> add(Shelf(name, popular.filter { it.category == name }, name)) }
            }.filter { it.apps.isNotEmpty() }

            Column {
                if (categories.isNotEmpty()) Box(Modifier.padding(horizontal = 12.dp)) { Chips(listOf("All") + categories, category) { category = it } }
                if (ofType.isEmpty()) Empty("No ${title.lowercase()} in the store yet.")
                else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!filtering) item { popular.first().let { app -> Featured(app) { go("app/${app._id}") } } }
                    items(shelves, key = { "shelf-${it.category ?: ("_" + it.title)}" }) { shelf ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { SectionLabel(shelf.title) }
                                shelf.category?.let { name -> TextButton({ category = name }) { Text("SEE ALL") } }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(shelf.apps, key = { it._id }) { app -> AppCard(app, Modifier.width(128.dp), { go("app/${app._id}") }) }
                            }
                        }
                    }
                    item { SectionLabel(if (filtering) "${matches.size} result(s)" else "All ${title.lowercase()}") }
                    items(matches.sortedBy { it.name.lowercase() }.chunked(columns)) { row ->
                        GridRow(row, columns) { app, modifier -> AppCard(app, modifier, { go("app/${app._id}") }) }
                    }
                }
            }
        }
    }
}

@Composable
fun LikedAppsScreen(back: () -> Unit, go: (String) -> Unit) {
    val liked = load(Unit) { fetch { likedApps() } }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Liked apps", back)
        LoadedContent(liked) { AppGrid(it, go, "You have not liked any apps yet.") }
    }
}

@Composable
fun DeveloperProfileScreen(id: String, back: () -> Unit, go: (String) -> Unit) {
    val profile = load(id) { fetch { developer(id) } }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Developer", back)
        LoadedContent(profile) { developer ->
            val columns = gridColumns()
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
                items(developer.publishedApps.chunked(columns)) { row ->
                    GridRow(row, columns) { app, modifier -> AppCard(app, modifier, { go("app/${app._id}") }) }
                }
            }
        }
    }
}
