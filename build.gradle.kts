// Root build file — only declares plugin versions (resolved from gradle/libs.versions.toml).
// `apply false` = "make the plugin available, but let each module decide to apply it".
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
