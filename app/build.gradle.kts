import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val xenonProps = Properties().apply {
    val f = rootProject.file("xenon.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun prop(key: String): String = (xenonProps.getProperty(key) ?: "").replace("\"", "\\\"")

android {
    namespace = "app.xenon.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.xenon.android"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "SUPABASE_URL", "\"${prop("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${prop("SUPABASE_PUBLISHABLE_KEY")}\"")
        buildConfigField("String", "GIPHY_API_KEY", "\"${prop("GIPHY_API_KEY")}\"")
        buildConfigField("String", "GEMINI_API_KEY", "\"${prop("GEMINI_API_KEY")}\"")
        buildConfigField("String", "GITHUB_REPO", "\"azasticmaxxer/xenon-android\"")
    }

    flavorDimensions += "deviceTier"
    productFlavors {
        create("legacy") {
            dimension = "deviceTier"
            minSdk = 24
            versionCode = 37
            versionName = "1.14.1-legacy"
            ndk {
                abiFilters += listOf("armeabi-v7a", "arm64-v8a")
            }
            buildConfigField("String", "EDITION_KEY", "\"legacy\"")
            buildConfigField("boolean", "LOW_MEMORY_MODE", "true")
            buildConfigField("String", "DEVICE_EDITION", "\"Legacy (Tuned for Android 7–9 / Low RAM)\"")
            buildConfigField("int", "IMAGE_MAX_DIM", "1024")
            buildConfigField("int", "IMAGE_QUALITY", "74")
            buildConfigField("int", "AVATAR_MAX_DIM", "320")
            buildConfigField("int", "AVATAR_QUALITY", "78")
            buildConfigField("int", "COIL_MEM_PERCENT", "12")
            buildConfigField("int", "COIL_DISK_MB", "40")
            buildConfigField("long", "TYPING_SWEEP_MS", "2500L")
            buildConfigField("long", "WS_MAX_BACKOFF_MS", "30000L")
            buildConfigField("float", "WALLPAPER_STEP_DP", "30f")
        }
        create("modern") {
            dimension = "deviceTier"
            minSdk = 24
            versionCode = 38
            versionName = "1.14.1-modern"
            ndk {
                abiFilters += listOf("armeabi-v7a", "arm64-v8a")
            }
            buildConfigField("String", "EDITION_KEY", "\"modern\"")
            buildConfigField("boolean", "LOW_MEMORY_MODE", "false")
            buildConfigField("String", "DEVICE_EDITION", "\"Modern (Tuned for Android 10+ / High Spec)\"")
            buildConfigField("int", "IMAGE_MAX_DIM", "1600")
            buildConfigField("int", "IMAGE_QUALITY", "85")
            buildConfigField("int", "AVATAR_MAX_DIM", "512")
            buildConfigField("int", "AVATAR_QUALITY", "88")
            buildConfigField("int", "COIL_MEM_PERCENT", "25")
            buildConfigField("int", "COIL_DISK_MB", "150")
            buildConfigField("long", "TYPING_SWEEP_MS", "1500L")
            buildConfigField("long", "WS_MAX_BACKOFF_MS", "25000L")
            buildConfigField("float", "WALLPAPER_STEP_DP", "24f")
        }
    }

    signingConfigs {
        create("release") {
            val ks = rootProject.file("xenon-release.jks")
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("XENON_STORE_PASS") ?: "xenonrelease2026"
                keyAlias = System.getenv("XENON_KEY_ALIAS") ?: "xenon"
                keyPassword = System.getenv("XENON_KEY_PASS") ?: "xenonrelease2026"
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.kotlin_module",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*"
            )
        }
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.2")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
