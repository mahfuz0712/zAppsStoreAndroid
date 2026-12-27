package com.zapps.store.data.repository

import com.zapps.store.data.model.StoreApp
import com.zapps.store.data.remote.StoreApi

class StoreRepository(private val api: StoreApi) {
    suspend fun getApps(): Result<List<StoreApp>> = runCatching {
        api.getApps().data ?: emptyList()
    }

    suspend fun getGames(): Result<List<StoreApp>> = runCatching {
        api.getGames().data ?: emptyList()
    }
}
