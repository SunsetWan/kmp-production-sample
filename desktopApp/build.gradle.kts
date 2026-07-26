/*
 * Purpose: Configures the Compose Desktop JVM application and its native installers.
 * Architecture / dependencies: Consumes the shared KMP module, supplies Swing coroutine support, and
 * declares the desktop entry point used to package DMG, MSI, and DEB distributions.
 *
 * 用途：配置 Compose Desktop 的 JVM 应用以及各操作系统的原生安装包。
 * 架构与依赖：桌面端复用 shared KMP 模块，补充 Swing 协程支持，并声明生成 DMG、MSI 与 DEB
 * 安装包时使用的应用入口。
 */
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    dependencies {
        implementation(projects.shared)
        implementation(compose.desktop.currentOs)
        implementation(libs.kotlinx.coroutines.swing)
        implementation(libs.multiplatform.settings)
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.ktor.core)
    }
}

compose.desktop {
    application {
        mainClass = "com.github.jetbrains.rssreader.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "com.github.jetbrains.rssreader"
            packageVersion = "1.0.0"
        }
    }
}
