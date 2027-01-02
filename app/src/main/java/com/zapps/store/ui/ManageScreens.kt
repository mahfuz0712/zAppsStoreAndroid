package com.zapps.store.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.zapps.store.core.formatBytes
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.foundation.text.selection.SelectionContainer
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

private val metadataTemplate = """
{
  "name": "My App",
  "packageName": "com.example.myapp",
  "version": "1.0.0",
  "description": "What the app does.",
  "category": "Tools",
  "tags": ["utility"],
  "ageRating": "3+",
  "isPaid": false,
  "price": 0,
  "currency": "BDT",
  "containsAds": false,
  "type": "app"
}
""".trim()

private fun repoUrl(app: StoreApp) =
    app.githubRepoUrl.ifBlank { "https://github.com/${app.githubUsername}/${app.repoName}" }

/** One of the developer's own apps, with everything needed to look after it. */
@Composable
private fun DeveloperApp(app: StoreApp, go: (String) -> Unit, changed: () -> Unit) {
    val context = LocalContext.current
    val action = rememberAction()
    var open by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf("") }
    val live = app.status == "live"

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.icon, app.name, 52)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(app.name, fontWeight = FontWeight.Bold)
                Text("${app.type} · ${app.category.ifBlank { "no category" }}", color = Muted, fontSize = 11.sp)
                Text("Release ${app.latestVersion.ifBlank { "none" }} · ${price(app)}", color = Muted, fontSize = 11.sp)
            }
            Tag(if (live) "Live" else "In review", if (live) Good else Accent)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("↓ ${app.downloadCount}", color = Blue, fontSize = 12.sp)
            Text("★ %.1f (%d)".format(app.averageRating, app.reviewCount), color = Accent, fontSize = 12.sp)
            Text("♥ ${app.likeCount}", color = Blue, fontSize = 12.sp)
        }
        if (app.packageName.isBlank()) {
            Text("! No packageName in metadata.json, so users may not be told about updates.", color = Accent, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("NEW RELEASE", Modifier.weight(1f)) { browse(context, repoUrl(app) + "/releases/new") }
            SecondaryButton(if (open) "LESS" else "MANAGE", Modifier.weight(1f)) { open = !open }
        }
        if (open) {
            SectionLabel("Release files")
            if (app.downloadFiles.isEmpty()) Text("No files yet. Publish a GitHub release with your builds.", color = Muted, fontSize = 11.sp)
            app.downloadFiles.forEach { file ->
                Text("${file.name} · ${file.sizeFormatted.ifBlank { formatBytes(file.size) }}", fontSize = 11.sp)
            }
            if (app.packageName.isNotBlank()) Text("Package: ${app.packageName}", color = Muted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (live) SecondaryButton("STORE PAGE", Modifier.weight(1f)) { go("app/${app._id}") }
                SecondaryButton("REPOSITORY", Modifier.weight(1f)) { browse(context, repoUrl(app)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (live) SecondaryButton("UNPUBLISH", Modifier.weight(1f), !action.busy) { confirm = "unpublish" }
                SecondaryButton("DELETE", Modifier.weight(1f), !action.busy, danger = true) { confirm = "delete" }
            }
        }
    }
    if (confirm == "unpublish") Confirm("Unpublish ${app.name}?", "It leaves the store until an admin approves it again.", "UNPUBLISH", { confirm = "" }) {
        action.start { send { unpublish(app._id) }; changed() }
    }
    if (confirm == "delete") Confirm("Delete ${app.name}?", "This removes it from the store.", "DELETE", { confirm = "" }) {
        action.start { send { deleteApp(app._id) }; changed() }
    }
}

@Composable
fun DeveloperDashboard(user: User, back: () -> Unit, go: (String) -> Unit) {
    val context = LocalContext.current
    val apps = load(Unit) { fetch { publishedByMe() } }
    var filter by remember { mutableStateOf("All") }
    var guide by remember { mutableStateOf(false) }

    Page("Developer", back) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(user.avatar, user.name, 52)
                Column(Modifier.weight(1f)) {
                    Text(user.name, fontWeight = FontWeight.Bold)
                    Text(user.githubUserName.ifBlank { "GitHub not connected" }, color = Muted, fontSize = 12.sp)
                }
                TextButton({ go("developer/${user._id}") }) { Text("PROFILE") }
            }
        }
        val list = apps.data
        if (list != null) {
            val reviews = list.sumOf { it.reviewCount }
            val rating = if (reviews == 0) 0.0 else list.sumOf { it.averageRating * it.reviewCount } / reviews
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Apps", "${list.size}", Modifier.weight(1f))
                Stat("Live", "${list.count { it.status == "live" }}", Modifier.weight(1f), Good)
                Stat("In review", "${list.count { it.status != "live" }}", Modifier.weight(1f), Accent)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Downloads", "${list.sumOf { it.downloadCount }}", Modifier.weight(1f))
                Stat("Rating", "%.1f".format(rating), Modifier.weight(1f), Accent)
                Stat("Reviews", "$reviews", Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("+ SUBMIT APP", Modifier.weight(1f)) { go("add-app") }
            SecondaryButton("REFRESH", Modifier.weight(1f), !apps.loading, onClick = apps.reload)
        }
        SectionLabel("My apps and games")
        Chips(listOf("All", "Live", "In review"), filter) { filter = it }
        when {
            list == null && apps.loading -> Text("Loading your apps…", color = Muted)
            list == null -> Empty(apps.error ?: "Could not load your apps.", "RETRY", apps.reload)
            list.isEmpty() -> Empty("You have not submitted anything yet.", "SUBMIT YOUR FIRST APP") { go("add-app") }
            else -> list.filter { filter == "All" || (filter == "Live") == (it.status == "live") }
                .forEach { app -> DeveloperApp(app, go, apps.reload) }
        }
        SectionLabel("Publishing")
        Panel {
            Text("1. Add metadata.json to the root of your public GitHub repository.", fontSize = 12.sp)
            Text("2. Publish a release tagged like 1.0.0 with your APK or installer attached.", fontSize = 12.sp)
            Text("3. Submit the repository here. An admin reviews it.", fontSize = 12.sp)
            TextButton({ guide = !guide }) { Text(if (guide) "HIDE metadata.json" else "SHOW metadata.json") }
            if (guide) {
                SelectionContainer { Text(metadataTemplate, fontSize = 11.sp, color = Ink) }
                SecondaryButton("COPY TEMPLATE") { copyText(context, metadataTemplate) }
            }
            SecondaryButton("FULL DOCS") { browse(context, "$WEB_URL/dev/docs") }
            SecondaryButton("DEVELOPER TERMS") { browse(context, "$WEB_URL/dev-terms") }
        }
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
fun AdminDashboard(back: () -> Unit, go: (String) -> Unit) {
    val apps = load(Unit) { fetch { allApps() } }
    val users = load(Unit) { fetch { users() } }
    val action = rememberAction()
    val reload = { apps.reload(); users.reload() }

    Page("Admin", back) {
        val allApps = apps.data
        val allUsers = users.data
        if (allApps == null || allUsers == null) {
            val error = apps.error ?: users.error
            if (error == null) Text("Loading…", color = Muted) else Empty(error, "RETRY", reload)
            return@Page
        }
        val waiting = allApps.filter { it.status != "live" }
        val applicants = allUsers.filter { it.hasAppliedForDeveloperAccount }

        SectionLabel("Overview")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Users", "${allUsers.size}", Modifier.weight(1f))
            Stat("Developers", "${allUsers.count { it.role == "developer" }}", Modifier.weight(1f))
            Stat("Disabled", "${allUsers.count { it.status == "disabled" }}", Modifier.weight(1f), Danger)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Live apps", "${allApps.size - waiting.size}", Modifier.weight(1f), Good)
            Stat("Waiting", "${waiting.size}", Modifier.weight(1f), Accent)
            Stat("Downloads", "${allApps.sumOf { it.downloadCount }}", Modifier.weight(1f))
        }
        MenuRow(Icons.Rounded.Group, "Manage users", "${allUsers.size} accounts") { go("admin-users") }
        MenuRow(Icons.Rounded.Apps, "Manage apps", "${allApps.size} submissions") { go("admin-apps") }

        SectionLabel("Apps waiting for review (${waiting.size})")
        if (waiting.isEmpty()) Text("Nothing to review.", color = Muted, fontSize = 12.sp)
        waiting.forEach { app -> ManagedApp(app, true, { go("app/${app._id}") }, reload) }

        SectionLabel("Developer requests (${applicants.size})")
        if (applicants.isEmpty()) Text("No pending requests.", color = Muted, fontSize = 12.sp)
        applicants.forEach { applicant ->
            Panel {
                Text(applicant.name, fontWeight = FontWeight.Bold)
                Text("${applicant.email} · ${applicant.githubUserName}", color = Muted, fontSize = 11.sp)
                PrimaryButton("APPROVE", enabled = !action.busy) {
                    action.start { send { approveDeveloper(applicant._id) }; reload() }
                }
            }
        }
    }
}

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
