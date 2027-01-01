package com.zapps.store.core

import com.zapps.store.data.ReleaseAsset

private fun parts(version: String): List<Int> =
    version.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        .split('.').map { piece -> piece.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

fun isNewerVersion(candidate: String, installed: String): Boolean {
    if (candidate.isBlank() || installed.isBlank()) return false
    val a = parts(candidate)
    val b = parts(installed)
    for (i in 0 until maxOf(a.size, b.size)) {
        val difference = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
        if (difference != 0) return difference > 0
    }
    return false
}

private val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

private fun abiOf(name: String): String? {
    val lower = name.lowercase()
    return knownAbis.firstOrNull { lower.contains(it) }
}

/** The APK that fits this device best, or null when the release has none. */
fun bestApk(assets: List<ReleaseAsset>, deviceAbis: List<String>): ReleaseAsset? {
    val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
    for (abi in deviceAbis) {
        apks.firstOrNull { abiOf(it.name) == abi }?.let { return it }
    }
    return apks.firstOrNull { abiOf(it.name) == null }
}

fun platformLabel(fileName: String): String = when (val ext = fileName.substringAfterLast('.', "").lowercase()) {
    "apk", "aab" -> "Android"
    "exe", "msi" -> "Windows"
    "dmg", "pkg" -> "macOS"
    "deb", "rpm", "appimage" -> "Linux"
    "ipa" -> "iOS"
    else -> ext.uppercase()
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
