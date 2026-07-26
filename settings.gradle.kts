/*
 * Purpose: Defines the Gradle build identity, repositories, toolchain resolver, and included modules.
 * Architecture / dependencies: It is the build's entry configuration; type-safe project accessors
 * connect the shared, Android, and desktop modules while plugin and library resolution stay centralized.
 *
 * 用途：定义 Gradle 构建名称、仓库来源、JDK 工具链解析器以及参与构建的模块。
 * 架构与依赖：这是整个构建的入口配置；类型安全的项目访问器把 shared、Android 与桌面模块
 * 连接起来，同时统一管理插件和依赖的解析位置。
 */
rootProject.name = "RssReader"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

include(":shared")
include(":androidApp")
include(":desktopApp")
