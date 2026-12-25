pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Bisel"
include(":app", ":nucleo", ":samba")

// Solo para las pruebas en el Android virtual.
if (System.getenv("BISEL_CAPTURAS") != null) include(":falso")
