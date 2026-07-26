/*
 * Purpose: Declares the repository-wide Gradle plugin aliases without applying them at the root.
 * Architecture / dependencies: Centralizes plugin versions from the version catalog so each app
 * and KMP subproject can opt into the same Android, Kotlin, Compose, and serialization toolchain.
 *
 * 用途：集中声明整个仓库会用到的 Gradle 插件，但不在根工程直接应用。
 * 架构与依赖：插件版本统一来自 version catalog，各应用与 KMP 子模块按需启用，从而共享一致的
 * Android、Kotlin、Compose 和序列化构建工具链。
 */
plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.multiplatform.library) apply false
    alias(libs.plugins.kotlinx.serialization) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
    alias(libs.plugins.compose.compiler) apply false
}
