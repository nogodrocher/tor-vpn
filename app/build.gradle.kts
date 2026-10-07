import com.android.build.api.variant.FilterConfiguration.FilterType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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
        jvmTarget = JvmTarget.JVM_21
        freeCompilerArgs.addAll(
            "-Xexplicit-backing-fields"
        )
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi"
        )
    }
}

android {
    compileSdk = 37
    namespace = "org.torproject.vpn"

    defaultConfig {
        applicationId = "org.torproject.vpn"
        minSdk = 24
        // Android 16 — https://developer.android.com/about/versions/16/behavior-changes-16
        targetSdk = 36
        // base version code, must keep incrementing
        // in productFlavors we multiply by 10 and add abi specific offsets
        // to generate a set of unique versioncodes for our universal and single abi builds
        versionCode = 24
        versionName = "1.9.1Beta"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        register("release") {
            if (System.getenv("ANDROID_KEY_STOREFILE") != null &&
                System.getenv("ANDROID_KEYSTORE_PASSWORD") != null &&
                System.getenv("ANDROID_KEY_ALIAS") != null &&
                System.getenv("ANDROID_KEYSTORE_PASSWORD") != null
            ) {
                storeFile = file(System.getenv("ANDROID_KEY_STOREFILE"))
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if ("main" == System.getenv("CI_DEFAULT_BRANCH")) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        register("staging") {
            initWith(buildTypes.getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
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
            "Typos"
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
    "stagingImplementation"(libs.bundles.staging)
    releaseImplementation(libs.bundles.release)
    //tried this, still not sure we require this so commented for time being.
    /*    implementation("androidx.datastore:datastore-preferences:1.0.0")*/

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
