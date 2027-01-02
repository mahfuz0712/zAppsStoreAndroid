package com.zapps.store.core

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.zapps.store.BuildConfig
import com.zapps.store.data.Api
import com.zapps.store.data.send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Instant notifications. Does nothing in a build without Firebase settings; the periodic check still runs. */
object Push {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ready = false

    fun initialize(context: Context) {
        if (BuildConfig.FIREBASE_APP_ID.isBlank()) return
        ready = runCatching {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                    .build()
            )
        }.isSuccess
    }

    private fun withToken(block: suspend (String) -> Unit) {
        if (!ready) return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            scope.launch { runCatching { block(token) } }
        }
    }

    /** Links this device to the signed in account. */
    fun register() = withToken { token ->
        if (Api.accessToken.isNotBlank()) send { registerDevice(mapOf("token" to token)) }
    }

    /** Must finish before the session is cleared, so it is not launched in the background. */
    suspend fun unregister(context: Context) {
        if (!ready) return
        val token = context.getSharedPreferences("zapps_push", Context.MODE_PRIVATE).getString("token", null) ?: return
        runCatching { send { removeDevice(mapOf("token" to token)) } }
    }

    fun remember(context: Context, token: String) {
        context.getSharedPreferences("zapps_push", Context.MODE_PRIVATE).edit().putString("token", token).apply()
    }

    /** Listens for releases of exactly the store apps installed on this device. */
    fun follow(context: Context, installedIds: Set<String>) {
        if (!ready) return
        val prefs = context.getSharedPreferences("zapps_push", Context.MODE_PRIVATE)
        val followed = prefs.getStringSet("topics", emptySet()).orEmpty()
        val messaging = FirebaseMessaging.getInstance()
        messaging.token.addOnSuccessListener { remember(context, it) }
        (installedIds - followed).forEach { messaging.subscribeToTopic("app-$it") }
        (followed - installedIds).forEach { messaging.unsubscribeFromTopic("app-$it") }
        prefs.edit().putStringSet("topics", installedIds).apply()
    }
}

class StoreMessagingService : FirebaseMessagingService() {
    @Deprecated("Replaced by Firebase installation ids in newer SDKs; the server still uses tokens.")
    override fun onNewToken(token: String) {
        Push.remember(this, token)
        Push.register()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        when (data["type"]) {
            "update" -> showUpdate(data)
            "account" -> showAccount(data)
        }
    }

    private fun showUpdate(data: Map<String, String>) {
        val appId = data["appId"] ?: return
        val version = data["version"] ?: return
        val installed = Installed.find(this, appId, data["packageName"].orEmpty()) ?: return
        if (!isNewerVersion(version, installed)) return
        val seen = getSharedPreferences("zapps_notified", Context.MODE_PRIVATE)
        if (seen.getString(appId, "") == version) return
        if (!Notifications.allowed(this)) return
        Notifications.show(this, appId.hashCode(), UPDATES_CHANNEL, "Update available", "${data["name"]} $version", "myapps")
        seen.edit().putString(appId, version).apply()
    }

    private fun showAccount(data: Map<String, String>) {
        val id = data["id"] ?: return
        // A message for an account that has since signed out here is ignored.
        if (Api.accessToken.isBlank() || !Notifications.allowed(this)) return
        val seen = getSharedPreferences("zapps_notified", Context.MODE_PRIVATE)
        val shown = seen.getStringSet("account", emptySet()).orEmpty()
        if (id in shown) return
        Notifications.show(this, id.hashCode(), ACCOUNT_CHANNEL, data["title"].orEmpty(), data["message"].orEmpty(), "alerts")
        seen.edit().putStringSet("account", shown + id).apply()
    }
}
