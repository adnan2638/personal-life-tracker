plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

// Personal experimental build switch (PERSONAL_BUILD). The stable/public configuration leaves
// this Gradle property unset, so PERSONAL_BUILD=false and the Deep Focus components are
// disabled in the merged manifest. Build the personal APK with:
//   ./gradlew assembleDebug -PPERSONAL_BUILD=true
// The applicationId and signing config are identical in both configurations so the personal
// APK updates an existing stable installation in place.
val personalBuild: Boolean = when (val raw = findProperty("PERSONAL_BUILD")) {
    null -> false
    is Boolean -> raw
    else -> raw.toString().trim().equals("true", ignoreCase = true)
}

android {
    namespace = "com.adnan.personallifetracker"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.adnan.personallifetracker"
        minSdk = 26
        targetSdk = 35
        // Stable stays at the published v0.5.0 coordinates; only the personal build gets a
        // higher versionCode so it can be sideloaded over the installed v0.5.0.
        versionCode = if (personalBuild) 7 else 5
        versionName = if (personalBuild) "0.6.0-personal" else "0.5.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "PERSONAL_BUILD", personalBuild.toString())
        // Gates android:enabled on every Deep Focus manifest component: in the stable build the
        // accessibility service, block screen and receivers do not exist for the system.
        manifestPlaceholders["deepFocusComponentsEnabled"] = personalBuild.toString()
    }
    buildTypes {
    release {
        signingConfig = signingConfigs.getByName("debug")
        isMinifyEnabled = false
        proguardFiles(
            getDefaultProguardFile("proguard-android-optimize.txt"),
            "proguard-rules.pro"
        )
    }
}
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

// Room schema export: writes app/schemas/<version>.json so future migrations can be verified.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx); implementation(libs.androidx.lifecycle.runtime.ktx); implementation(libs.androidx.lifecycle.runtime.compose); implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom)); implementation(libs.androidx.compose.ui); implementation(libs.androidx.compose.ui.graphics); implementation(libs.androidx.compose.ui.tooling.preview); implementation(libs.androidx.compose.material3); implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android); ksp(libs.hilt.compiler); implementation(libs.hilt.navigation.compose)
    implementation(libs.androidx.room.runtime); implementation(libs.androidx.room.ktx); ksp(libs.androidx.room.compiler); implementation(libs.androidx.datastore.preferences); implementation(libs.androidx.work.runtime.ktx)
    testImplementation(libs.junit); testImplementation(libs.kotlinx.coroutines.test)
    // GitHubReleaseJsonParser uses org.json (provided by Android at runtime); JVM unit tests
    // need the real implementation because the android.jar stub throws "not mocked".
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.junit); androidTestImplementation(libs.androidx.espresso.core); androidTestImplementation(platform(libs.androidx.compose.bom)); androidTestImplementation(libs.androidx.compose.ui)
    debugImplementation(libs.androidx.compose.ui.tooling)
}


