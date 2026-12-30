import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val hasReleaseKeystore = keystorePropertiesFile.exists()
val releaseKeystoreValues = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .associateWith { keystoreProperties.getProperty(it)?.trim().orEmpty() }
if (hasReleaseKeystore) {
    val missingKeys = releaseKeystoreValues.filterValues { it.isBlank() }.keys
    if (missingKeys.isNotEmpty()) {
        throw GradleException(
            "keystore.properties is missing required keys: ${missingKeys.joinToString()}",
        )
    }
    val releaseKeystoreFile = rootProject.file(releaseKeystoreValues.getValue("storeFile"))
    if (!releaseKeystoreFile.isFile) {
        throw GradleException("Release keystore not found: ${releaseKeystoreFile.absolutePath}")
    }
}
val allowDebugReleaseSigning =
    providers.gradleProperty("cliuwu.allowDebugReleaseSigning").orNull == "true"
gradle.taskGraph.whenReady {
    val wantsRelease = allTasks.any { task ->
        task.project == project &&
            task.name.contains("Release", ignoreCase = true) &&
            (task.name.startsWith("assemble") ||
                task.name.startsWith("bundle") ||
                task.name.startsWith("package") ||
                task.name.startsWith("sign"))
    }
    if (wantsRelease && !hasReleaseKeystore && !allowDebugReleaseSigning) {
        throw GradleException(
            "Release signing is not configured. Create keystore.properties with " +
                "storeFile/storePassword/keyAlias/keyPassword, or pass " +
                "-Pcliuwu.allowDebugReleaseSigning=true for local non-shippable smoke builds.",
        )
    }
}

android {
    namespace = "com.cliuwu.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.cliuwu.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file(releaseKeystoreValues.getValue("storeFile"))
                storePassword = releaseKeystoreValues.getValue("storePassword")
                keyAlias = releaseKeystoreValues.getValue("keyAlias")
                keyPassword = releaseKeystoreValues.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
                ?: if (allowDebugReleaseSigning) signingConfigs.getByName("debug") else null
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.mpv.android.lib)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
