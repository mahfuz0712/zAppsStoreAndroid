package com.zapps.store.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zapps.store.core.Session
import com.zapps.store.core.UpdateWorker
import com.zapps.store.core.browse
import com.zapps.store.data.StoreApp
import com.zapps.store.data.User
import com.zapps.store.data.fetch
import com.zapps.store.data.send

// ── Notifications ────────────────────────────────────────────────────────────
@Composable
fun NotificationsScreen(go: (String) -> Unit) {
    val context = LocalContext.current
    val user by Session.user.collectAsState()
    val list = load(user?._id) { if (user == null) emptyList() else fetch { notifications() } }
    val action = rememberAction()

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Alerts") {
            if (user != null) {
                IconButton(list.reload) { Icon(Icons.Rounded.Refresh, "Refresh", tint = Blue) }
                TextButton({ action.start { send { readAllNotifications() }; list.reload() } }) { Text("READ ALL") }
            }
        }
        if (user == null) {
            Empty("Sign in to see your account notifications. App update alerts work without an account.", "SIGN IN") { go("signin") }
        } else LoadedContent(list) { notifications ->
            LaunchedEffect(Unit) { UpdateWorker.checkNow(context) }
            if (notifications.isEmpty()) Empty("You're all caught up.")
            else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(notifications, key = { it._id }) { item ->
                    Panel(onClick = {
                        if (!item.read) action.start { send { readNotification(item._id) }; list.reload() }
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = if (item.read) FontWeight.Normal else FontWeight.Black)
                                Text(item.message, color = Muted)
                                Text(item.createdAt.take(10), color = Muted, fontSize = 11.sp)
                            }
                            if (!item.read) Tag("New")
                            IconButton({ action.start { send { deleteNotification(item._id) }; list.reload() } }) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = Muted)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Developer ────────────────────────────────────────────────────────────────
@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Panel(modifier) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Black, color = Blue)
        Text(label, color = Muted, fontSize = 12.sp)
    }
}

/** An app with its status and the management buttons the signed in role may use. */
@Composable
private fun ManagedApp(app: StoreApp, admin: Boolean, open: () -> Unit, changed: () -> Unit) {
    val context = LocalContext.current
    val action = rememberAction()
    var deleting by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.icon, app.name, 44)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(app.name, fontWeight = FontWeight.Bold)
                Text("${app.type} · ${app.latestVersion} · ${app.downloadCount} downloads", color = Muted, fontSize = 12.sp)
                if (admin && app.developerName.isNotBlank()) Text("by ${app.developerName}", color = Muted, fontSize = 12.sp)
            }
            Tag(app.status, if (app.status == "live") Good else Muted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (app.status == "live") {
                TextButton(open) { Text("VIEW") }
                TextButton({ action.start { send { unpublish(app._id) }; changed() } }, enabled = !action.busy) { Text("UNPUBLISH") }
            } else {
                if (admin) TextButton({ action.start { send { publish(app._id) }; changed() } }, enabled = !action.busy) { Text("PUBLISH") }
                if (app.githubRepoUrl.isNotBlank()) TextButton({ browse(context, app.githubRepoUrl) }) { Text("REPOSITORY") }
            }
            TextButton({ deleting = true }, enabled = !action.busy) { Text("DELETE", color = Danger) }
        }
    }
    if (deleting) Confirm("Delete ${app.name}?", "This removes it from the store.", "DELETE", { deleting = false }) {
        action.start { send { deleteApp(app._id) }; changed() }
    }
}

@Composable
fun DeveloperDashboard(user: User, back: () -> Unit, go: (String) -> Unit) {
    val context = LocalContext.current
    val stats = load(Unit) { fetch { devStats() } }
    val apps = load(Unit) { fetch { publishedByMe() } }
    val reload = { stats.reload(); apps.reload() }

    Page("Developer dashboard", back) {
        stats.data?.let { s ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Total apps", "${s.totalApps}", Modifier.weight(1f))
                Stat("Live", "${s.liveApps}", Modifier.weight(1f))
                Stat("Downloads", "${s.totalDownloads}", Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("ADD APP") { go("add-app") }
            SecondaryButton("DOCS") { browse(context, "$WEB_URL/dev/docs") }
            SecondaryButton("REFRESH", onClick = reload)
        }
        SectionLabel("Your apps and games")
        val list = apps.data
        if (list == null) Text(apps.error ?: "Loading…", color = Muted)
        else if (list.isEmpty()) Text("You have not submitted anything yet.", color = Muted)
        else list.forEach { app -> ManagedApp(app, user.isAdmin, { go("app/${app._id}") }, reload) }
    }
}

@Composable
fun AddAppScreen(user: User, back: () -> Unit) {
    val repos = load(Unit) { fetch { repos() } }
    var selected by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("app") }
    var query by remember { mutableStateOf("") }
    val action = rememberAction()
    val message = LocalMessage.current

    Page("Add app", back) {
        if (user.githubUserName.isBlank()) {
            Text("Connect GitHub in Settings first.", color = Muted)
            return@Page
        }
        Text("Choose a public repository that has a metadata.json file and a release.", color = Muted)
        Chips(listOf("app", "game"), type) { type = it }
        PrimaryButton(if (selected.isBlank()) "SELECT A REPOSITORY" else "SUBMIT $selected", Modifier.fillMaxWidth(), !action.busy && selected.isNotBlank()) {
            action.start {
                send { createApp(mapOf("repoName" to selected, "githubUsername" to user.githubUserName, "type" to type)) }
                message("Submitted for review")
                back()
            }
        }
        Field("Search repositories", query, { query = it })
        val list = repos.data
        if (list == null) {
            Text(repos.error ?: "Loading repositories…", color = Muted)
        } else list.filter { it.name.contains(query, ignoreCase = true) }.forEach { repo ->
            Panel(onClick = { selected = repo.name }) {
                Text(repo.name, fontWeight = FontWeight.Bold, color = if (selected == repo.name) Blue else androidx.compose.ui.graphics.Color.White)
                if (repo.description.isNotBlank()) Text(repo.description, color = Muted, fontSize = 12.sp)
            }
        }
    }
}

// ── Admin ────────────────────────────────────────────────────────────────────
@Composable
fun AdminAppsScreen(back: () -> Unit, go: (String) -> Unit) {
    val apps = load(Unit) { fetch { allApps() } }
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }

    Page("Manage apps", back) {
        val all = apps.data
        if (all == null) {
            Text(apps.error ?: "Loading…", color = Muted)
            return@Page
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Total apps", "${all.size}", Modifier.weight(1f))
            Stat("Live", "${all.count { it.status == "live" }}", Modifier.weight(1f))
            Stat("Waiting", "${all.count { it.status != "live" }}", Modifier.weight(1f))
        }
        Field("Search apps", query, { query = it })
        Chips(listOf("All", "Live", "Draft"), filter) { filter = it }
        all.filter { filter == "All" || it.status.equals(filter, ignoreCase = true) }
            .filter { it.name.contains(query, ignoreCase = true) }
            .forEach { app -> ManagedApp(app, true, { go("app/${app._id}") }, apps.reload) }
    }
}

@Composable
fun AdminUsersScreen(me: User, back: () -> Unit) {
    val users = load(Unit) { fetch { users() } }
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }

    Page("Manage users", back) {
        val all = users.data
        if (all == null) {
            Text(users.error ?: "Loading…", color = Muted)
            return@Page
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Total users", "${all.size}", Modifier.weight(1f))
            Stat("Developer applicants", "${all.count { it.hasAppliedForDeveloperAccount }}", Modifier.weight(1f))
        }
        Field("Search by name or email", query, { query = it })
        Chips(listOf("All", "Applicants", "Developers", "Admins", "Disabled"), filter) { filter = it }
        all.filter {
            when (filter) {
                "Applicants" -> it.hasAppliedForDeveloperAccount
                "Developers" -> it.role == "developer"
                "Admins" -> it.role == "admin"
                "Disabled" -> it.status == "disabled"
                else -> true
            }
        }.filter { it.name.contains(query, ignoreCase = true) || it.email.contains(query, ignoreCase = true) }
            .forEach { user -> UserRow(user, user._id == me._id, users.reload) }
    }
}

@Composable
private fun UserRow(user: User, isMe: Boolean, changed: () -> Unit) {
    val action = rememberAction()
    var deleting by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(user.avatar, user.name, 40)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(user.name, fontWeight = FontWeight.Bold)
                Text(user.email, color = Muted, fontSize = 12.sp)
                Text("Joined ${user.createdAt.take(10)}", color = Muted, fontSize = 11.sp)
            }
            Tag(if (user.status == "disabled") "disabled" else user.role, if (user.status == "disabled") Danger else Blue)
        }
        if (!isMe) {
            if (user.hasAppliedForDeveloperAccount) PrimaryButton("APPROVE DEVELOPER", enabled = !action.busy) {
                action.start { send { approveDeveloper(user._id) }; changed() }
            }
            Chips(listOf("user", "developer", "admin"), user.role) { role ->
                if (role != user.role) action.start { send { updateUser(user._id, mapOf("role" to role)) }; changed() }
            }
            Row {
                TextButton({ action.start { send { toggleUser(user._id) }; changed() } }, enabled = !action.busy) {
                    Text(if (user.status == "disabled") "ENABLE" else "DISABLE")
                }
                TextButton({ deleting = true }, enabled = !action.busy) { Text("DELETE", color = Danger) }
            }
        }
    }
    if (deleting) Confirm("Delete ${user.name}?", "This cannot be undone.", "DELETE", { deleting = false }) {
        action.start { send { deleteUser(user._id) }; changed() }
    }
}
