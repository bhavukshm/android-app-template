// settings.gradle.kts — declares WHERE plugins/libraries come from and WHICH modules exist.
// (Legacy equivalent: settings.gradle + the `repositories {}` block in the root build.gradle.)
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Forbid per-module repositories so every module resolves from the same places.
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "android-app-template"

// Single Gradle module. The "modules" (core/ui, core/network, ...) are Kotlin *packages*
// inside :app so any folder can be copied into another project without Gradle surgery.
include(":app")
