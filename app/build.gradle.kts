import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.phonosassist"
    compileSdk = 36
    ndkVersion = "29.0.14206865"

    // ── Dynamic version from branch + timestamp ──────────────────────────
    // CI: set PHONOS_BRANCH / PHONOS_BUILD_TIME env vars
    // Local: fall back to git branch + current time
    fun gitBranch(): String {
        return try {
            val result = Runtime.getRuntime().exec(arrayOf("git", "rev-parse", "--abbrev-ref", "HEAD"))
            result.inputStream.bufferedReader().use { it.readText().trim() }
        } catch (_: Exception) { "unknown" }
    }
    fun buildTime(): String {
        return System.getenv("PHONOS_BUILD_TIME")
            ?: SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    }
    val ciBranch = System.getenv("PHONOS_BRANCH") ?: gitBranch()
    val ciTime = buildTime()
    val buildVersionName = "0.1.1-${ciBranch}-${ciTime}"

    defaultConfig {
        applicationId = "com.phonosassist"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = buildVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // sherpa-onnx prebuilts are arm64 only; ship a single ABI.
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments += "-DCMAKE_BUILD_TYPE=Release"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    signingConfigs {
        create("release") {
            // Credentials live outside the repo: env vars or entries in the
            // local `~/.gradle/gradle.properties`
            // (PHONOSASSIST_STORE_FILE / PHONOSASSIST_STORE_PASSWORD /
            // PHONOSASSIST_KEY_ALIAS / PHONOSASSIST_KEY_PASSWORD).
            // Never commit a keystore or its passwords.
            val prop = { name: String -> System.getenv(name) ?: project.findProperty(name)?.toString() }
            storeFile = prop("PHONOSASSIST_STORE_FILE")?.let(::file)
                ?: file("${System.getProperty("user.home")}/.android/phonosassist-release.jks")
            storePassword = prop("PHONOSASSIST_STORE_PASSWORD")
            keyAlias = prop("PHONOSASSIST_KEY_ALIAS") ?: "phonosassist"
            keyPassword = prop("PHONOSASSIST_KEY_PASSWORD")
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Signed only when the release keystore + passwords are present
            // (local `~/.gradle/gradle.properties` or env vars). Public CI
            // skips signing and just validates the build compiles.
            val prop = { name: String -> System.getenv(name) ?: project.findProperty(name)?.toString() }
            val store = prop("PHONOSASSIST_STORE_FILE")?.let(::file)
                ?: file("${System.getProperty("user.home")}/.android/phonosassist-release.jks")
            val storePw = prop("PHONOSASSIST_STORE_PASSWORD")
            if (store.exists() && !storePw.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.onnxruntime)

    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
