package com.zapps.store.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zapps.store.core.InstalledApp
import com.zapps.store.core.Installed
import com.zapps.store.data.fetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Runs again whenever the screen comes back, for example from the installer. */
@Composable
fun ResumeEffect(block: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val current by rememberUpdatedState(block)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) current() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

/** Store apps installed on this device, with updates first. */
@Composable
fun MyAppsScreen(go: (String) -> Unit) {
    val context = LocalContext.current
    val catalog = load(Unit) { fetch { apps() } }
    var revision by remember { mutableIntStateOf(0) }
    ResumeEffect { revision++ }
    val installed by produceState<List<InstalledApp>?>(null, catalog.data, revision) {
        val apps = catalog.data ?: return@produceState
        value = withContext(Dispatchers.IO) { Installed.match(context, apps).sortedBy { it.app.name.lowercase() } }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("My Apps") {
            IconButton({ catalog.reload(); revision++ }) { Icon(Icons.Rounded.Refresh, "Check for updates", tint = Blue) }
        }
        LoadedContent(catalog) {
            val apps = installed ?: return@LoadedContent
            val updates = apps.filter { it.hasUpdate }
            val current = apps.filterNot { it.hasUpdate }
            if (apps.isEmpty()) Empty("Apps you install from zApps Store appear here.")
            else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { SectionLabel(if (updates.isEmpty()) "Everything is up to date" else "${updates.size} update(s) available") }
                items(updates, key = { "u-${it.app._id}" }) { InstalledRow(it, go) }
                if (current.isNotEmpty()) item { SectionLabel("Installed") }
                items(current, key = { it.app._id }) { InstalledRow(it, go) }
            }
        }
    }
}

@Composable
private fun InstalledRow(item: InstalledApp, go: (String) -> Unit) {
    val context = LocalContext.current
    val action = rememberAction()
    Column {
        AppRow(item.app, onClick = { go("app/${item.app._id}") }) {
            if (item.hasUpdate) PrimaryButton("UPDATE", enabled = !action.busy) {
                action.start { downloadLatest(context, item.app) }
            } else SecondaryButton("OPEN") { Installed.open(context, item.packageName) }
        }
        Text(
            if (item.hasUpdate) "${item.versionName} → ${item.app.latestVersion}" else "Version ${item.versionName}",
            Modifier.padding(start = 4.dp, top = 2.dp), color = Muted, fontSize = 11.sp
        )
    }
}
