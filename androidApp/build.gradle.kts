/*
 * Purpose: Configures the installable Android application, its variants, signing, and runtime libraries.
 * Architecture / dependencies: Packages the Android composition root and Compose UI, consumes the
 * shared KMP module, and adds Android-only lifecycle, WorkManager, Koin, and coroutine integrations.
 *
 * 用途：配置可安装的 Android 应用，包括版本变体、签名方式以及运行时依赖。
 * 架构与依赖：该模块打包 Android 端的组装入口与 Compose UI，复用 shared KMP 模块，并补充
 * 生命周期、WorkManager、Koin 和 Android 协程等平台能力。
 */
import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
    dependencies {
        implementation(projects.shared)
        implementation(libs.activity.compose)
        implementation(libs.accompanist.swiperefresh)
        implementation(libs.kotlinx.coroutines.core)
        implementation(libs.kotlinx.coroutines.android)
        implementation(libs.koin.core)
        implementation(libs.koin.android)
        implementation(libs.work.runtime)
        implementation(libs.androidx.core.splashscreen)
        implementation(libs.napier)
        implementation(libs.multiplatform.settings)
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.ktor.core)
    }
}

android {
    namespace = "com.github.jetbrains.rssreader"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.github.jetbrains.rssreader"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 2
        versionName = "1.1"
    }

    signingConfigs {
        create("release") {
            storeFile = file("./key/key.jks")
            gradleLocalProperties(rootDir, providers).apply {
                storePassword = getProperty("storePwd")
                keyAlias = getProperty("keyAlias")
                keyPassword = getProperty("keyPwd")
            }
        }
    }

    buildTypes {
        create("debugPG") {
            isDebuggable = false
            isMinifyEnabled = true
            versionNameSuffix = " debugPG"
            matchingFallbacks.add("debug")

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                file("proguard-rules.pro")
            )
        }
        release {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                file("proguard-rules.pro")
            )
        }
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
