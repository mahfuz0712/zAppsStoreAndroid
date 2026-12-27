package com.zapps.store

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 10, 16)
        window.navigationBarColor = android.graphics.Color.rgb(5, 10, 16)
        setContent {
            MaterialTheme {
                Surface(color = VoidBlack, modifier = Modifier.fillMaxSize()) {
                    StoreHome()
                }
            }
        }
    }
}

@Composable
private fun StoreHome() {
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<StoreApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadApps() {
        scope.launch {
            loading = true
            error = null
            val result = withContext(Dispatchers.IO) {
                StoreRepository(ApiClient.storeApi).getApps()
            }
            result.onSuccess { apps = it }
                .onFailure { error = it.message ?: "Could not connect to zApps Store." }
            loading = false
        }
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
            Box(Modifier.size(42.dp).background(Panel, CutCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = ElectricBlue)
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("DISCOVER", color = Muted, fontSize = 10.sp, letterSpacing = 2.5.sp)
            Text("Find your next app.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().background(Panel, CutCornerShape(8.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = ElectricBlue)
                Column(Modifier.padding(start = 12.dp)) {
                    Text("THE zAPPS NETWORK", color = ElectricBlue, fontSize = 9.sp, letterSpacing = 1.5.sp)
                    Text("Apps and games, in one place.", color = Color.White, fontSize = 13.sp)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("POPULAR APPLICATIONS", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.weight(1f))
            Text("LIVE CATALOG", color = ElectricBlue, fontSize = 9.sp)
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
            apps.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("No published apps yet.", color = Muted)
            }
            else -> LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(apps, key = { it._id }) { app -> AppRow(app) }
            }
        }

        Row(
            Modifier.fillMaxWidth().background(Panel).padding(horizontal = 28.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomItem(Icons.Rounded.Explore, "DISCOVER", true)
            BottomItem(Icons.Rounded.Apps, "CATEGORIES", false)
            BottomItem(Icons.Rounded.Download, "DOWNLOADS", false)
        }
    }
}

@Composable
private fun AppRow(app: StoreApp) {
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
            Text("${app.version}  •  ${app.category}", color = ElectricBlue, fontSize = 9.sp)
        }
        Text(if (app.isPaid) "${app.currency} ${app.price}" else "GET", color = ElectricBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BottomItem(icon: ImageVector, label: String, selected: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = if (selected) ElectricBlue else Muted, modifier = Modifier.size(20.dp))
        Text(label, color = if (selected) ElectricBlue else Muted, fontSize = 8.sp, letterSpacing = 0.8.sp)
    }
}
