import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val metadata = JsonSlurper().parse(rootProject.file("metadata.json")) as Map<*, *>
val appVersion = metadata["version"] as String
require(Regex("^\\d+\\.\\d+\\.\\d+$").matches(appVersion)) {
    "metadata.json version must use MAJOR.MINOR.PATCH"
}
// A build named 1.1.0 (code 10100) was withdrawn. The offset lets later 1.0.x builds install over it.
val versionCodeValue = 100_000 + appVersion.split(".").let {
    it[0].toInt() * 10000 + it[1].toInt() * 100 + it[2].toInt()
}

fun env(name: String): String? = providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
val storeFilePath = env("ZAPPS_KEYSTORE_FILE")
val storePasswordValue = env("ZAPPS_KEYSTORE_PASSWORD")
val keyAliasValue = env("ZAPPS_KEY_ALIAS")
val keyPasswordValue = env("ZAPPS_KEY_PASSWORD")
val hasReleaseSigning = listOf(storeFilePath, storePasswordValue, keyAliasValue, keyPasswordValue).all { it != null }

// Push is on when app/google-services.json is present; the file is read directly, without the plugin.
fun firebaseValues(): Map<String, String> {
    val file = file("google-services.json")
    val empty = listOf("APP_ID", "API_KEY", "PROJECT_ID", "SENDER_ID").associateWith { "" }
    if (!file.exists()) return empty
    val root = JsonSlurper().parse(file) as Map<*, *>
    val project = root["project_info"] as Map<*, *>
    val client = (root["client"] as List<*>).map { it as Map<*, *> }.firstOrNull {
        val info = it["client_info"] as Map<*, *>
        (info["android_client_info"] as Map<*, *>)["package_name"] == "com.zapps.store"
    } ?: error("google-services.json has no Android app with package com.zapps.store")
    return mapOf(
        "APP_ID" to (client["client_info"] as Map<*, *>)["mobilesdk_app_id"] as String,
        "API_KEY" to ((client["api_key"] as List<*>).first() as Map<*, *>)["current_key"] as String,
        "PROJECT_ID" to project["project_id"] as String,
        "SENDER_ID" to project["project_number"] as String
    )
}

android {
    namespace = "com.zapps.store"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.zapps.store"
        minSdk = 23
        targetSdk = 35
        versionCode = versionCodeValue
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resValue("string", "account_type", "com.zapps.store")
        buildConfigField("String", "API_BASE_URL", "\"https://zappsstore.onrender.com/\"")
        firebaseValues().forEach { (name, value) -> buildConfigField("String", "FIREBASE_$name", "\"$value\"") }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(storeFilePath!!)
                storePassword = storePasswordValue
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            resValue("string", "account_type", "com.zapps.store.debug")
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    // Firebase pulls in an old Fragment that breaks the permission request API.
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.work.runtime)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.espresso.core)
    debugImplementation(libs.compose.ui.tooling)
}
