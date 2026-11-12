import com.android.build.api.variant.FilterConfiguration.FilterType
import task.FetchDefaultBridges
import task.FetchTranslations

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.android.legacy.kapt)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.jetbrains.kotlin.serialization)
    alias(libs.plugins.androidx.room3)
    alias(libs.plugins.google.ksp)
    alias(libs.plugins.jlleitschuh.ktlint)
    alias(libs.plugins.androidx.safeargs)
}

kotlin {
    compilerOptions {
        jvmToolchain(21)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "androidx.compose.ui.test.ExperimentalTestApi",
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
            "kotlinx.serialization.ExperimentalSerializationApi"
        )
    }
}

android {
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    namespace = "org.torproject.vpn"

    defaultConfig {
        applicationId = "org.torproject.vpn"
        minSdk = 24
        // Android 16 — https://developer.android.com/about/versions/16/behavior-changes-16
        targetSdk = 37
        // base version code, must keep incrementing
        // in productFlavors we multiply by 10 and add abi specific offsets
        // to generate a set of unique versioncodes for our universal and single abi builds
        versionCode = 25
        versionName = "1.10.0Beta"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Shared, public key so the app APK and the androidTest APK are signed
        // identically even when CI builds them in separate jobs (BrowserStack
        // rejects mismatched signatures). Never use it for release builds.
        create("aosp") {
            // Generated from the AOSP test key:
            // https://android.googlesource.com/platform/build/+/refs/tags/android-11.0.0_r29/target/product/security/testkey.pk8
            keyAlias = "testkey"
            keyPassword = "testkey"
            storeFile = file("testkey.jks")
            storePassword = "testkey"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("aosp")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        register("staging") {
            initWith(buildTypes.getByName("release"))
            signingConfig = signingConfigs.getByName("aosp")
        }
    }

    // We temporarily removed the support for x86 builds until
    // https://gitlab.torproject.org/tpo/core/onionmasq/-/work_items/191 gets fixed
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }

    testOptions {
        animationsDisabled = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    buildFeatures {
        dataBinding = true
        buildConfig = true
        compose = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = true
        disable += listOf(
            "MissingTranslation",
            "VectorPath",
            "UnusedResources",
            "IconLocation",
            "ContentDescription",
            "RtlSymmetry",
            "GradleDependency",
            "AndroidGradlePluginVersion",
            "DiscouragedApi",
            "Typos",
            "OldTargetApi" // https://gitlab.torproject.org/tpo/applications/vpn/-/work_items/506
        )
    }
}

// https://developer.android.com/build/configure-apk-splits#configure-APK-versions
androidComponents {
    onVariants(selector().all()) { variant ->
        val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86" to 3, "x86_64" to 4)
        variant.outputs.forEach { output ->
            val abi = output.filters.find { it.filterType == FilterType.ABI }?.identifier
            val baseAbiCode = abiCodes[abi] ?: 0
            output.versionCode.set((android.defaultConfig.versionCode ?: 0) * 10 + baseAbiCode)
        }
    }
}

dependencies {
    // Kotlin
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.ui)
    implementation(libs.bundles.kotlin)
    implementation(libs.androidx.work.runtime.ktx)

    // Testing
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.bundles.commonTest)
    androidTestImplementation(libs.bundles.androidTest)
    androidTestImplementation(libs.bundles.kotlin)

    testImplementation(libs.bundles.commonTest)
    testImplementation(libs.bundles.test)

    debugImplementation(libs.bundles.debug)

    // Onionmasq
    implementation(libs.torproject.onionmasq)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    debugImplementation(libs.bundles.composeDebug)
    "stagingImplementation"(libs.bundles.composeDebug)

    // Navigation3
    implementation(libs.bundles.navigation3)

    // Room
    ksp(libs.androidx.room3.compiler)
    implementation(libs.bundles.room3)
    implementation(libs.bundles.paging3)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

val fetchDefaultBridges = tasks.register<FetchDefaultBridges>("fetchDefaultBridges") {
    group = "tor"
    description = "Fetches default bridges from rdsys to ship in Tor VPN"
    outputDir = layout.projectDirectory.dir("src/main/assets/")
}

val fetchTranslations = tasks.register<FetchTranslations>("fetchTranslations") {
    group = "tor"
    description = "Fetches translations from translation repo to ship in Tor VPN"
    outputDir = layout.projectDirectory.dir("src/main/res/")
}

tasks.register("prepareForRelease") {
    group = "tor"
    description = "Runs every other task in this group sequentially"
    dependsOn(fetchTranslations, fetchDefaultBridges)
}
