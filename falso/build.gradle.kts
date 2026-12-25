import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Emuladores de mentira para las pruebas: se instalan con el nombre de los de verdad y enseñan lo que
// Bisel les ha enviado. No forman parte de la app.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.bisel.falso"
    compileSdk = 35
    defaultConfig {
        minSdk = 33
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    flavorDimensions += "emulador"
    productFlavors {
        fun falso(nombre: String, paquete: String, actividad: String, titulo: String, categoria: String = "productivity") = create(nombre) {
            dimension = "emulador"
            applicationId = paquete
            manifestPlaceholders["actividad"] = actividad
            manifestPlaceholders["titulo"] = titulo
            manifestPlaceholders["categoria"] = categoria
        }
        falso("ppsspp", "org.ppsspp.ppsspp", "org.ppsspp.ppsspp.PpssppActivity", "PPSSPP")
        falso("azahar", "io.github.rfandango.azahar", "org.citra.citra_emu.activities.EmulationActivity", "Azahar RF")
        falso("gamenative", "app.gamenative", "app.gamenative.MainActivity", "GameNative")
        falso("moonlight", "com.limelight", "com.limelight.PcView", "Moonlight")
        falso("nightjar", "com.butterpollo.client", "com.limelight.PcView", "Nightjar")
        falso("droiddeck", "com.droiddeck.launcher", "com.droiddeck.launcher.FrontEndActivity", "DroidDeck")
        falso("pxplay", "psplay.grill.com", "psplay.grill.com.Inicio", "PXPlay")
        falso("peanuts", "dev.nxnative.android.peanuts", "dev.nxnative.android.peanuts.Launch", "Peanuts Native")
        falso("remontada", "com.ejemplo.remontada", "com.ejemplo.remontada.Inicio", "Remontada", "game")
        falso("tablero", "com.ejemplo.tablero", "com.ejemplo.tablero.Inicio", "Tablero")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
