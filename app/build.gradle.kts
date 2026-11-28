import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// App module build file (legacy equivalent: app/build.gradle with `apply plugin: ...`).
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)        // Compose compiler (Kotlin 2.x ships it as a plugin)
    alias(libs.plugins.kotlin.serialization)  // @Serializable code generation for kotlinx.serialization
    alias(libs.plugins.ksp)                   // Annotation processing for Room (replaces kapt)
}

// Release signing is driven by environment variables so secrets never live in the repo.
// scripts/build.sh and the GitHub Actions workflow both set these.
val keystorePath: String? = System.getenv("KEYSTORE_PATH")
val hasReleaseSigning = !keystorePath.isNullOrBlank() && file(keystorePath).exists()

android {
    namespace = "com.example.template"   // Package for the generated R / BuildConfig classes
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.template"
        minSdk = 34      // Android 14 — lets us use FGS types / POST_NOTIFICATIONS APIs without version checks
        targetSdk = 35   // Android 15 — edge-to-edge is enforced, so screens use Scaffold insets
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 is off to keep the template friction-free. If you enable it, Ktor + kotlinx.serialization
            // rules are already in proguard-rules.pro.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without signing env vars, Gradle produces app-release-unsigned.apk.
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            // Ktor/Netty-adjacent jars ship duplicate license/metadata files that collide in the APK.
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/INDEX.LIST",
                "/META-INF/DEPENDENCIES",
                "/META-INF/io.netty.versions.properties",
            )
        }
    }

    lint {
        abortOnError = true          // validate.sh fails on lint *errors*
        warningsAsErrors = false     // ...but not on warnings
        checkReleaseBuilds = false   // lint runs explicitly via `lintDebug`, not on every assembleRelease
        // Version-freshness checks go stale over time and shouldn't break a template's CI.
        disable += setOf(
            "GradleDependency",
            "NewerVersionAvailable",
            "AndroidGradlePluginVersion",
            "OldTargetApi",
            "InvalidPackage",        // Ktor server jars reference JVM-only packages it never uses on Android
        )
    }

    testOptions {
        // android.util.Log etc. return defaults instead of throwing "Method ... not mocked" in JVM tests.
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Room writes its schema JSON here on each build — commit it to track migrations.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // AndroidX core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose (BOM aligns versions)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)   // @Preview rendering, debug only

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Ktor client
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.logging)
    implementation(libs.ktor.serialization.kotlinx.json)

    // Ktor server (webhook)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.cors)

    // Kotlin
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // JVM unit tests (src/test)
    testImplementation(libs.junit)
    testImplementation(libs.ktor.client.mock)
}
