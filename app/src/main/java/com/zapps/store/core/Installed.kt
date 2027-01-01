package com.zapps.store.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.zapps.store.data.StoreApp

data class InstalledApp(val app: StoreApp, val packageName: String, val versionName: String) {
    val hasUpdate: Boolean get() = isNewerVersion(app.latestVersion, versionName)
}

object Installed {
    private fun records(context: Context) = context.getSharedPreferences("zapps_packages", Context.MODE_PRIVATE)

    /** Remembers which package a store app installs, for apps that do not declare one. */
    fun remember(context: Context, appId: String, packageName: String) {
        records(context).edit().putString(appId, packageName).apply()
    }

    /** Store apps that are present on this device. */
    @Suppress("DEPRECATION")
    fun match(context: Context, catalog: List<StoreApp>): List<InstalledApp> {
        val packages = context.packageManager.getInstalledPackages(0)
        // The server stores package names in lower case; Android keeps their real case.
        val byName = packages.associateBy { it.packageName.lowercase() }
        val remembered = records(context)
        return catalog.mapNotNull { app ->
            val name = app.packageName.ifBlank { remembered.getString(app._id, "").orEmpty() }
            val info = byName[name.lowercase()] ?: return@mapNotNull null
            InstalledApp(app, info.packageName, info.versionName.orEmpty())
        }
    }

    /** The installed version of one store app, or null when it is not on this device. */
    @Suppress("DEPRECATION")
    fun find(context: Context, appId: String, packageName: String): String? {
        val name = packageName.ifBlank { records(context).getString(appId, "").orEmpty() }
        return context.packageManager.getInstalledPackages(0)
            .firstOrNull { it.packageName.equals(name, ignoreCase = true) }?.versionName
    }

    fun open(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    fun uninstall(context: Context, packageName: String) {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun archivePackageName(packageManager: PackageManager, path: String): String? =
        packageManager.getPackageArchiveInfo(path, 0)?.packageName
}
