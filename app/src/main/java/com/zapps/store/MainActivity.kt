package com.zapps.store

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.zapps.store.data.model.StoreApp
import com.zapps.store.data.remote.ApiClient
import com.zapps.store.data.repository.StoreRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val VoidBlack = Color(0xFF050A10)
private val Panel = Color(0xFF0B1622)
private val ElectricBlue = Color(0xFF20BFFF)
private val Muted = Color(0xFF8DA5B8)

private enum class StoreTab(val label: String) {
    DISCOVER("DISCOVER"), INSTALLED("INSTALLED"), UPDATES("UPDATES")
}

private data class InstalledVersion(val packageName: String, val versionName: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 10, 16)
        window.navigationBarColor = android.graphics.Color.rgb(5, 10, 16)
        ApiClient.initialize(applicationContext)
        setContent {
            MaterialTheme {
                Surface(color = VoidBlack, modifier = Modifier.fillMaxSize()) {
                    StoreAppRoot(packageManager)
                }
            }
        }
    }
}

@Composable
private fun StoreAppRoot(packageManager: PackageManager) {
    var screen by remember { mutableStateOf("store") }
    var user by remember { mutableStateOf<com.zapps.store.data.model.UserProfile?>(null) }
    val accountScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (ApiClient.hasAccessToken()) {
            runCatching {
                val refreshed = ApiClient.authApi.refresh().data?.accessToken
                if (!refreshed.isNullOrBlank()) ApiClient.saveAccessToken(refreshed)
                ApiClient.authApi.getMe().data
            }.onSuccess { profile -> user = profile; if (profile != null) screen = "dashboard" }
                .onFailure { ApiClient.clearSession() }
        }
    }
    when (screen) {
        "signin" -> SignInScreen(onSignedIn = { user = it; screen = "dashboard" }, onSignUp = { screen = "signup" }, onBack = { screen = "store" })
        "signup" -> SignUpScreen(onComplete = { screen = "signin" }, onSignIn = { screen = "signin" }, onBack = { screen = "store" })
        "dashboard" -> if (user != null) RoleDashboardScreen(user!!, onStore = { screen = "store" }, onSignOut = {
            accountScope.launch { runCatching { ApiClient.authApi.signOut() }; ApiClient.clearSession(); user = null; screen = "store" }
        }) else SignInScreen(onSignedIn = { user = it; screen = "dashboard" }, onSignUp = { screen = "signup" }, onBack = { screen = "store" })
        else -> StoreHome(packageManager, onAccountClick = { screen = if (user == null) "signin" else "dashboard" })
    }
}

@Composable
private fun StoreHome(packageManager: PackageManager, onAccountClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<StoreApp>>(emptyList()) }
    var installed by remember { mutableStateOf<Map<String, InstalledVersion>>(emptyMap()) }
    var selectedTab by remember { mutableStateOf(StoreTab.DISCOVER) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun scanInstalled(catalog: List<StoreApp>) {
        installed = catalog.mapNotNull { app ->
            val packageName = app.packageName.trim()
            if (packageName.isBlank()) return@mapNotNull null
            runCatching {
                val info = packageManager.getPackageInfo(packageName, 0)
                packageName to InstalledVersion(packageName, info.versionName.orEmpty())
            }.getOrNull()
        }.toMap()
    }

    fun loadApps() {
        scope.launch {
            loading = true
            error = null
            val result = withContext(Dispatchers.IO) {
                StoreRepository(ApiClient.storeApi).getApps()
            }
            result.onSuccess {
                apps = it
                scanInstalled(it)
            }.onFailure { error = it.message ?: "Could not connect to zApps Store." }
            loading = false
        }
    }

    val installedApps = remember(apps, installed) {
        apps.filter { it.packageName.isNotBlank() && installed.containsKey(it.packageName) }
    }
    val updateApps = remember(installedApps, installed) {
        installedApps.filter { app ->
            val current = installed[app.packageName]?.versionName.orEmpty()
            isNewerVersion(app.version, current)
        }
    }
    val visibleApps = when (selectedTab) {
        StoreTab.DISCOVER -> apps
        StoreTab.INSTALLED -> installedApps
        StoreTab.UPDATES -> updateApps
    }

    LaunchedEffect(Unit) { loadApps() }

    Column(Modifier.fillMaxSize().background(VoidBlack)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("zApps", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
                Text("APPLICATION NETWORK  /  01", color = ElectricBlue, fontSize = 9.sp, letterSpacing = 2.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(42.dp).background(Panel, CutCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = ElectricBlue)
                }
                TextButton(onClick = onAccountClick) { Text("ACCOUNT", color = ElectricBlue, fontSize = 10.sp) }
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(selectedTab.label, color = Muted, fontSize = 10.sp, letterSpacing = 2.5.sp)
            Text(
                when (selectedTab) {
                    StoreTab.DISCOVER -> "Find your next app."
                    StoreTab.INSTALLED -> "Your installed apps."
                    StoreTab.UPDATES -> "Updates ready to install."
                },
                color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().background(Panel, CutCornerShape(8.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (selectedTab == StoreTab.UPDATES) Icons.Rounded.SystemUpdate else Icons.Rounded.Explore,
                    contentDescription = null, tint = ElectricBlue
                )
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        when (selectedTab) {
                            StoreTab.DISCOVER -> "THE zAPPS NETWORK"
                            StoreTab.INSTALLED -> "${installedApps.size} INSTALLED"
                            StoreTab.UPDATES -> "${updateApps.size} UPDATES AVAILABLE"
                        },
                        color = ElectricBlue, fontSize = 9.sp, letterSpacing = 1.5.sp
                    )
                    Text(
                        when (selectedTab) {
                            StoreTab.DISCOVER -> "Apps and games, in one place."
                            StoreTab.INSTALLED -> "Apps matched by Android package ID."
                            StoreTab.UPDATES -> "Newer Store versions than your device."
                        },
                        color = Color.White, fontSize = 13.sp
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                when (selectedTab) {
                    StoreTab.DISCOVER -> "POPULAR APPLICATIONS"
                    StoreTab.INSTALLED -> "INSTALLED APPLICATIONS"
                    StoreTab.UPDATES -> "AVAILABLE UPDATES"
                },
                color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp
            )
            Spacer(Modifier.weight(1f))
            Text(if (loading) "SYNCING" else "${visibleApps.size} ITEMS", color = ElectricBlue, fontSize = 9.sp)
        }

        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricBlue)
            }
            error != null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Connection unavailable", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(error.orEmpty(), color = Muted, modifier = Modifier.padding(16.dp))
                    TextButton(onClick = ::loadApps) { Text("RETRY", color = ElectricBlue) }
                }
            }
            visibleApps.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (selectedTab) {
                            StoreTab.DISCOVER -> "No published apps yet."
                            StoreTab.INSTALLED -> "No matching installed apps."
                            StoreTab.UPDATES -> "All caught up. No updates available."
                        }, color = Muted
                    )
                    if (selectedTab != StoreTab.DISCOVER) {
                        Text("Only apps with a matching package ID can be detected.", color = Muted, fontSize = 10.sp)
                    }
                }
            }
            else -> LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleApps, key = { it._id }) { app ->
                    AppRow(app, installed[app.packageName], selectedTab == StoreTab.UPDATES)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().background(Panel).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomItem(Icons.Rounded.Explore, StoreTab.DISCOVER, selectedTab) { selectedTab = it }
            BottomItem(Icons.Rounded.Apps, StoreTab.INSTALLED, selectedTab) { selectedTab = it }
            BottomItem(Icons.Rounded.SystemUpdate, StoreTab.UPDATES, selectedTab) { selectedTab = it }
        }
    }
}

@Composable
private fun AppRow(app: StoreApp, installed: InstalledVersion?, updateAvailable: Boolean) {
    Row(
        Modifier.fillMaxWidth().background(Panel, CutCornerShape(8.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = app.icon.takeIf { it.isNotBlank() },
            contentDescription = app.name,
            modifier = Modifier.size(54.dp).background(Color(0xFF142536), CutCornerShape(8.dp))
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(app.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(app.description.ifBlank { app.category }, color = Muted, fontSize = 11.sp, maxLines = 2)
            Spacer(Modifier.height(5.dp))
            Text(
                if (installed != null) "INSTALLED ${installed.versionName}  •  STORE ${app.version}"
                else "${app.version}  •  ${app.category}",
                color = ElectricBlue, fontSize = 9.sp
            )
        }
        Text(
            when {
                updateAvailable -> "UPDATE"
                installed != null -> "OPEN"
                app.isPaid -> "${app.currency} ${app.price}"
                else -> "GET"
            },
            color = ElectricBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun BottomItem(
    icon: ImageVector,
    tab: StoreTab,
    selected: StoreTab,
    onSelect: (StoreTab) -> Unit
) {
    TextButton(onClick = { onSelect(tab) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = tab.label, tint = if (selected == tab) ElectricBlue else Muted, modifier = Modifier.size(20.dp))
            Text(tab.label, color = if (selected == tab) ElectricBlue else Muted, fontSize = 8.sp, letterSpacing = 0.5.sp)
        }
    }
}

private fun isNewerVersion(storeVersion: String, installedVersion: String): Boolean {
    fun parts(value: String): List<Long>? {
        val normalized = value.trim().removePrefix("v").removePrefix("V")
        if (!normalized.matches(Regex("\\d+(\\.\\d+)*"))) return null
        return normalized.split(".").mapNotNull { it.toLongOrNull() }.takeIf { it.size == normalized.split(".").size }
    }
    val store = parts(storeVersion) ?: return false
    val device = parts(installedVersion) ?: return false
    for (index in 0 until maxOf(store.size, device.size)) {
        val a = store.getOrElse(index) { 0L }
        val b = device.getOrElse(index) { 0L }
        if (a != b) return a > b
    }
    return false
}
