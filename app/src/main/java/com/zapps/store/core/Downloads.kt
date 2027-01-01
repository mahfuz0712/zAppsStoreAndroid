package com.zapps.store.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.zapps.store.BuildConfig
import com.zapps.store.data.Api
import com.zapps.store.data.ApiException
import com.zapps.store.data.readableMessage
import com.zapps.store.data.send
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.File

enum class DownloadStatus { RUNNING, DONE, FAILED }

data class Download(
    val key: String,
    val appId: String,
    val tag: String,
    val name: String,
    val total: Long,
    val received: Long = 0,
    val status: DownloadStatus = DownloadStatus.RUNNING,
    val error: String = "",
    val file: File? = null
) {
    val percent: Int get() = if (total > 0) (received * 100 / total).toInt().coerceIn(0, 100) else 0
    val isApk: Boolean get() = name.endsWith(".apk", ignoreCase = true)
}

object Downloads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val state = MutableStateFlow<List<Download>>(emptyList())
    val items: StateFlow<List<Download>> = state
    private val jobs = mutableMapOf<String, Pair<Job, Call>>()

    private fun folder(context: Context) = File(context.cacheDir, "downloads")

    /** Removes files left over from earlier sessions. */
    fun cleanUp(context: Context) {
        val old = System.currentTimeMillis() - 24 * 60 * 60 * 1000
        folder(context).listFiles()?.filter { it.lastModified() < old }?.forEach { it.deleteRecursively() }
    }

    fun start(context: Context, appId: String, tag: String, name: String, size: Long) {
        val app = context.applicationContext
        if (state.value.any { it.appId == appId && it.tag == tag && it.name == name && it.status == DownloadStatus.RUNNING }) return
        val key = "$appId-${System.currentTimeMillis()}"
        val url = BuildConfig.API_BASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("apps/$appId/download")
            .addQueryParameter("tag", tag)
            .addQueryParameter("name", name)
            .build()
        val call = Api.client.newCall(Request.Builder().url(url).build())
        state.update { list -> list.filterNot { it.appId == appId && it.name == name } + Download(key, appId, tag, name, size) }

        val job = scope.launch {
            val directory = File(folder(app), key)
            try {
                directory.mkdirs()
                // Only the last path segment is used, so a release name cannot leave the folder.
                val target = File(directory, File(name).name)
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw ApiException(
                            when (response.code) {
                                401 -> "Please sign in to download this app."
                                403 -> "Buy this app to download it."
                                404 -> "This file is no longer available."
                                else -> "Download failed (HTTP ${response.code})."
                            }
                        )
                    }
                    response.body.byteStream().use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var received = 0L
                            var shownAt = 0L
                            while (true) {
                                ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                received += count
                                if (System.currentTimeMillis() - shownAt > 150) {
                                    shownAt = System.currentTimeMillis()
                                    change(key) { it.copy(received = received) }
                                }
                            }
                            if (size > 0 && received != size) throw ApiException("The download was interrupted.")
                        }
                    }
                }
                if (name.endsWith(".apk", ignoreCase = true)) {
                    Installed.archivePackageName(app.packageManager, target.path)?.let { Installed.remember(app, appId, it) }
                }
                change(key) { it.copy(received = target.length(), status = DownloadStatus.DONE, file = target) }
                runCatching { send { trackDownload(appId) } }
            } catch (error: CancellationException) {
                directory.deleteRecursively()
                throw error
            } catch (error: Exception) {
                directory.deleteRecursively()
                change(key) { it.copy(status = DownloadStatus.FAILED, error = error.readableMessage()) }
            }
        }
        jobs[key] = job to call
    }

    private fun change(key: String, transform: (Download) -> Download) {
        state.update { list -> list.map { if (it.key == key) transform(it) else it } }
    }

    fun dismiss(key: String) {
        jobs.remove(key)?.let { (job, call) ->
            job.cancel()
            call.cancel()
        }
        state.update { list -> list.filterNot { it.key == key } }
    }

    /** Opens the system installer, first asking for permission when Android requires it. */
    fun install(context: Context, file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}
