package com.zapps.store.data.model

data class ApiEnvelope<T>(
    val success: Boolean = false,
    val data: T? = null,
    val message: String? = null
)

data class StoreApp(
    val _id: String = "",
    val packageName: String = "",
    val name: String = "Unknown app",
    val description: String = "",
    val version: String = "",
    val category: String = "Apps",
    val icon: String = "",
    val screenshots: List<String> = emptyList(),
    val type: String = "app",
    val ageRating: String = "3+",
    val averageRating: Double = 0.0,
    val reviewCount: Int = 0,
    val downloadCount: Long = 0,
    val containsAds: Boolean = false,
    val isPaid: Boolean = false,
    val price: Double = 0.0,
    val currency: String = "BDT",
    val status: String = "live"
)
