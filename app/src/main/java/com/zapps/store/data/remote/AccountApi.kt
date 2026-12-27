package com.zapps.store.data.remote

import com.zapps.store.data.model.ApiEnvelope
import com.zapps.store.data.model.DeveloperStats
import com.zapps.store.data.model.StoreApp
import com.zapps.store.data.model.UserProfile
import retrofit2.http.GET

interface AccountApi {
    @GET("apps/dev/stats")
    suspend fun getDeveloperStats(): ApiEnvelope<DeveloperStats>

    @GET("apps/my-apps")
    suspend fun getMyApps(): ApiEnvelope<List<StoreApp>>

    @GET("users/get-all-users")
    suspend fun getAllUsers(): ApiEnvelope<List<UserProfile>>

    @GET("apps/admin/all")
    suspend fun getAllAppsAdmin(): ApiEnvelope<List<StoreApp>>

    @GET("users/liked-apps")
    suspend fun getLikedApps(): ApiEnvelope<List<StoreApp>>
}
