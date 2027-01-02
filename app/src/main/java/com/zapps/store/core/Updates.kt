package com.zapps.store.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zapps.store.MainActivity
import com.zapps.store.R
import com.zapps.store.data.Api
import com.zapps.store.data.fetch
import com.zapps.store.data.retrying
import java.util.concurrent.TimeUnit

const val EXTRA_DESTINATION = "destination"
internal const val UPDATES_CHANNEL = "app_updates"
internal const val ACCOUNT_CHANNEL = "account"

object Notifications {
    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(UPDATES_CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        manager.createNotificationChannel(
            NotificationChannel(ACCOUNT_CHANNEL, "Account activity", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    @Suppress("MissingPermission")
    fun show(context: Context, id: Int, channel: String, title: String, text: String, destination: String) {
        if (!allowed(context)) return
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_DESTINATION, destination)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

/** Looks for newer versions of installed apps and for unread account notifications. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val seen = context.getSharedPreferences("zapps_notified", Context.MODE_PRIVATE)

        val catalog = runCatching { retrying { fetch { apps() } } }.getOrElse { return Result.retry() }
        val installed = Installed.match(context, catalog)
        Push.follow(context, installed.map { it.app._id }.toSet())
        Push.register()
        // Without permission nothing can be shown, so nothing is marked as seen.
        if (!Notifications.allowed(context)) return Result.success()
        val updates = installed.filter { it.hasUpdate }
        val fresh = updates.filter { seen.getString(it.app._id, "") != it.app.latestVersion }
        if (fresh.isNotEmpty()) {
            Notifications.show(
                context, 1, UPDATES_CHANNEL,
                if (updates.size == 1) "Update available" else "${updates.size} updates available",
                updates.joinToString { "${it.app.name} ${it.app.latestVersion}" },
                "myapps"
            )
            seen.edit().apply { fresh.forEach { putString(it.app._id, it.app.latestVersion) } }.apply()
        }

        if (Api.accessToken.isNotBlank()) {
            runCatching {
                if (!fetch { me() }.pushNotificationsEnabled) return@runCatching
                val shown = seen.getStringSet("account", emptySet()).orEmpty()
                val unread = fetch { notifications() }.filterNot { it.read }
                unread.filterNot { it._id in shown }.take(5).forEach {
                    Notifications.show(context, it._id.hashCode(), ACCOUNT_CHANNEL, it.title, it.message, "alerts")
                }
                seen.edit().putStringSet("account", unread.map { it._id }.toSet()).apply()
            }
        }
        return Result.success()
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val work = WorkManager.getInstance(context)
            work.enqueueUniquePeriodicWork(
                "update-check", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).setConstraints(online).build()
            )
            checkNow(context)
        }

        fun checkNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "update-check-now", ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(online).build()
            )
        }
    }
}
