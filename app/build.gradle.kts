import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Semnarea versiunii publice. Calea cheii si parolele stau in keystore.properties,
// in radacina proiectului si in afara git-ului (vezi .gitignore). Fara fisier,
// release iese nesemnat si nu se poate instala: mai bine asa decat semnat cu o
// cheie gresita, fiindca o aplicatie instalata nu-si mai poate schimba cheia.
val fisierSemnare = rootProject.file("keystore.properties")
val semnare = Properties().apply {
    if (fisierSemnare.exists()) fisierSemnare.inputStream().use { load(it) }
}

android {
    namespace = "com.medplanner"
    compileSdk = 36

    signingConfigs {
        if (fisierSemnare.exists()) {
            create("release") {
                storeFile = file(semnare.getProperty("storeFile"))
                storePassword = semnare.getProperty("storePassword")
                keyAlias = semnare.getProperty("keyAlias")
                keyPassword = semnare.getProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        applicationId = "com.medplanner"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (fisierSemnare.exists()) signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        // Schemele exportate ajung in assets ca MigrationTestHelper sa le
        // gaseasca. Pe „debug", nu pe „test": Robolectric citeste assets-urile
        // variantei, nu pe cele ale sursei de test. Pe „main" ar ajunge si in
        // APK-ul de release, unde n-au ce cauta.
        getByName("debug") {
            assets.srcDirs(files("$projectDir/schemas"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)

    // Orientarea pozelor. Camerele scriu portretul ca peisaj-de-senzor plus un
    // tag de rotire; fara citirea lui, cutia apare culcata pe ecranul de alarma.
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // Doar setul de baza: „extended" are mii de clase, iar fara minificare
    // (release are isMinifyEnabled = false) ar umfla APK-ul cu megaocteti.
    // Cele cateva pictograme care lipsesc din baza sunt in ui/comun/Pictograme.kt.
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Donatiile prin Google Play (vezi specul donatiilor).
    implementation(libs.billing.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
