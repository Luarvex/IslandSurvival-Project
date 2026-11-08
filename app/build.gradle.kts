import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.islandsurvival.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.islandsurvival.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 87
        versionName = "0.57.0"
        // In-app updates from the private repo's pre-releases (test builds only; see Updater.kt).
        buildConfigField("boolean", "IN_APP_UPDATE", "true")
        // Test builds: the simulated payment page, the simulated ad and the test tools.
        // The Play build (store) turns all three off until real billing is in.
        buildConfigField("boolean", "PAYMENTS", "true")
        buildConfigField("boolean", "ADS", "true")
        buildConfigField("boolean", "DEV_TOOLS", "true")
        // Real Google Play Billing (store build only, and only with playBilling=true in
        // gradle.properties once the products exist in Play Console; docs/play/billing.md).
        buildConfigField("boolean", "PLAY_BILLING", "false")
        buildConfigField("String", "UPDATE_REPO", "\"fyi100630/game\"")

        // Supabase project and Google sign-in client (gradle.properties; empty = cloud off).
        fun prop(name: String) = (project.findProperty(name) as String?).orEmpty().replace("\"", "")
        buildConfigField("String", "SUPABASE_URL", "\"${prop("supabaseUrl")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${prop("supabaseAnonKey")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${prop("googleWebClientId")}\"")
        // The public privacy-policy page Google Play asks for (gradle.properties privacyPolicyUrl).
        buildConfigField("String", "PRIVACY_URL", "\"${prop("privacyPolicyUrl")}\"")
    }

    // Test builds (debug and release) share one key committed to the repo, so every new test
    // APK installs over the previous one and keeps the player's island. NOT for Play Store use.
    // Play upload key: never in the repo. Read from keystore.properties (git-ignored, at the
    // project root) or, on CI, from UPLOAD_* environment variables. Without it the store build
    // is unsigned. See docs/play/README.md.
    val upload = Properties().apply {
        val f = rootProject.file("keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
        System.getenv("UPLOAD_STORE_FILE")?.let { setProperty("storeFile", it) }
        System.getenv("UPLOAD_STORE_PASSWORD")?.let { setProperty("storePassword", it) }
        System.getenv("UPLOAD_KEY_ALIAS")?.let { setProperty("keyAlias", it) }
        System.getenv("UPLOAD_KEY_PASSWORD")?.let { setProperty("keyPassword", it) }
    }
    val hasUploadKey = listOf("storeFile", "storePassword", "keyAlias", "keyPassword").all { !upload.getProperty(it).isNullOrBlank() }

    signingConfigs {
        if (hasUploadKey) {
            create("upload") {
                storeFile = rootProject.file(upload.getProperty("storeFile"))
                storePassword = upload.getProperty("storePassword")
                keyAlias = upload.getProperty("keyAlias")
                keyPassword = upload.getProperty("keyPassword")
            }
        }
        create("test") {
            storeFile = file("signing/test.keystore")
            storePassword = "islandrebirth-test"
            keyAlias = "islandrebirth-test"
            keyPassword = "islandrebirth-test"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("test")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("test")
        }
        // The Google Play build (./gradlew bundleStore → AAB): no in-app updater (and
        // src/store/AndroidManifest.xml drops the install permission), no simulated payments,
        // ads or test tools. Signed with the upload key when one is configured.
        create("store") {
            initWith(getByName("release"))
            signingConfig = if (hasUploadKey) signingConfigs.getByName("upload") else null
            matchingFallbacks += "release"
            buildConfigField("boolean", "IN_APP_UPDATE", "false")
            // Paying needs real Play Billing; until it is switched on the store build sells nothing.
            val playBilling = (project.findProperty("playBilling") as String?)?.trim() == "true"
            buildConfigField("boolean", "PAYMENTS", playBilling.toString())
            buildConfigField("boolean", "PLAY_BILLING", playBilling.toString())
            buildConfigField("boolean", "ADS", "false")
            buildConfigField("boolean", "DEV_TOOLS", "false")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        // The LiveData check shipped with newer lifecycle libraries (pulled in by material3
        // 1.5 alpha) crashes AGP 8.7's lint; the app uses no LiveData.
        disable += "NullSafeMutableLiveData"
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // Show why a test failed right in the CI log (the HTML report isn't reachable from here).
            test.testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                showStackTraces = true
                showCauses = true
            }
            // Optional: point Robolectric at a Maven mirror (e.g. when Maven Central rate-limits CI).
            System.getenv("ROBOLECTRIC_REPO_URL")?.let { test.systemProperty("robolectric.dependency.repo.url", it) }
            System.getenv("SCREENSHOT_DIR")?.let { test.environment("SCREENSHOT_DIR", it) }
            // Optional: where TownSaveGenerator writes the showcase save (skipped when unset).
            System.getenv("TOWN_SAVE_OUT")?.let { test.environment("TOWN_SAVE_OUT", it) }
        }
    }
}

android.sourceSets.getByName("debug").assets.srcDirs(files("$projectDir/schemas")) // for MigrationTestHelper

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    // Material 3 Expressive (MaterialExpressiveTheme, MotionScheme, wavy progress, loading
    // indicator, floating toolbar, toggle buttons). alpha18 is the last 1.5 build that still
    // supports compileSdk 35 / AGP 8.x; it brings Compose 1.11 (beta) with it.
    implementation("androidx.compose.material3:material3:1.5.0-alpha18")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Google Play Billing (used only when PLAY_BILLING is on; see platform/PlayBilling.kt).
    implementation("com.android.billingclient:billing-ktx:7.1.1")

    // Sign in with Google (Credential Manager). Supabase itself is called over plain HTTPS.
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
