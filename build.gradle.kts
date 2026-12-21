import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application") version "9.0.1"
    id("org.jetbrains.kotlin.android") version "2.4.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.0"
}


val localProperties = Properties().apply {
    val propertiesFile = rootProject.file("local.properties")
    if (propertiesFile.isFile) propertiesFile.inputStream().use { load(it) }
}
val mezuraSourcePath = providers.gradleProperty("mezuraSourceDir").orNull
    ?: localProperties.getProperty("mezuraSourceDir")
    ?: error("Set mezuraSourceDir to the Mezura checkout in local.properties or with -PmezuraSourceDir.")
val mezuraMain = rootProject.file(mezuraSourcePath).resolve("app/src/main")
require(mezuraMain.resolve("kotlin").isDirectory) {
    "Mezura shared Android sources were not found at ${mezuraMain.absolutePath}."
}

val signingProperties = Properties().apply {
    val propertiesFile = rootProject.file("keystore.properties")
    if (propertiesFile.exists()) propertiesFile.inputStream().use { load(it) }
}
val hasReleaseSigning = signingProperties.getProperty("storeFile") != null

val sharedSources = layout.buildDirectory.dir("generated/mezura")
val prepareSharedReading by tasks.registering(Sync::class) {
    duplicatesStrategy = DuplicatesStrategy.FAIL
    val overrides = layout.projectDirectory.dir("shared-overrides/kotlin").asFile
    from(mezuraMain.resolve("kotlin")) {
        exclude { it.file.isFile && overrides.resolve(it.relativePath.pathString).isFile }
        into("kotlin")
    }
    from(layout.projectDirectory.dir("shared-overrides/kotlin")) { into("kotlin") }
    into(sharedSources)
    inputs.dir(layout.projectDirectory.dir("shared-overrides/kotlin"))
    doLast {
        overrides.walkTopDown().filter { it.isFile }.forEach { source ->
            val destination = sharedSources.get().dir("kotlin").asFile.resolve(source.relativeTo(overrides))
            check(destination.isFile && source.readBytes().contentEquals(destination.readBytes())) {
                "Shared override was not copied: ${source.relativeTo(overrides)}"
            }
        }
    }
}

android {
    namespace = "rocks.ndot.widgets"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.instrument.pagetrace"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "1.0.7"
        buildConfigField("boolean", "IS_PAGE_TRACE", "true")
        buildConfigField("String", "READING_APP_NAME", "\"Page Trace\"")
    }

    sourceSets.named("main") {
        java.srcDir(sharedSources.get().dir("kotlin").asFile)
        res.srcDir(mezuraMain.resolve("res"))
        assets.srcDir(mezuraMain.resolve("assets"))
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        compose = true
        buildConfig = true
    }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(prepareSharedReading)
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.ui:ui:1.11.4")
    implementation("androidx.compose.foundation:foundation:1.11.4")
    implementation("androidx.compose.animation:animation:1.11.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    testImplementation("junit:junit:4.13.2")
}
