import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.bisel.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bisel.launcher"
        minSdk = 33
        targetSdk = 34
        // En GitHub Actions el número de compilación siempre sube, y así Android acepta la actualización.
        val compilacion = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        versionCode = (compilacion ?: 0) + 1
        versionName = if (compilacion != null) "0.3.$compilacion" else "0.3.0-local"
        ndk {
            abiFilters += "arm64-v8a"
            // El Android virtual de las capturas es x86.
            if (System.getenv("BISEL_CAPTURAS") != null) abiFilters += "x86_64"
        }
    }

    signingConfigs {
        // Clave pública: cualquiera puede firmar con ella. Solo para compilar en local y para Capturas; nunca se publica.
        create("pruebas") {
            storeFile = file("pruebas.jks")
            storePassword = "biselpruebas"
            keyAlias = "pruebas"
            keyPassword = "biselpruebas"
        }
        create("definitiva") {
            System.getenv("BISEL_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }?.let {
                storeFile = file(it)
                storeType = "pkcs12"
                storePassword = System.getenv("BISEL_KEYSTORE_PASSWORD")
                keyAlias = "bisel"
                keyPassword = System.getenv("BISEL_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        create("pruebas") {
            initWith(getByName("release"))
            applicationIdSuffix = ".pruebas"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "reglas.pro")
            signingConfig = signingConfigs.getByName("pruebas")
            matchingFallbacks += "release"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "reglas.pro")
            signingConfigs.getByName("definitiva").let { if (it.storeFile != null) signingConfig = it }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += listOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/*.md", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-opt-in=androidx.compose.ui.text.ExperimentalTextApi")
    }
}

dependencies {
    implementation(project(":nucleo"))
    implementation(project(":samba"))
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Modelos 3D de las consolas.
    implementation("com.google.android.filament:filament-android:1.56.0")
    implementation("com.google.android.filament:gltfio-android:1.56.0")
    implementation("com.google.android.filament:filament-utils-android:1.56.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    testImplementation(kotlin("test-junit"))
    testImplementation("junit:junit:4.13.2")
}
