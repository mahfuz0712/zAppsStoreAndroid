package com.zapps.store.data.remote

import com.zapps.store.data.model.ApiEnvelope
import com.zapps.store.data.model.StoreApp
import retrofit2.http.GET

interface StoreApi {
    @GET("apps/get-apps")
    suspend fun getApps(): ApiEnvelope<List<StoreApp>>

    @GET("apps/get-games")
    suspend fun getGames(): ApiEnvelope<List<StoreApp>>
}
