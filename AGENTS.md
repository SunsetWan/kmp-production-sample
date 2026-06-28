# Repository Guidelines

## 项目结构与模块组织

本仓库是 Kotlin Multiplatform RSS Reader 示例项目。`shared/` 放跨平台 Kotlin 代码、Compose UI、数据层、Redux 风格状态管理与公共资源，主要路径为 `shared/src/commonMain/kotlin` 和 `shared/src/commonMain/composeResources`。`androidApp/` 是 Android 应用入口与平台资源，代码在 `androidApp/src/main/kotlin`，资源在 `androidApp/src/main/res`。`iosApp/` 是 SwiftUI/Xcode 工程，视图位于 `iosApp/iosApp/View`，测试位于 `iosApp/iosAppTests` 和 `iosApp/iosAppUITests`。`desktopApp/` 是 Compose Desktop 入口，主类在 `desktopApp/src/main/kotlin`。

## 构建、测试与本地开发命令

- `./gradlew jvmTest`：运行 JVM 侧测试；这是 CI 的基础测试任务。
- `./gradlew :androidApp:assembleDebug`：构建 Android debug APK。
- `./gradlew :desktopApp:run`：本地启动桌面应用。
- `./gradlew :desktopApp:packageDmg`、`packageMsi`、`packageDeb`：分别生成 macOS、Windows、Linux 桌面安装包。
- `xcodebuild build -project iosApp/iosApp.xcodeproj -configuration Debug -scheme iosApp -sdk iphonesimulator -arch arm64 CODE_SIGNING_ALLOWED=NO`：构建 iOS 模拟器版本。

## 编码风格与命名约定

Kotlin 使用 4 空格缩进，包名保持 `com.github.jetbrains.rssreader` 层级。共享业务逻辑优先放入 `shared`，平台专属实现放入对应 source set 或应用模块。Compose/SwiftUI 视图使用清晰的名词式组件名，例如 `FeedList`、`PostRow`。Gradle 依赖版本集中维护在 `gradle/libs.versions.toml`，新增依赖时优先使用 version catalog。

## 测试指南

跨平台逻辑应优先补在 `shared/src/commonTest/kotlin` 或目标平台 test source set；iOS 原生行为放在 `iosAppTests`，UI 流程放在 `iosAppUITests`。测试命名应描述行为，例如 `FeedStoreRefreshTest` 或 `testRefreshUpdatesFeedList()`。提交前至少运行 `./gradlew jvmTest`；涉及平台入口时同步构建对应 Android、iOS 或 desktop 目标。

## 提交与 Pull Request 规范

现有历史以简短祈使句和说明性提交为主，例如 `Fix CI`、`Update readme`、`Refactor project structure...`。提交信息应聚焦一个变更点，避免混合无关重构。PR 需说明变更目的、影响模块、验证命令；UI 变更请附截图或录屏，构建/依赖变更请说明风险与回滚方式。关联 issue 时在描述中使用 `Fixes #123` 或 `Refs #123`。

## 安全与配置提示

不要提交本地签名文件、密钥或 `local.properties`。Android release 签名读取 `storePwd`、`keyAlias`、`keyPwd` 等本地属性；只在受控环境中配置。生成的 `build/`、安装包和 Xcode 派生数据应保持未跟踪。

## 代理教学任务

后续代理的主要任务是通过本仓库帮助用户学习 Kotlin Multiplatform。用户背景是 5 年 iOS 工程师，熟悉 Swift 和 SwiftUI，不熟悉 Objective-C；解释时应优先使用 Swift/SwiftUI 类比，不假设 Objective-C 知识。

教学应基于真实代码展开：从 `shared/` 理解跨平台业务逻辑、source set、依赖注入、网络和存储；从 `iosApp/` 对照 SwiftUI 接入 KMP framework 的方式；必要时比较 `androidApp/` 和 `desktopApp/` 如何复用共享层。

协作节奏应采用“提问 -> 预测 -> 查代码 -> 解释 -> 小练习”。不要直接长篇讲课；每次聚焦一个概念，先让用户预测文件、类型或执行流程的职责，再引用具体代码验证。解释时明确区分“iOS 已熟悉概念”和“KMP 新概念”，例如用 SwiftUI 的状态驱动 UI 类比 Compose，用 Swift Package/Xcode 工程经验辅助理解 Gradle 和 KMP framework 生成。

优先学习主题包括：Kotlin 与 Swift 的语法差异、KMP source sets、`shared` framework 暴露给 iOS 的机制、Compose Multiplatform 与 SwiftUI 的异同、Ktor 网络层、serialization、MultiplatformSettings、Redux 风格状态流，以及平台专属实现如何接入公共 API。

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

When the user types `$graphify`, invoke the `skill` tool with `skill: "graphify"` before doing anything else.

Rules:
- For codebase questions, first run `graphify query "<question>"` when graphify-out/graph.json exists. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- Dirty graphify-out/ files are expected after hooks or incremental updates; dirty graph files are not a reason to skip graphify. Only skip graphify if the task is about stale or incorrect graph output, or the user explicitly says not to use it.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
