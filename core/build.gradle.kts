@file:OptIn(ExperimentalBuildToolsApi::class)

import org.jetbrains.kotlin.buildtools.api.ExperimentalBuildToolsApi

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("com.android.library")
    id("org.jetbrains.compose")
    alias(libs.plugins.build.config)
    id("app.cash.sqldelight")
}

kotlin {

    jvm()
    androidTarget()
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    jvmToolchain(17)
    compilerOptions {
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_1)
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_1)
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                api(compose.ui)
                api(compose.foundation)
                api(compose.material)
                api(compose.material3)
                api(libs.material3.window.size.clazz)
                api(compose.runtime)
                api(compose.materialIconsExtended)
                api(compose.components.resources)

                api(libs.koin.core)
                api(libs.koin.compose)
                api(libs.koin.compose.viewmodel)

                api(libs.kotlinx.datetime)
                api(libs.kotlinx.serialization.json)
                implementation(libs.kotlin.reflect)

                implementation(libs.datastore.preferences.core)
                implementation(libs.wanakana.core)

                api(libs.ktor.client.core)
                implementation(libs.ktor.client.cio)
                implementation(libs.ktor.client.auth)


                api(libs.compose.reorderable)
            }
        }
        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }
        val androidMain by getting {
            dependencies {
                implementation(libs.sqldelight.android.driver)

                api(libs.lifecycle.viewmodel.ktx)
                api(libs.lifecycle.livedata.ktx)

                implementation(libs.work.runtime.ktx)
                implementation(libs.glance.appwidget)
                implementation(libs.lifecycle.process)
                implementation(libs.startup.runtime)

                api(libs.koin.android)
                api(libs.koin.androidx.compose)

                implementation(libs.navigation.compose)
                api(libs.activity.compose)
                api(libs.datastore.preferences)
                api(compose.uiTooling)

                api(libs.core.ktx)
                api(libs.appcompat)
                implementation(libs.media3.exoplayer)
                implementation(libs.mlkit.text.recognition.japanese)
            }
        }
        val jvmMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                // Dispatchers.Main on desktop (the Swing event thread); without it the app stops on start.
                // Same version as kotlinx-coroutines-core, or it is ignored.
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.1")
                implementation(libs.sqldelight.jvm.sqlite.driver)
                implementation(libs.ktor.server.netty)
            }
        }
        iosMain {
            dependencies {
                implementation(libs.sqldelight.native.sqlite.driver)
                implementation(libs.ktor.client.darwin)
            }
        }
    }
}

compose.resources {
    generateResClass = always
    packageOfResClass = "com.arkhins.nihonjo"
    publicResClass = true
}

registerPrepareAppAssetTasks()

// The Compose resources → Android assets copy never deletes files that were removed from the
// source, so every old dictionary (nihonjo-data-base-vN.sql, ~46 MB each) would stay in later
// APKs. Start each copy from an empty folder.
tasks.matching { it.name.matches(Regex("copy\\w*ComposeResourcesToAndroidAssets")) }.configureEach {
    doFirst { outputs.files.forEach { it.deleteRecursively() } }
}

sqldelight {
    linkSqlite = true
    databases {
        create("AppDataDatabase") {
            packageName.set("com.arkhins.nihonjo.core.app_data.db")
            srcDirs("src/commonMain/sqldelight_app_data")
        }
        create("UserDataDatabase") {
            packageName.set("com.arkhins.nihonjo.core.user_data.db")
            srcDirs("src/commonMain/sqldelight_user_data")
        }
    }
}

android {
    namespace = "com.arkhins.nihonjo.core"

    compileSdk = 35
    defaultConfig {
        minSdk = 26
    }

    sourceSets["main"].apply {
        manifest.srcFile("src/androidMain/AndroidManifest.xml")
        // Notification icon and the home-screen widget's layout info.
        res.srcDirs("src/androidMain/res")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        getByName("release") {
            consumerProguardFile("consumer-rules.pro")
        }
    }

}

buildConfig {

    packageName = "com.arkhins.nihonjo"

    buildConfigField("versionCode", AppVersion.versionCode.toLong())
    buildConfigField("versionName", AppVersion.versionName)
    buildConfigField("appDataAssetName", AppAssets.AppDataAssetFileName)
    buildConfigField("appDataDatabaseVersion", AppAssets.AppDataDatabaseVersion)
    buildConfigField("appDataSchemaVersion", AppAssets.AppDataSchemaVersion)
    buildConfigField("bundledCourseDataVersion", AppAssets.BundledCourseDataVersion)
    buildConfigField("bundledAudioDataVersion", AppAssets.BundledAudioDataVersion)
    buildConfigField("bundledPicturesDataVersion", AppAssets.BundledPicturesDataVersion)

    // Firebase Web API key used for auth token refresh, read from the git-ignored app/google-services.json
    // so it never lands in the repo. Empty when the file is missing (sign-in refresh then fails).
    val firebaseApiKey = rootProject.file("app/google-services.json")
        .takeIf { it.exists() }
        ?.readText()
        ?.let { Regex("\"current_key\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
    if (firebaseApiKey == null) {
        logger.warn("app/google-services.json not found: Firebase API key is empty, account token refresh will fail")
    }
    buildConfigField("firebaseApiKey", firebaseApiKey ?: "")

    val kanaVoiceFieldName = "kanaVoiceAssetName"

    sourceSets.getByName("androidMain") {
        buildConfigField(
            name = kanaVoiceFieldName,
            value = AppAssets.kanaVoiceOpus.fileName
        )
    }

    sourceSets.getByName("jvmMain") {
        buildConfigField(
            name = kanaVoiceFieldName,
            value = AppAssets.kanaVoiceWav.fileName
        )
    }

    sourceSets.getByName("iosMain") {
        buildConfigField(
            name = kanaVoiceFieldName,
            value = AppAssets.kanaVoiceWav.fileName
        )
    }

}

tasks.withType<Test> {
    useJUnitPlatform()
}
