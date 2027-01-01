plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.google.services)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.aboutlibraries)
}

/** AdMob placements. Release IDs come from gradle.properties (`admob.unit.<name>`); blank turns a placement off. */
val adPlacements = listOf("activity", "reports", "tools", "wallet", "interstitial")
val demoNativeUnit = "ca-app-pub-3940256099942544/2247696110"
val demoInterstitialUnit = "ca-app-pub-3940256099942544/1033173712"
val adMobAppId = "ca-app-pub-8303071997891278~7113367134"

fun com.android.build.api.dsl.ApplicationBuildType.adConfig(graceDays: Int, unit: (String) -> String) {
    adPlacements.forEach { buildConfigField("String", "AD_UNIT_${it.uppercase()}", "\"${unit(it)}\"") }
    buildConfigField("int", "ADS_GRACE_DAYS", "$graceDays")
}

/** Google's demo units: our own ads must never be loaded or tapped while testing. */
fun demoUnit(placement: String) = if (placement == "interstitial") demoInterstitialUnit else demoNativeUnit

/** The app's version, as MAJOR.MINOR.PATCH. The release workflow reads this line. */
val appVersion = "2.0.0"

/** 2.3.4 becomes 20304. Play only accepts a code higher than every one before it, so never lower the version. */
fun versionCodeOf(version: String): Int {
    val parts = version.split(".").mapNotNull { it.toIntOrNull() }
    require(parts.size == 3 && parts.joinToString(".") == version && parts.drop(1).all { it in 0..99 }) {
        "appVersion must be MAJOR.MINOR.PATCH with MINOR and PATCH up to 99, but is '$version'"
    }
    return parts[0] * 10_000 + parts[1] * 100 + parts[2]
}

/** Upload key for release builds on CI. Unset locally, where Android Studio signs the bundle instead. */
fun releaseSigning(name: String) = providers.environmentVariable("RELEASE_$name").orNull?.takeIf { it.isNotBlank() }
val releaseStoreFile = releaseSigning("STORE_FILE")

android {
    namespace = "com.tantalum.onefinance"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.tantalum.onefinance"
        minSdk = 24
        targetSdk = 37
        versionCode = versionCodeOf(appVersion)
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["adMobAppId"] = adMobAppId
        buildConfigField("String", "ADMOB_APP_ID", "\"$adMobAppId\"")
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = releaseSigning("STORE_PASSWORD")
                keyAlias = releaseSigning("KEY_ALIAS")
                keyPassword = releaseSigning("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            adConfig(graceDays = 0, unit = ::demoUnit)
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            adConfig(graceDays = 7) { providers.gradleProperty("admob.unit.$it").getOrElse("") }
        }
        // Release code (R8 + resource shrinking) under the debug package and key, to smoke-test
        // the minified app on a device over existing debug data. Never shipped.
        create("qa") {
            initWith(getByName("release"))
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-qa"
            adConfig(graceDays = 0, unit = ::demoUnit)
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    jvmToolchain(17)
}

room {
    schemaDirectory("$projectDir/schemas")
}

aboutLibraries {
    collect {
        offlineMode = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.animation)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.koin.workmanager)

    implementation(libs.work.runtime)
    implementation(libs.billing)
    implementation(libs.ads.mobile)
    implementation(libs.ump)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.biometric)
    implementation(libs.splashscreen)
    implementation(libs.aboutlibraries.compose)
    coreLibraryDesugaring(libs.desugar)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext)
    testImplementation(libs.room.testing)
    testImplementation(libs.work.testing)
    testImplementation(platform(libs.koin.bom))
    testImplementation(libs.koin.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext)
}
