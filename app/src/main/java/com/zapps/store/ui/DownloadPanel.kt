package com.zapps.store.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zapps.store.core.Download
import com.zapps.store.core.DownloadStatus
import com.zapps.store.core.Downloads
import com.zapps.store.core.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The download frame in the middle of the screen, with a bar to reopen it when hidden. */
@Composable
fun DownloadOverlay(modifier: Modifier = Modifier) {
    val downloads by Downloads.items.collectAsState()
    var hidden by remember { mutableStateOf(setOf<String>()) }
    val context = LocalContext.current
    val message = LocalMessage.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf<Download?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val download = saving
        saving = null
        val file = download?.file
        if (uri != null && file != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
                }.isSuccess
            }
            message(if (saved) "Saved" else "Could not save the file")
        }
    }

    // The installer opens by itself once, as soon as an APK is ready.
    var launched by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(downloads) {
        downloads.firstOrNull { it.status == DownloadStatus.DONE && it.isApk && it.key !in launched }?.let {
            launched = launched + it.key
            it.file?.let { file -> runCatching { Downloads.install(context, file) } }
        }
    }

    val visible = downloads.lastOrNull { it.key !in hidden }
    if (visible != null) {
        Dialog(onDismissRequest = { hidden = hidden + visible.key }) {
            DownloadFrame(
                download = visible,
                onHide = { hidden = hidden + visible.key },
                onCancel = { Downloads.dismiss(visible.key) },
                onRetry = {
                    Downloads.dismiss(visible.key)
                    Downloads.start(context, visible.appId, visible.tag, visible.name, visible.total)
                },
                onInstall = { visible.file?.let { runCatching { Downloads.install(context, it) }.onFailure { message("Could not open the installer") } } },
                onSave = {
                    saving = visible
                    save.launch(visible.name)
                }
            )
        }
    } else if (downloads.isNotEmpty()) {
        Box(modifier.fillMaxWidth().padding(8.dp).clip(Cut).background(PanelColor).border(1.dp, Blue, Cut).clickable { hidden = emptySet() }.padding(12.dp)) {
            val running = downloads.count { it.status == DownloadStatus.RUNNING }
            Text(
                if (running > 0) "Downloading $running file(s) · ${downloads.last().percent}%" else "Downloads ready",
                color = Blue, fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DownloadFrame(
    download: Download,
    onHide: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onInstall: () -> Unit,
    onSave: () -> Unit
) {
    val shape = CutCornerShape(22.dp)
    val color = if (download.status == DownloadStatus.FAILED) Danger else Blue
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Black).border(2.dp, color, shape).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("${download.percent}%", color = color, fontSize = 52.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth().height(22.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val filled = download.percent * 40 / 100
            repeat(40) { Box(Modifier.weight(1f).fillMaxHeight().background(if (it < filled) color else Line)) }
        }
        Text(
            when (download.status) {
                DownloadStatus.RUNNING -> "DOWNLOADING ...."
                DownloadStatus.DONE -> "DOWNLOAD COMPLETE"
                DownloadStatus.FAILED -> "DOWNLOAD FAILED"
            },
            color = color, letterSpacing = 3.sp, fontWeight = FontWeight.Bold
        )
        Text(download.name, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            if (download.status == DownloadStatus.FAILED) download.error
            else "${formatBytes(download.received)} / ${formatBytes(download.total)}",
            color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when (download.status) {
                DownloadStatus.RUNNING -> {
                    SecondaryButton("HIDE", onClick = onHide)
                    SecondaryButton("CANCEL", danger = true, onClick = onCancel)
                }
                DownloadStatus.DONE -> {
                    if (download.isApk) PrimaryButton("INSTALL", onClick = onInstall)
                    SecondaryButton("SAVE", onClick = onSave)
                    SecondaryButton("CLOSE", onClick = onCancel)
                }
                DownloadStatus.FAILED -> {
                    PrimaryButton("RETRY", onClick = onRetry)
                    SecondaryButton("CLOSE", onClick = onCancel)
                }
            }
        }
    }
}
