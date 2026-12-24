import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi) apply false
    `maven-publish`
}

android {
    namespace = "com.halil.ozel"
    compileSdk = 37

    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
        aarMetadata {
            // Required by tv-material and Compose.
            minCompileSdk = 35
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

kotlin {
    explicitApi()
    // Newer Kotlin metadata floods apps on AGP 8.x with D8 warnings. Stay on the language level
    // and standard library that tv-material uses.
    coreLibrariesVersion = libs.versions.kotlinMinimum.get()
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_1)
        apiVersion.set(KotlinVersion.KOTLIN_2_1)
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Robolectric trails new JDKs, so the tests run on 17 whatever java started Gradle.
tasks.withType<Test>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(17))
    })
}

dependencies {
    // Modifier, Color, and Shape appear in the public API, so consumers need these on their
    // classpath. Declare plain versions, not a BOM: versions from an implementation(platform())
    // are missing from the published API, and apps without their own BOM then fail to resolve it.
    api(libs.library.compose.ui)
    api(libs.library.compose.foundation)
    implementation(libs.tv.material)
    debugImplementation(libs.library.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.ext)
    testImplementation(libs.robolectric)
    testImplementation(libs.activity.compose)
    testImplementation(libs.library.compose.ui.test)
}

afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("release") {
                groupId = project.group.toString()
                artifactId = "android-tv-search-keyboard"
                version = project.version.toString()
                from(components["release"])
            }
        }
    }
}
