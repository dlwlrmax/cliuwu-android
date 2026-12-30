import java.util.Properties
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.provider.Property
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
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
val validateReleaseSigning = tasks.register<ValidateReleaseSigning>("validateReleaseSigning") {
    keystorePropertiesPath.set(keystorePropertiesFile.absolutePath)
    allowDebugSigning.set(
        providers.gradleProperty("cliuwu.allowDebugReleaseSigning")
            .map { it == "true" }
            .orElse(false),
    )
}
tasks.configureEach {
    if (name != "validateReleaseSigning" &&
        name.contains("Release", ignoreCase = true) &&
        (name.startsWith("assemble") ||
            name.startsWith("bundle") ||
            name.startsWith("package") ||
            name.startsWith("sign") ||
            name.startsWith("install"))
    ) {
        dependsOn(validateReleaseSigning)
    }
}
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

val (releaseVersionName, derivedVersionCode) = run {
    val raw = providers.gradleProperty("cliuwu.versionName").orNull
    if (raw == null || raw.isBlank()) {
        "0.1.0" to 100
    } else {
        val normalized = raw.removePrefix("v")
        val match = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)$").matchEntire(normalized)
            ?: throw GradleException("Invalid cliuwu.versionName '$raw': expected X.Y.Z")
        val major = match.groupValues[1].toIntOrNull()
        val minor = match.groupValues[2].toIntOrNull()
        val patch = match.groupValues[3].toIntOrNull()
        if (major == null || minor == null || patch == null ||
            major < 0 || minor !in 0..99 || patch !in 0..99
        ) {
            throw GradleException(
                "Invalid cliuwu.versionName '$raw': components must be numeric with minor/patch 0..99",
            )
        }
        val code = major.toLong() * 10000L + minor * 100L + patch
        if (code !in 1L..2_100_000_000L) {
            throw GradleException("Invalid cliuwu.versionName '$raw': derived versionCode out of range")
        }
        normalized to code.toInt()
    }
}
val releaseVersionCode = run {
    val raw = providers.gradleProperty("cliuwu.versionCode").orNull
    if (raw == null || raw.isBlank()) {
        derivedVersionCode
    } else {
        val parsed = raw.toIntOrNull()
            ?: throw GradleException("Invalid cliuwu.versionCode '$raw': expected integer")
        if (parsed !in 1..2_100_000_000) {
            throw GradleException("Invalid cliuwu.versionCode '$raw': expected 1..2100000000")
        }
        parsed
    }
}
val targetAbi = providers.gradleProperty("cliuwu.targetAbi").orNull?.takeIf { it.isNotBlank() }
val allowedAbis = setOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
if (targetAbi != null && targetAbi !in allowedAbis) {
    throw GradleException("Unsupported cliuwu.targetAbi: $targetAbi")
}

val defaultAddonsOverride = providers.gradleProperty("cliuwu.defaultAddonsFile").orNull?.takeIf { it.isNotBlank() }
val defaultAddonsSource = defaultAddonsOverride?.let { rootProject.file(it) }
    ?: rootProject.file("default-addons.local.json").takeIf { it.isFile }
    ?: layout.projectDirectory.file("src/main/default-addons.json").asFile
if (!defaultAddonsSource.isFile) {
    throw GradleException("Default addons file not found: ${defaultAddonsSource.absolutePath}")
}
val generateDefaultAddonsRes = tasks.register<GenerateDefaultAddonsRes>("generateDefaultAddonsRes") {
    sourceFile.set(defaultAddonsSource)
}

android {
    namespace = "com.cliuwu.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.cliuwu.app"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseVersionCode
        versionName = releaseVersionName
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
            isMinifyEnabled = true
            isShrinkResources = true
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
            targetAbi?.let { abi ->
                (allowedAbis - abi).forEach { excluded -> excludes += "lib/$excluded/**" }
            }
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(
            generateDefaultAddonsRes,
            GenerateDefaultAddonsRes::outputDirectory,
        )
    }
}

abstract class ValidateReleaseSigning : DefaultTask() {
    @get:org.gradle.api.tasks.Input
    abstract val keystorePropertiesPath: Property<String>

    @get:org.gradle.api.tasks.Input
    abstract val allowDebugSigning: Property<Boolean>

    @TaskAction
    fun validate() {
        val configured = File(keystorePropertiesPath.get()).isFile
        if (!configured && !allowDebugSigning.get()) {
            throw GradleException(
                "Release signing is not configured. Create keystore.properties with " +
                    "storeFile/storePassword/keyAlias/keyPassword, or pass " +
                    "-Pcliuwu.allowDebugReleaseSigning=true for local non-shippable smoke builds.",
            )
        }
    }
}

abstract class GenerateDefaultAddonsRes : DefaultTask() {
    @get:InputFile
    abstract val sourceFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val root = outputDirectory.get().asFile
        if (root.exists()) root.deleteRecursively()
        val raw = root.resolve("raw").apply { mkdirs() }
        sourceFile.get().asFile.copyTo(raw.resolve("default_addons.json"), overwrite = true)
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
