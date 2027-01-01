package com.zapps.store

import com.google.gson.Gson
import com.zapps.store.core.bestApk
import com.zapps.store.core.isNewerVersion
import com.zapps.store.data.ReleaseAsset
import com.zapps.store.data.StoreApp
import com.zapps.store.data.StoreService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class StoreLogicTest {
    @Test fun versionsCompareByNumber() {
        assertTrue(isNewerVersion("1.10.0", "1.9.9"))
        assertTrue(isNewerVersion("v2.0.0", "1.9.0-debug"))
        assertFalse(isNewerVersion("1.2.0", "1.2"))
        assertFalse(isNewerVersion("", "1.0.0"))
    }

    @Test fun picksTheApkForTheDevice() {
        val assets = listOf("app-x86_64.apk", "app-arm64-v8a.apk", "setup.exe").map { ReleaseAsset(it) }
        assertEquals("app-arm64-v8a.apk", bestApk(assets, listOf("arm64-v8a", "armeabi-v7a"))?.name)
        assertNull(bestApk(assets, listOf("armeabi-v7a")))
        assertEquals("app.apk", bestApk(listOf(ReleaseAsset("app.apk")), listOf("armeabi-v7a"))?.name)
    }

    @Test fun developerMayBeAnIdOrAnObject() {
        val gson = Gson()
        assertEquals("abc", gson.fromJson("""{"developer":"abc"}""", StoreApp::class.java).developerId)
        val app = gson.fromJson("""{"developer":{"_id":"abc","name":"Dev"}}""", StoreApp::class.java)
        assertEquals("abc" to "Dev", app.developerId to app.developerName)
    }

    @Test fun everyApiMethodIsValid() {
        Retrofit.Builder()
            .baseUrl("https://example.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .validateEagerly(true)
            .build()
            .create(StoreService::class.java)
    }
}
