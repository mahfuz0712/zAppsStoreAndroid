package com.zapps.store.data.remote

import android.content.Context
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

private class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs = context.getSharedPreferences("zapps_http_cookies", Context.MODE_PRIVATE)

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val editor = prefs.edit()
        cookies.forEach { cookie ->
            editor.putString(cookie.name, cookie.toString())
            editor.putLong("${cookie.name}_expires", cookie.expiresAt)
        }
        editor.apply()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val result = mutableListOf<Cookie>()
        val editor = prefs.edit()
        prefs.all.forEach { (key, value) ->
            if (key.endsWith("_expires") || value !is String) return@forEach
            val cookie = Cookie.parse(url, value)
            if (cookie == null || cookie.expiresAt <= System.currentTimeMillis()) {
                editor.remove(key).remove("${key}_expires")
            } else if (cookie.matches(url)) {
                result += cookie
            }
        }
        editor.apply()
        return result
    }
}

object ApiClient {
    @Volatile private var initialized = false
    @Volatile private var accessToken: String? = null
    private lateinit var appContext: Context

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            accessToken = appContext.getSharedPreferences("zapps_auth", Context.MODE_PRIVATE)
                .getString("access_token", null)
            initialized = true
        }
    }

    fun saveAccessToken(token: String) {
        accessToken = token
        appContext.getSharedPreferences("zapps_auth", Context.MODE_PRIVATE)
            .edit().putString("access_token", token).apply()
    }

    fun clearSession() {
        accessToken = null
        appContext.getSharedPreferences("zapps_auth", Context.MODE_PRIVATE)
            .edit().remove("access_token").apply()
        appContext.getSharedPreferences("zapps_http_cookies", Context.MODE_PRIVATE).edit().clear().apply()
    }

    private val logging = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
        else HttpLoggingInterceptor.Level.NONE
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .cookieJar(object : CookieJar {
                private val delegate by lazy { PersistentCookieJar(appContext) }
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = delegate.saveFromResponse(url, cookies)
                override fun loadForRequest(url: HttpUrl): List<Cookie> = delegate.loadForRequest(url)
            })
            .addInterceptor { chain ->
                val request = chain.request().newBuilder().apply {
                    accessToken?.takeIf { it.isNotBlank() }?.let { header("Authorization", "Bearer $it") }
                }.build()
                chain.proceed(request)
            }
            .addInterceptor(logging)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val storeApi: StoreApi by lazy { retrofit.create(StoreApi::class.java) }
    val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    val accountApi: AccountApi by lazy { retrofit.create(AccountApi::class.java) }
}
