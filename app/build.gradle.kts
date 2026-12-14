import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("kapt")
    kotlin("plugin.parcelize")
    kotlin("plugin.compose")
    // Reads app/google-services.json (git-ignored); it must list every applicationId below.
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

kotlin {
    jvmToolchain(17)
}

base {
    archivesName.set("nihonjo")
}

android {

    namespace = "com.arkhins.nihonjo"

    // Matches :core. AGP 8.5.2 predates API 36; raise both together after upgrading AGP.
    compileSdk = 35
    defaultConfig {
        applicationId = "com.arkhins.nihonjo"
        minSdk = 26
        targetSdk = 35
        versionCode = AppVersion.versionCode
        versionName = AppVersion.versionName
    }

    /*
     * Three channels, each its own app with its own icon colour, so they sit side by side:
     *   stable   com.arkhins.nihonjo        rose    release build, updates itself from GitHub releases
     *   beta     com.arkhins.nihonjo.beta   orange  release-like build, updates itself from beta-* pre-releases
     *   alpha    com.arkhins.nihonjo.alpha  blue    debug build installed from this PC, never updates itself
     */
    buildTypes {
        val debug = getByName("debug") {
            versionNameSuffix = "-debug"
            applicationIdSuffix = ".alpha"
            manifestPlaceholders["appIcon"] = "@mipmap/ic_launcher_alpha"
        }

        val release = getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            manifestPlaceholders["appIcon"] = "@mipmap/ic_launcher"
        }

        create("beta") {
            initWith(release)
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
            manifestPlaceholders["appIcon"] = "@mipmap/ic_launcher_beta"
            // The shared code only has debug and release variants.
            matchingFallbacks += "release"
        }
    }

    buildFeatures {
        compose = true
    }

    // Release key (git-ignored). Passwords come from the environment (CI) or, on this PC, from
    // local.properties (git-ignored), never from files in the repo:
    //   NIHONJO_KEYSTORE_PATH      keystore file, relative to the repo root; defaults to nihonjo-release.jks
    //   NIHONJO_KEYSTORE_PASSWORD  keystore password
    //   NIHONJO_KEY_ALIAS          key alias, defaults to nihonjo-key
    //   NIHONJO_KEY_PASSWORD       key password, defaults to the keystore password (PKCS12 uses one password)
    // CI passes an unset secret as "", so empty is treated the same as missing.
    val localProperties = Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    // local.properties uses the RELEASE_* names (RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD,
    // RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD); the NIHONJO_* names work there too.
    val localNames = mapOf(
        "NIHONJO_KEYSTORE_PATH" to "RELEASE_STORE_FILE",
        "NIHONJO_KEYSTORE_PASSWORD" to "RELEASE_STORE_PASSWORD",
        "NIHONJO_KEY_ALIAS" to "RELEASE_KEY_ALIAS",
        "NIHONJO_KEY_PASSWORD" to "RELEASE_KEY_PASSWORD"
    )
    fun local(name: String): String? = localProperties.getProperty(name)?.trim()?.takeIf { it.isNotEmpty() }
    fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotEmpty() }
        ?: local(name) ?: localNames[name]?.let { local(it) }

    val keystoreFile = rootProject.file(env("NIHONJO_KEYSTORE_PATH") ?: "nihonjo-release.jks")
    val keystorePass = env("NIHONJO_KEYSTORE_PASSWORD")

    val signedBuildSigningConfig = signingConfigs.create("signedBuild") {
        storeFile = keystoreFile
        storePassword = keystorePass
        keyAlias = env("NIHONJO_KEY_ALIAS") ?: "nihonjo-key"
        keyPassword = env("NIHONJO_KEY_PASSWORD") ?: keystorePass
    }

    val debugSigningConfig = signingConfigs.getByName("debug")

    // Without the keystore or its password (e.g. a local build), fall back to the debug key.
    val canSignWithReleaseKey = keystoreFile.exists() && !keystorePass.isNullOrEmpty()

    buildTypes.forEach {
        // The alpha (debug) keeps the debug key: the alpha on the phone is signed with it, and a
        // build signed with another key can't be installed over it without wiping its data.
        it.signingConfig = if (canSignWithReleaseKey && it.name != "debug") {
            signedBuildSigningConfig
        } else {
            debugSigningConfig
        }
    }

}

dependencies {
    implementation(project(":core"))

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
}

