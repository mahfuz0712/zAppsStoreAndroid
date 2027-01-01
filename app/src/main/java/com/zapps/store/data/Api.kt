package com.zapps.store.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.TypeAdapter
import com.google.gson.TypeAdapterFactory
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import com.zapps.store.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String, val status: Int = 0) : Exception(message)

/** Drops JSON nulls so that the Kotlin default values apply instead. */
private object NullStrippingFactory : TypeAdapterFactory {
    override fun <T> create(gson: Gson, type: TypeToken<T>): TypeAdapter<T>? {
        if (!type.rawType.name.startsWith("com.zapps.store.data")) return null
        val delegate = gson.getDelegateAdapter(this, type)
        val elements = gson.getAdapter(JsonElement::class.java)
        return object : TypeAdapter<T>() {
            override fun write(out: JsonWriter, value: T) = delegate.write(out, value)
            override fun read(reader: JsonReader): T = delegate.fromJsonTree(strip(elements.read(reader)))
        }
    }

    private fun strip(element: JsonElement): JsonElement {
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            obj.entrySet().filter { it.value.isJsonNull }.map { it.key }.forEach { obj.remove(it) }
        }
        return element
    }
}

/** Keeps the refresh cookie across app restarts. */
private class PersistentCookieJar(private val prefs: SharedPreferences) : CookieJar {
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val editor = prefs.edit()
        cookies.forEach { editor.putString(it.name, it.toString()) }
        editor.apply()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        prefs.all.values.filterIsInstance<String>()
            .mapNotNull { Cookie.parse(url, it) }
            .filter { it.expiresAt > System.currentTimeMillis() && it.matches(url) }
}

object Api {
    private lateinit var tokens: SharedPreferences
    private lateinit var cookies: SharedPreferences
    @Volatile var accessToken: String = ""
        private set

    /** Called when the server no longer accepts this session. */
    var onSessionExpired: () -> Unit = {}

    fun initialize(context: Context) {
        tokens = context.getSharedPreferences("zapps_auth", Context.MODE_PRIVATE)
        cookies = context.getSharedPreferences("zapps_http_cookies", Context.MODE_PRIVATE)
        accessToken = tokens.getString("access_token", "").orEmpty()
    }

    fun saveToken(token: String) {
        accessToken = token
        tokens.edit().putString("access_token", token).apply()
    }

    fun clear() {
        accessToken = ""
        tokens.edit().remove("access_token").apply()
        cookies.edit().clear().apply()
    }

    private val jar by lazy { PersistentCookieJar(cookies) }

    private val plainClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = jar.saveFromResponse(url, cookies)
                override fun loadForRequest(url: HttpUrl) = jar.loadForRequest(url)
            })
            .build()
    }

    val client: OkHttpClient by lazy {
        plainClient.newBuilder()
            .addInterceptor { chain ->
                val request = chain.request()
                val token = accessToken
                chain.proceed(
                    if (token.isBlank()) request
                    else request.newBuilder().header("Authorization", "Bearer $token").build()
                )
            }
            .authenticator { _, response -> retryWithFreshToken(response) }
            .build()
    }

    private fun retryWithFreshToken(response: Response): Request? {
        val sent = response.request.header("Authorization") ?: return null
        if (response.priorResponse != null) return null
        if (response.request.url.encodedPath.startsWith("/auth/verify")) return null
        synchronized(this) {
            // Another request may have refreshed while this one was waiting.
            if (accessToken.isNotBlank() && sent != "Bearer $accessToken") {
                return response.request.newBuilder().header("Authorization", "Bearer $accessToken").build()
            }
            val refresh = Request.Builder()
                .url(BuildConfig.API_BASE_URL.toHttpUrl().resolve("auth/refresh")!!)
                .post(ByteArray(0).toRequestBody())
                .build()
            plainClient.newCall(refresh).execute().use { result ->
                if (result.isSuccessful) {
                    val token = runCatching {
                        JsonParser.parseString(result.body.string()).asJsonObject
                            .getAsJsonObject("data").get("accessToken").asString
                    }.getOrNull() ?: return null
                    saveToken(token)
                    return response.request.newBuilder().header("Authorization", "Bearer $token").build()
                }
                if (result.code != 401) return null
            }
            clear()
            onSessionExpired()
            return response.request.newBuilder().removeHeader("Authorization").build()
        }
    }

    val service: StoreService by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(
                GsonConverterFactory.create(GsonBuilder().registerTypeAdapterFactory(NullStrippingFactory).create())
            )
            .build()
            .create(StoreService::class.java)
    }
}

fun Throwable.readableMessage(): String = when (this) {
    is ApiException -> message.orEmpty()
    is java.net.UnknownHostException -> "Cannot reach zApps Store. Check your internet connection."
    is java.net.SocketTimeoutException -> "The server is taking too long. It may be waking up, please retry."
    is IOException -> "Network error. Please retry."
    else -> message ?: "Something went wrong."
}

private fun HttpException.toApiException(): ApiException {
    val message = runCatching {
        JsonParser.parseString(response()?.errorBody()?.string()).asJsonObject.get("message").asString
    }.getOrNull()
    return ApiException(message ?: "Request failed (HTTP ${code()})", code())
}

/** Runs a request whose result matters. */
suspend fun <T> fetch(request: suspend StoreService.() -> ApiEnvelope<T>): T = try {
    val envelope = Api.service.request()
    envelope.data ?: throw ApiException(envelope.message ?: "The server sent no data.")
} catch (error: HttpException) {
    throw error.toApiException()
}

/** Runs a request where only success or failure matters. Returns the server message. */
suspend fun send(request: suspend StoreService.() -> ApiEnvelope<*>): String = try {
    val envelope = Api.service.request()
    if (!envelope.success) throw ApiException(envelope.message ?: "Request failed.")
    envelope.message.orEmpty()
} catch (error: HttpException) {
    throw error.toApiException()
}

/** For safe reads: the free server sleeps, so the first attempts may fail. */
suspend fun <T> retrying(block: suspend () -> T): T {
    repeat(2) { attempt ->
        try {
            return block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            delay(2_000L * (attempt + 1))
        }
    }
    return block()
}
