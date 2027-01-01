package com.zapps.store.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.google.gson.Gson
import com.zapps.store.BuildConfig
import com.zapps.store.data.Api
import com.zapps.store.data.ApiException
import com.zapps.store.data.User
import com.zapps.store.data.fetch
import com.zapps.store.data.send
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest
import java.security.SecureRandom

object Session {
    private val current = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = current

    private lateinit var app: Context

    private fun profile() = app.getSharedPreferences("zapps_profile", Context.MODE_PRIVATE)

    /** The saved profile is shown at once, so a slow or sleeping server never looks like a sign out. */
    fun initialize(context: Context) {
        app = context.applicationContext
        Api.onSessionExpired = { drop() }
        if (Api.accessToken.isNotBlank()) {
            current.value = profile().getString("user", null)
                ?.let { runCatching { Gson().fromJson(it, User::class.java) }.getOrNull() }
        }
    }

    /** Removing the account in Android settings signs the app out. */
    fun checkAccount() {
        if (current.value != null && profile().getBoolean("listed", false) && !Accounts.exists(app)) forget()
    }

    suspend fun load() {
        if (Api.accessToken.isBlank()) return
        val user = fetch { me() }
        // The session may have ended while the request was in flight.
        if (Api.accessToken.isBlank()) return
        current.value = user
        Accounts.add(app, user.email)
        profile().edit().putString("user", Gson().toJson(user)).putBoolean("listed", Accounts.exists(app)).apply()
        Push.register()
    }

    suspend fun complete(token: String) {
        if (token.isBlank()) throw ApiException("Sign in failed.")
        Api.saveToken(token)
        load()
    }

    suspend fun signOut(context: Context, everywhere: Boolean = false) {
        Push.unregister(context)
        // The device is signed out even if the server cannot be reached.
        if (everywhere) send { signOutEverywhere() } else runCatching { send { signOut() } }
        forget()
    }

    fun forget() {
        Api.clear()
        drop()
    }

    private fun drop() {
        current.value = null
        profile().edit().clear().apply()
        Accounts.removeAll(app)
    }

    // ── Google and GitHub sign in happen in the browser ─────────────────────
    private fun encode(bytes: ByteArray) =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    private fun oauthStore(context: Context) = context.getSharedPreferences("zapps_oauth", Context.MODE_PRIVATE)

    fun startProviderSignIn(context: Context, path: String) {
        val verifier = encode(ByteArray(32).also { SecureRandom().nextBytes(it) })
        oauthStore(context).edit().putString("verifier", verifier).apply()
        val challenge = encode(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        browse(context, "${BuildConfig.API_BASE_URL}auth/$path?client=app&challenge=$challenge")
    }

    suspend fun startGithubLink(context: Context) {
        val ticket = fetch { linkTicket() }.ticket
        browse(context, "${BuildConfig.API_BASE_URL}auth/github/link?ticket=${Uri.encode(ticket)}")
    }

    /** Handles zappsstore://auth/callback and returns a message for the user. */
    suspend fun handleCallback(context: Context, uri: Uri): String {
        uri.getQueryParameter("error")?.let { return "Could not connect: ${it.replace('_', ' ')}" }
        if (uri.getQueryParameter("github") == "connected") {
            load()
            return "GitHub connected"
        }
        val code = uri.getQueryParameter("code") ?: return ""
        val verifier = oauthStore(context).getString("verifier", null) ?: return ""
        oauthStore(context).edit().clear().apply()
        complete(fetch { exchangeCode(mapOf("code" to code, "verifier" to verifier)) }.accessToken)
        return "Signed in"
    }
}

fun browse(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
