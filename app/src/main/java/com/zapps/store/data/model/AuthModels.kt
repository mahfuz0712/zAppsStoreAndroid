package com.zapps.store.data.model

data class AuthResult(
    val accessToken: String? = null,
    val tempToken: String? = null,
    val requiresTwoFA: Boolean = false
)

data class UserProfile(
    val _id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "user",
    val status: String = "enabled",
    val hasAppliedForDeveloperAccount: Boolean = false,
    val devStatus: String? = null,
    val twoFactorEnabled: Boolean = false
)

data class DeveloperStats(
    val totalApps: Int = 0,
    val liveApps: Int = 0,
    val totalDownloads: Long = 0,
    val repositories: Int = 0
)
