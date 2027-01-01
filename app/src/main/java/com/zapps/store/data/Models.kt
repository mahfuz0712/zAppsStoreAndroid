package com.zapps.store.data

import com.google.gson.JsonElement

data class ApiEnvelope<T>(val success: Boolean = false, val data: T? = null, val message: String? = null)

data class StoreApp(
    val _id: String = "",
    val packageName: String = "",
    val name: String = "Unknown app",
    val description: String = "",
    val version: String = "",
    val tagName: String = "",
    val releaseName: String = "",
    val category: String = "",
    val icon: String = "",
    val screenshots: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val type: String = "app",
    val status: String = "live",
    val ageRating: String = "3+",
    val averageRating: Double = 0.0,
    val reviewCount: Int = 0,
    val likeCount: Int = 0,
    val downloadCount: Long = 0,
    val containsAds: Boolean = false,
    val isPaid: Boolean = false,
    val price: Double = 0.0,
    val currency: String = "BDT",
    val githubRepoUrl: String = "",
    val githubUsername: String = "",
    val repoName: String = "",
    val downloadFiles: List<ReleaseAsset> = emptyList(),
    val createdAt: String = "",
    // A user object on public endpoints, a plain id on the developer's own list.
    val developer: JsonElement? = null
) {
    val latestVersion: String get() = tagName.ifBlank { version }
    val developerId: String
        get() = developer?.let {
            if (it.isJsonPrimitive) it.asString
            else it.asJsonObject.get("_id")?.asString
        }.orEmpty()
    val developerName: String
        get() = developer?.takeIf { it.isJsonObject }?.asJsonObject?.get("name")?.asString.orEmpty()
}

data class ReleaseAsset(
    val name: String = "",
    val size: Long = 0,
    val sizeFormatted: String = "",
    val downloadUrl: String = ""
)

data class Release(
    val tagName: String = "",
    val releaseName: String = "",
    val publishedAt: String = "",
    val assets: List<ReleaseAsset> = emptyList()
)

data class User(
    val _id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "user",
    val status: String = "enabled",
    val phone: String = "",
    val address: String = "",
    val bio: String = "",
    val avatar: String = "",
    val githubId: String = "",
    val githubUserName: String = "",
    val googleId: String = "",
    val likedApps: List<String> = emptyList(),
    val hasAppliedForDeveloperAccount: Boolean = false,
    val devStatus: String = "",
    val twoFactorEnabled: Boolean = false,
    val profileVisibility: Boolean = false,
    val emailNotificationsEnabled: Boolean = true,
    val pushNotificationsEnabled: Boolean = true,
    val securityAlertsEnabled: Boolean = true,
    val loginAlertsEnabled: Boolean = true,
    val marketingEmailsEnabled: Boolean = true,
    val weeklyDigestEnabled: Boolean = true,
    val createdAt: String = ""
) {
    val isAdmin get() = role == "admin"
    val isDeveloper get() = role == "developer" || role == "admin"
}

data class AuthResult(val accessToken: String = "", val tempToken: String = "", val requiresTwoFA: Boolean = false)
data class ResetToken(val resetToken: String = "")
data class LinkTicket(val ticket: String = "")

data class Reviewer(val _id: String = "", val name: String = "User", val avatar: String = "")

data class Review(
    val _id: String = "",
    val reviewer: Reviewer = Reviewer(),
    val rating: Int = 0,
    val title: String = "",
    val body: String = "",
    val edited: Boolean = false,
    val createdAt: String = "",
    val helpfulCount: Int = 0,
    val userFoundHelpful: Boolean = false
)

data class Pagination(val page: Int = 1, val pages: Int = 1, val total: Int = 0)
data class ReviewPage(val reviews: List<Review> = emptyList(), val pagination: Pagination = Pagination())
data class MyReview(val review: Review? = null)
data class ReviewSummary(
    val averageRating: Double = 0.0,
    val totalReviews: Int = 0,
    val distribution: Map<String, Int> = emptyMap()
)
data class HelpfulResult(val helpful: Boolean = false, val helpfulCount: Int = 0)
data class LikeResult(val liked: Boolean = false, val likeCount: Int = 0)

data class AppNotification(
    val _id: String = "",
    val type: String = "",
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val createdAt: String = ""
)

data class PaymentMethod(
    val _id: String = "",
    val type: String = "",
    val cardBrand: String = "",
    val cardLast4: String = "",
    val cardExpMonth: Int = 0,
    val cardExpYear: Int = 0,
    val cardHolderName: String = "",
    val mfsProvider: String = "",
    val mfsAccountNumber: String = "",
    val isDefault: Boolean = false
) {
    val label: String
        get() = if (type == "card") "${cardBrand.uppercase()} •••• $cardLast4"
        else "${mfsProvider.uppercase()} $mfsAccountNumber"
}

data class PurchaseApp(val _id: String = "", val name: String = "", val icon: String = "")
data class Purchase(
    val _id: String = "",
    val app: PurchaseApp? = null,
    val amount: Double = 0.0,
    val currency: String = "BDT",
    val status: String = "",
    val createdAt: String = ""
)
data class PurchaseStatus(val owned: Boolean = false)

data class DevStats(val totalApps: Int = 0, val liveApps: Int = 0, val totalDownloads: Long = 0, val repositories: Int = 0)
data class Repo(val name: String = "", val description: String = "", val language: String = "")

data class DeveloperProfile(
    val _id: String = "",
    val name: String = "",
    val bio: String = "",
    val avatar: String = "",
    val role: String = "",
    val githubUserName: String = "",
    val address: String = "",
    val joinedAt: String = "",
    val publishedApps: List<StoreApp> = emptyList()
)
