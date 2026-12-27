package com.zapps.store.data.repository

import com.google.gson.JsonParseException
import com.zapps.store.data.model.StoreApp
import com.zapps.store.data.remote.StoreApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class StoreRepository(private val api: StoreApi) {
    suspend fun getApps(): Result<List<StoreApp>> = requestCatalog {
        api.getApps()
    }

    suspend fun getGames(): Result<List<StoreApp>> = requestCatalog {
        api.getGames()
    }

    private suspend fun requestCatalog(
        request: suspend () -> com.zapps.store.data.model.ApiEnvelope<List<StoreApp>>
    ): Result<List<StoreApp>> = try {
        val response = retryNetworkRequest(request)
        if (!response.success) {
            Result.failure(IllegalStateException(response.message ?: "The Store API rejected the request."))
        } else {
            Result.success(response.data.orEmpty())
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(IllegalStateException(error.toStoreMessage(), error))
    }

    private suspend fun <T> retryNetworkRequest(request: suspend () -> T): T {
        var lastError: IOException? = null
        repeat(3) { attempt ->
            try {
                return request()
            } catch (error: IOException) {
                lastError = error
                if (attempt < 2) delay(1_500L * (attempt + 1))
            }
        }
        throw lastError ?: IOException("Network request failed.")
    }

    private fun Throwable.toStoreMessage(): String = when (this) {
        is HttpException -> "zApps Store API returned HTTP ${code()}. Please retry."
        is SocketTimeoutException -> "zApps Store is taking too long to respond. The server may be waking up; please retry."
        is UnknownHostException -> "Cannot reach zApps Store. Check your internet connection and try again."
        is SSLException -> "A secure connection to zApps Store could not be established."
        is JsonParseException -> "zApps Store returned an unreadable response. Please try again later."
        is IOException -> message?.takeIf { it.isNotBlank() } ?: "A network error interrupted the connection to zApps Store."
        else -> message?.takeIf { it.isNotBlank() } ?: "Unable to load the Store catalog (${this::class.java.simpleName})."
    }
}
