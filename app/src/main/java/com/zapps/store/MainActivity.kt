package com.zapps.store

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.zapps.store.core.EXTRA_DESTINATION
import com.zapps.store.core.Notifications
import com.zapps.store.core.Session
import com.zapps.store.core.UpdateWorker
import com.zapps.store.data.readableMessage
import com.zapps.store.ui.StoreTheme
import com.zapps.store.ui.StoreUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val destination = MutableStateFlow<String?>(null)
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) UpdateWorker.checkNow(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
        if (savedInstanceState == null) {
            handle(intent)
            if (Build.VERSION.SDK_INT >= 33 && !Notifications.allowed(this)) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        setContent { StoreTheme { StoreUi(destination) } }
    }

    override fun onStart() {
        super.onStart()
        Session.checkAccount()
        lifecycleScope.launch { runCatching { Session.load() } }
    }

    // Newly installed or removed apps change which releases to listen for.
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) UpdateWorker.checkNow(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        intent.getStringExtra(EXTRA_DESTINATION)?.let {
            destination.value = it
            intent.removeExtra(EXTRA_DESTINATION)
        }
        val uri = intent.data?.takeIf { it.scheme == "zappsstore" } ?: return
        intent.data = null
        lifecycleScope.launch {
            val message = try {
                Session.handleCallback(applicationContext, uri)
            } catch (error: Exception) {
                error.readableMessage()
            }
            if (message.isNotBlank()) Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        }
    }
}
