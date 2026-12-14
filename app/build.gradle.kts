plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Signierdaten für Releases: Umgebungsvariable hat Vorrang, sonst Gradle-Property gleichen Namens.
// Nur wenn alle vier gesetzt sind, wird signiert.
val releaseSigning: Map<String, String>? = listOf(
    "KONTOLUPE_KEYSTORE", "KONTOLUPE_KEYSTORE_PASSWORD", "KONTOLUPE_KEY_ALIAS", "KONTOLUPE_KEY_PASSWORD",
).associateWith { name ->
    providers.environmentVariable(name).orElse(providers.gradleProperty(name)).orNull.orEmpty()
}.takeIf { values -> values.values.all { it.isNotBlank() } }

android {
    namespace = "io.github.t0m5d1n3r.kontolupe"
    // Compose 1.13 verlangt mindestens Android-API 37.1 zum Kompilieren
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.github.t0m5d1n3r.kontolupe"
        minSdk = 26
        targetSdk = 37
        versionCode = 6
        versionName = "0.5.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Oberflächentests laufen gegen die Testvariante mit nachgebauter comdirect.
    testBuildType = "mock"

    signingConfigs {
        // Öffentlich bekannter Test-Schlüssel (Passwort "android"), damit jede CI-Testversion
        // die vorherige ersetzen kann. Echte Releases werden in Etappe 5 mit einem privaten Schlüssel signiert.
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.jks")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Echte Releases: privater Schlüssel, nur aus Umgebungsvariablen oder Gradle-Properties
        // (z. B. ~/.gradle/gradle.properties), nie aus dem Repo. Fehlt etwas, bleibt das Release-APK
        // unsigniert – so baut F-Droid (signiert selbst bzw. vergleicht mit dem GitHub-APK).
        if (releaseSigning != null) {
            create("release") {
                storeFile = file(releaseSigning.getValue("KONTOLUPE_KEYSTORE"))
                storePassword = releaseSigning.getValue("KONTOLUPE_KEYSTORE_PASSWORD")
                keyAlias = releaseSigning.getValue("KONTOLUPE_KEY_ALIAS")
                keyPassword = releaseSigning.getValue("KONTOLUPE_KEY_PASSWORD")
                enableV1Signing = false // minSdk 26: v2/v3 genügen
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        // Testvariante: nachgebaute comdirect im Gerät, kein Internet nötig, Bildschirmfotos erlaubt.
        // Nur für Tests im Emulator und in der CI; wird nie veröffentlicht.
        create("mock") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".mock"
            versionNameSuffix = "-mock"
            matchingFallbacks += "debug"
        }
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // Reproduzierbar für F-Droid: keine Git-Infos (Commit, Pfade) im APK
            vcsInfo.include = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    androidResources {
        // Sprachliste für die Sprache pro App (Android 13+) aus den values-*-Ordnern erzeugen;
        // Standardsprache in values/ (Englisch) steht in res/resources.properties.
        generateLocaleConfig = true
        // Nur die angebotenen Sprachen ins APK (auch aus Bibliotheken), passend zur Sprachauswahl
        localeFilters += listOf("de", "en", "fr", "es", "it", "nl", "pl", "pt", "tr", "ru", "uk", "b+zh+Hans")
    }

    // Alle Sprachen in jedem Paket: die Sprache ist in der App umschaltbar (ohne Nachladen über Google Play)
    bundle {
        language {
            enableSplit = false
        }
    }

    // Kein von Google verschlüsselter Abhängigkeits-Block im APK (Voraussetzung für F-Droid)
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.biometric)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.process)
    debugImplementation(libs.compose.ui.tooling)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.uiautomator)
}
