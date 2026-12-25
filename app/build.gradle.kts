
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
        versionName = "1.0.91"
        // The versionCode follows the version: A.B.C → A×10000 + B×100 + C (B and C below 100),
        // so 管理後台 → App 設定 can take a version name for the forced-update minimum. Only that
        // minimum forces an update (domain/AppUpdate.kt). 0.60.6 → 6006.
        versionCode = versionName!!.split('.').map { it.toInt() }.let { (a, b, c) ->
            require(b in 0..99 && c in 0..99) { "versionName must be A.B.C with B and C below 100" }
            a * 10_000 + b * 100 + c
        }
        // Updates come only from Google Play (platform/PlayUpdates.kt); there is no other updater.
        // The test tools: shown only to Admin accounts (GameViewModel.devTools).
        buildConfigField("boolean", "DEV_TOOLS", "true")
        // Debug builds: the simulated payment page and the simulated ad. The release build (the
        // one Google Play gets) uses real Play Billing and real ads; see buildTypes below.
        // The research build (branch exp-version only; domain/Experiment.kt).
        buildConfigField("boolean", "EXPERIMENT", "true")
        buildConfigField("boolean", "PAYMENTS", "true")
        buildConfigField("boolean", "ADS", "true")
        buildConfigField("boolean", "PLAY_BILLING", "false")

        // Supabase project and Google sign-in client (gradle.properties; empty = cloud off).
        fun prop(name: String) = (project.findProperty(name) as String?).orEmpty().replace("\"", "")
        buildConfigField("String", "SUPABASE_URL", "\"${prop("supabaseUrl")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${prop("supabaseAnonKey")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${prop("googleWebClientId")}\"")
        // AdMob (1.0.0): the app ID goes into the manifest; Google's sample app ID keeps the SDK
        // from stopping the app when none is set. Debug builds never load an ad (no unit ID).
        manifestPlaceholders["admobAppId"] = prop("admobAppId").ifBlank { "ca-app-pub-3940256099942544~3347511713" }
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"\"")
        // Public privacy-policy and terms pages (gradle.properties privacyPolicyUrl / termsUrl): 設定 → 關於,
        // and the "signing in means agreeing" line under the sign-in buttons (0.85.6).
        buildConfigField("String", "PRIVACY_URL", "\"${prop("privacyPolicyUrl")}\"")
        buildConfigField("String", "TERMS_URL", "\"${prop("termsUrl")}\"")
        // The closed-test feedback form (gradle.properties closedTestFormUrl; 0.85.8). Blank = no button.
        buildConfigField("String", "TEST_FORM_URL", "\"${prop("closedTestFormUrl")}\"")
        // Where 問題回報／建議回饋 go by mail when the server can't take them (gradle.properties supportEmail).
        buildConfigField("String", "SUPPORT_EMAIL", "\"${prop("supportEmail")}\"")
    }

    // Debug builds use one test key committed to the repo, so every new test APK installs over
    // the previous one and keeps the player's island. NOT for Play Store use.
    signingConfigs {
        create("test") {
            storeFile = file("signing/test.keystore")
            storePassword = "islandrebirth-test"
            keyAlias = "islandrebirth-test"
            keyPassword = "islandrebirth-test"
        }
    }

    // Google Play's upload key: only on CI's Build AAB workflow, which writes the keystore from
    // GitHub Secrets and passes its path and passwords in these variables. Never commit the key.
    val uploadKeystore = System.getenv("UPLOAD_KEYSTORE_FILE")?.let(::file)?.takeIf { it.isFile }
    if (uploadKeystore != null) {
        signingConfigs.create("upload") {
            storeFile = uploadKeystore
            storePassword = System.getenv("UPLOAD_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("UPLOAD_KEY_ALIAS")?.trim() // a pasted line break or space is dropped
            keyPassword = System.getenv("UPLOAD_KEY_PASSWORD")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("test")
        }
        release {
            // R8: shrinks, optimizes and renames the code (Google Play asks for it), and drops
            // resources nothing uses. Keep rules: proguard-rules.pro. The mapping file that turns
            // a renamed stack trace back into names is inside the AAB; Play reads it by itself.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (uploadKeystore != null) "upload" else "test")
            // 1.0.0: the release build is the Google Play build. Real purchases go through Play
            // Billing once the products exist in Play Console (gradle.properties playBilling=true;
            // docs/play/billing.md); until then it sells nothing rather than simulate a payment.
            // The research build sells nothing and shows no ads.
            val playBilling = false
            buildConfigField("boolean", "PAYMENTS", playBilling.toString())
            buildConfigField("boolean", "PLAY_BILLING", playBilling.toString())
            // Real rewarded ads once the AdMob app and ad unit are in gradle.properties
            // (admobAppId, admobRewardedId); without them the release build shows no ad card.
            val adUnit = ""
            buildConfigField("boolean", "ADS", adUnit.isNotEmpty().toString())
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"$adUnit\"")
            buildConfigField("boolean", "DEV_TOOLS", "true")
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
            // The tests were written against the Chinese text; "跟隨系統" stays Chinese here.
            test.systemProperty("islandsurvival.lang", "zh")
            // The normal app's tests keep testing the normal app; ExpFlowTest turns the study on.
            test.systemProperty("islandsurvival.exp", "off")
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
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.10.1")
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
    implementation("com.android.billingclient:billing-ktx:8.3.0")
    // AdMob rewarded ads for the 廣告禮包 (platform/RewardedAds.kt; release build only).
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    // Google's consent message for ads (EEA/UK), shown before the first ad where it is required.
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    // Google Play in-app updates (platform/PlayUpdates.kt): forced and background updates for Play installs.
    implementation("com.google.android.play:app-update:2.1.0")
    // 1.0.0: Google Play's in-app review card (platform/ReviewPrompt.kt), at most once a week.
    implementation("com.google.android.play:review:2.0.2")

    // Sign in with Google (Credential Manager). Supabase itself is called over plain HTTPS.
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
