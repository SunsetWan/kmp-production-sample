# iOS + Kotlin Multiplatform 技术架构深度调研

> 调研日期：2026-07-27
>
> 源码基线：`3ce974a2f98022eb29e982568e244433570db33f`
>
> 面向读者：有 5 年 iOS / Swift / SwiftUI 经验、正在系统学习 Kotlin 与 KMP 的工程师

## 1. 调研方法与证据等级

本文先通过仓库现有的 `graphify-out/graph.json` 查询跨文件关系，再回到源码逐项核实；语言、构建和互操作机制只采用 Kotlin、JetBrains、Apple 及所用库维护者的一手资料。

为了避免把“代码做了什么”和“我认为这样设计意味着什么”混在一起，全文使用三种标签：

- **【源码事实】**：可以直接在当前仓库中定位的实现或配置。
- **【官方机制】**：由 Kotlin、JetBrains、Apple 或依赖库官方资料定义的行为。
- **【推断 / 评估】**：由前两类证据推导出的架构含义、风险或改进优先级；不是仓库作者明示的设计承诺。

本文把当前源码作为唯一现状。README 只作为历史意图参考，不能覆盖实时实现。

## 2. 一句话结论

这是一个**以 `shared` KMP 模块为中心、共享数据层 + 业务状态 + Android/Desktop Compose UI，同时保留原生 SwiftUI iOS UI** 的 RSS Reader。iOS 通过 Kotlin/Native 生成的静态 `RssReader.framework` 调用共享代码，用一个手写 `CFlow` 适配层把 Kotlin `StateFlow` / `SharedFlow` 转成 Swift 回调，再由 `ObservableObject` + `@Published` 接入 SwiftUI。

它的核心风格可以概括为：

1. **单一共享模块，而非多模块 Clean Architecture**：领域模型、网络、持久化、状态容器、Compose UI 和 iOS bridge 都在 `shared` 中。
2. **单向数据流 / Redux-like 状态机**：SwiftUI 或 Compose 发出 `FeedAction`，`FeedStore` 同步归约状态并启动异步工作；状态通过 `StateFlow` 回流，错误先通过 `SharedFlow(replay = 0)` 回流，再由 iOS adapter 写入 `@Published`。
3. **平台组装根 + 共享实现**：平台负责选择 Ktor engine、持久化实现和启动 Koin；iOS 的组装代码位于 `shared/src/iosMain`，Android/Desktop 的组装代码位于各自 app 模块。
4. **本地直连 framework**：Xcode build phase 调用 Gradle，生成并链接静态 `RssReader.framework`，不是 CocoaPods，也没有启用仍处于 Alpha 的 Swift export。

关键源码入口：

- Gradle/KMP 目标：[shared/build.gradle.kts](../../shared/build.gradle.kts)
- iOS 启动与 SwiftUI bridge：[iosApp/iosApp/RSSApp.swift](../../iosApp/iosApp/RSSApp.swift)
- iOS 平台依赖组装：[shared/src/iosMain/kotlin/com/github/jetbrains/rssreader/KoinHelper.kt](../../shared/src/iosMain/kotlin/com/github/jetbrains/rssreader/KoinHelper.kt)
- 状态机：[shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/FeedStore.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/FeedStore.kt)
- 数据编排：[shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/core/RssReader.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/core/RssReader.kt)
- 网络与 XML：[HttpClient.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/core/HttpClient.kt)、[FeedLoader.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/datasource/network/FeedLoader.kt)
- 缓存：[FeedStorage.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/datasource/storage/FeedStorage.kt)
- Flow bridge：[IosReduxUtils.kt](../../shared/src/iosMain/kotlin/com/github/jetbrains/rssreader/app/IosReduxUtils.kt)、[CFlow.kt](../../shared/src/iosMain/kotlin/com/github/jetbrains/rssreader/core/CFlow.kt)

关键结论的精确定位（行号基于本文调研完成时的注释后源码）：

| 结论 | 直接证据 |
|---|---|
| Apple targets 与静态 framework | [`shared/build.gradle.kts:35`](../../shared/build.gradle.kts#L35) |
| Xcode 调用 `embedAndSignAppleFrameworkForXcode` | [`project.pbxproj:337`](../../iosApp/iosApp.xcodeproj/project.pbxproj#L337) |
| iOS 启动 Koin、创建 Swift store | [`RSSApp.swift:32`](../../iosApp/iosApp/RSSApp.swift#L32) |
| iOS `NSUserDefaults` composition root | [`KoinHelper.kt:25`](../../shared/src/iosMain/kotlin/com/github/jetbrains/rssreader/KoinHelper.kt#L25) |
| `CFlow` watcher 与取消句柄 | [`CFlow.kt:23`](../../shared/src/iosMain/kotlin/com/github/jetbrains/rssreader/core/CFlow.kt#L23) |
| state/action/effect 与 reducer | [`FeedStore.kt:23`](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/FeedStore.kt#L23)、[`FeedStore.kt:56`](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/FeedStore.kt#L56) |
| cache/network 协调及并发刷新 | [`RssReader.kt:27`](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/core/RssReader.kt#L27) |
| Ktor XML content negotiation | [`HttpClient.kt:26`](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/core/HttpClient.kt#L26) |
| 全量 JSON cache | [`FeedStorage.kt:26`](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/datasource/storage/FeedStorage.kt#L26) |
| iOS 首屏强刷 vs Compose 首屏 cache-first | [`MainFeedView.swift:92`](../../iosApp/iosApp/View/MainFeedView.swift#L92)、[`Screen.kt:78`](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/ui/Screen.kt#L78) |

## 3. 模块、target 与 source set

### 3.1 仓库级模块

**【源码事实】** `settings.gradle.kts` 注册了三个 Gradle 模块：

- `:shared`：Kotlin Multiplatform library。
- `:androidApp`：Android application。
- `:desktopApp`：JVM / Compose Desktop application。

`iosApp` 是独立 Xcode 工程，不是 Gradle 子模块。它消费 `:shared` 生成的 Apple framework。

**【源码事实】** 当前不存在 web 模块或 JS/Wasm target。README 中的 web/React 描述不是当前仓库结构。

### 3.2 `shared` 的 target

**【源码事实】** [shared/build.gradle.kts](../../shared/build.gradle.kts) 声明：

- Android library target；
- `iosArm64()`：真机 arm64；
- `iosSimulatorArm64()`：Apple Silicon 模拟器；
- `jvm()`：Desktop/JVM。

两个 iOS target 都输出：

```kotlin
binaries.framework {
    baseName = "RssReader"
    isStatic = true
}
```

因此 iOS 消费的是名为 `RssReader` 的**静态 Kotlin/Native framework**。当前没有 `iosX64()`，所以没有为 Intel Mac 模拟器单独产出 x64 slice；CI 也明确使用 arm64 模拟器构建。

**【官方机制】** KMP source set 是一组带有 target、依赖与编译选项的源码；`commonMain` 会参与所有已声明 target 的编译，而 Kotlin Gradle Plugin 会为 `iosArm64` 与 `iosSimulatorArm64` 自动建立共享的 `iosMain` 中间 source set。参见 Kotlin 官方的 [KMP 项目结构基础](https://kotlinlang.org/docs/multiplatform/multiplatform-discover-project.html) 与 [分层 source set](https://kotlinlang.org/docs/multiplatform/multiplatform-hierarchy.html)。

### 3.3 source set 的实际职责

| Source set / 模块 | 当前职责 | 关键依赖或平台能力 |
|---|---|---|
| `shared/commonMain` | RSS domain、Ktor client 配置、XML/JSON 序列化、缓存抽象、`RssReader`、`FeedStore`、Compose UI | coroutines、Ktor core、serialization、xmlutil、Multiplatform Settings、Koin、Compose |
| `shared/iosMain` | iOS Koin 组装、`NSUserDefaults` 适配、Kotlin Flow → Swift callback bridge | Darwin engine、Foundation `NSUserDefaults`、Kotlin/Native interop |
| `shared/androidMain` | 当前没有 Kotlin 源文件；只为 Android 选择 OkHttp engine | `ktor-client-okhttp` |
| `shared/jvmMain` | 当前没有 Kotlin 源文件；只为 JVM 选择 OkHttp engine | `ktor-client-okhttp` |
| `iosApp` | 原生 SwiftUI、导航、列表、图片、alert/toast、KMP 状态映射 | `RssReader.framework`、URLImage、Introspect |
| `androidApp` | Android composition root、WorkManager、应用入口 | Shared Compose UI、SharedPreferences、Koin Android |
| `desktopApp` | Desktop composition root、窗口与安装包入口 | Shared Compose UI、进程内 `PropertiesSettings(Properties())` |

**【官方机制】** 声明在 `commonMain` 的 multiplatform 依赖会传播到依赖它的 source set；平台 engine 则放在 `iosMain` / `androidMain` / `jvmMain`。这与 Kotlin 官方 [添加 multiplatform 依赖](https://kotlinlang.org/docs/multiplatform/multiplatform-add-dependencies.html) 的模型一致。

**【推断 / 评估】** `shared` 是“纵向功能齐全的共享单体”，不是严格的 `domain/data/presentation` Gradle 多模块。好处是示例小、导航成本低；代价是：

- iOS 只使用共享数据与状态，却仍会编译 `commonMain` 中的 Compose UI 及其依赖；
- framework 的可见 API 容易比 iOS 真正需要的表面积更大；
- data 层依赖具体类，状态层很难只靠小型 fake 做单元测试。

### 3.4 模块与编译依赖图

```plantuml
@startuml
title KMP 模块、source set 与平台产物
left to right direction
skinparam componentStyle rectangle
skinparam shadowing false

package "Gradle build" {
  component ":shared / commonMain" as common {
    [Domain models]
    [Ktor + XML]
    [FeedStorage]
    [RssReader]
    [FeedStore]
    [Compose UI]
  }

  component ":shared / iosMain" as iosMain {
    [KoinHelper]
    [NSUserDefaults adapter]
    [CFlow bridge]
  }

  component ":shared / androidMain" as androidMain
  component ":shared / jvmMain" as jvmMain
  component ":shared Android library" as sharedAndroid
  component ":shared JVM artifact" as sharedJvm
  component ":androidApp" as androidApp
  component ":desktopApp" as desktopApp
  artifact "RssReader.framework\nKotlin/Native, static" as framework
}

component "iosApp\nXcode + SwiftUI" as iosApp

iosMain ..> common : depends on / compiles with
androidMain ..> common : depends on / compiles with
jvmMain ..> common : depends on / compiles with

common --> framework : iosArm64 +\niosSimulatorArm64
iosMain --> framework : Apple-specific code
iosApp --> framework : import RssReader\nstatic link

common --> sharedAndroid : shared common code
androidMain --> sharedAndroid : OkHttp engine selected
androidApp --> sharedAndroid : Gradle project dependency\nshared Compose UI

common --> sharedJvm : shared common code
jvmMain --> sharedJvm : OkHttp engine selected
desktopApp --> sharedJvm : Gradle project dependency\nshared Compose UI

note bottom of iosApp
  iOS 保留原生 SwiftUI；
  不渲染 commonMain 的 Compose UI
end note
@enduml
```

## 4. Xcode 如何拿到 Kotlin framework

### 4.1 本地直接集成

**【源码事实】** Xcode 工程的 Run Script phase 执行：

```sh
if [ "YES" = "$OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED" ]; then
  exit 0
fi
cd "$SRCROOT/.."
./gradlew :shared:embedAndSignAppleFrameworkForXcode
```

同一工程还配置：

- `FRAMEWORK_SEARCH_PATHS = $(SRCROOT)/../shared/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`；
- `OTHER_LDFLAGS` 使用 `-framework RssReader`；
- Swift 侧通过 `import RssReader` 使用生成 API。

证据见 [iosApp.xcodeproj/project.pbxproj](../../iosApp/iosApp.xcodeproj/project.pbxproj)。

**【官方机制】** `binaries.framework` 会注册 `embedAndSignAppleFrameworkForXcode`；把该任务放入 Xcode Build Phases 后，Kotlin 产物会在 iOS build 前生成并复制到 Xcode 所需位置。`OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED` guard 用于避免 IDE 已先构建 framework 时重复执行。参见 Kotlin 官方 [Direct integration](https://kotlinlang.org/docs/multiplatform/multiplatform-direct-integration.html) 与 [iOS integration methods](https://kotlinlang.org/docs/multiplatform/multiplatform-ios-integration-overview.html)。

### 4.2 当前使用的是 Objective-C bridge，不是 Swift export

**【源码事实】** Swift 中出现 `KoinHelperKt.doInitKoin()`、`FeedAction.Refresh(...)` 等生成名称；这正是 Kotlin/Native framework 经 Objective-C header 暴露给 Swift 的形态。

**【官方机制】** 当前稳定路径是 Kotlin/Native 经 Objective-C 与 Swift 间接互操作；Kotlin class、top-level function、集合、nullability 和异常都会发生映射。`@HiddenFromObjC` 可以阻止声明出现在 Objective-C/Swift API 中。参见 Kotlin 官方 [Swift/Objective-C interoperability](https://kotlinlang.org/docs/native-objc-interop.html) 与 [Kotlin/Native as an Apple framework](https://kotlinlang.org/docs/apple-framework.html)。

**【源码事实】** `FeedLoader` 使用 `@HiddenFromObjC`，说明它是 KMP 内部网络 adapter；SwiftUI 应通过 `FeedStore` / `RssReader` façade 访问能力，而不应直接依赖 Ktor。

**【验证事实】** 本次 iOS build 生成的 `RssReader.h` 有 10,356 行。暴露面不只来自 `api(libs.koin.core)`：header 还包含 Ktor、coroutines、`FeedStorage`、Compose resources / `Screen` 等当前 SwiftUI 并不直接使用的类型。`FeedLoader` 本身被隐藏，但 public `RssReader` initializer 的该参数在 Objective-C header 中退化为无类型语义的 `id`。

**【推断 / 评估】** `api(libs.koin.core)`、公开的 `KoinHelper : KoinComponent`，以及把 data、state 与 Compose UI 放在同一个 framework，共同扩大了 Swift 可见表面积。若将来把 `shared` 当公共 SDK 发布，应重新审视哪些依赖必须为 `api`、哪些声明应隐藏，以及是否只暴露一层 Swift-friendly façade；`@HiddenFromObjC` 也应和引用该类型的 public signature 一起审查，不能只看被标注的类本身。

### 4.3 构建时序

```plantuml
@startuml
title Xcode → Gradle → 静态 Kotlin/Native framework
skinparam shadowing false

actor Developer
participant Xcode
participant "Run Script phase" as Script
participant "Gradle :shared" as Gradle
participant "Kotlin/Native compiler" as Konan
collections "shared/build/xcode-frameworks/\n${CONFIGURATION}/${SDK_NAME}" as Output
participant "Xcode linker" as Linker

Developer -> Xcode : Build iosApp
Xcode -> Script : execute before Compile Sources
alt OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED == YES
  Script --> Xcode : skip duplicate Gradle build
else normal Xcode build
  Script -> Gradle : embedAndSignAppleFrameworkForXcode
  Gradle -> Konan : compile commonMain + iosMain\nfor selected Apple target
  Konan --> Gradle : static RssReader.framework
  Gradle -> Output : copy framework for Xcode
end
Xcode -> Linker : compile Swift sources
Linker -> Output : search via FRAMEWORK_SEARCH_PATHS
Linker --> Xcode : link -framework RssReader
Xcode --> Developer : iosApp.app
@enduml
```

## 5. iOS 启动、依赖注入与 composition root

### 5.1 启动链

**【源码事实】** [RSSApp.swift](../../iosApp/iosApp/RSSApp.swift) 的 `@main RSSApp.init()` 按顺序：

1. 调用 `KoinHelperKt.doInitKoin()`；
2. 创建 `KoinHelper`；
3. 从 Koin 取得 `RssReader` 与 `FeedStore`；
4. 用 Kotlin `FeedStore` 创建 Swift `ObservableFeedStore`；
5. 把该对象作为 `environmentObject` 注入 `RootView`。

**【源码事实】** [KoinHelper.kt](../../shared/src/iosMain/kotlin/com/github/jetbrains/rssreader/KoinHelper.kt) 的 iOS module 注册为 singleton：

- `HttpClient(false)`；
- `FeedLoader`；
- `FeedStorage(NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults()), Json(...))`；
- `RssReader`；
- `FeedStore`。

**【官方机制】** Koin 的 `startKoin { modules(...) }` 注册全局 context；`single` 在该 context 内提供 singleton。参见 Koin 官方 [Start Koin](https://insert-koin.io/docs/reference/koin-core/start-koin/) 与 [Kotlin Multiplatform setup](https://insert-koin.io/docs/reference/koin-core/kmp-setup/)。

**【推断 / 评估】** 这意味着 `FeedStore`、`RssReader`、cache 和 `HttpClient` 的预期生命周期都是整段 app session。`RSSApp.init()` 正常只执行一次，因此全局 Koin 与当前生命周期相容；Preview、重复测试启动或多实例 SDK 场景则需要隔离 Koin context，否则容易出现“已经启动”的全局状态问题。

`RSSApp` 还把 `RssReader` 保存在 `rss` 属性中，但当前 Swift 源码没有使用它；所有 UI 操作都经 `FeedStore`。这个未使用引用既不是生命周期所需，也额外示范了一条可绕过 store 的直接数据入口，适合在收窄 Swift façade 时删除。

### 5.2 平台组装策略并不完全对称

**【源码事实】**

- iOS 的 composition root 写在 `shared/iosMain/KoinHelper.kt`；
- Android 在 `androidApp` 中用 `SharedPreferencesSettings` 和 `buildRssReader()` 组装；
- Desktop 在 `desktopApp/Main.kt` 中用 `PropertiesSettings` 组装。

**【官方机制】** KMP 官方给出的平台能力接入方式包括 `expect/actual`、公共 interface + 平台实现、不同平台入口组装以及 DI。当前项目主要选择了“公共实现 + 不同平台入口组装”，而非 `expect/actual`。参见 [Use platform-specific APIs](https://kotlinlang.org/docs/multiplatform/multiplatform-connect-to-apis.html)。

**【推断 / 评估】** iOS 为了给 Swift 提供零参数 `KoinHelper()`，把组装根放回了 `shared`；Android/Desktop 则在 app module 组装。它能工作，但新依赖需要在三个位置保持一致。当前三个平台的默认 feed、JSON 选项、logger 开关等存在漂移风险。

## 6. SwiftUI ↔ Kotlin 状态边界

### 6.1 Kotlin 侧：状态与事件

**【源码事实】** [NanoRedux.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/NanoRedux.kt) 只定义三个 marker interface 和一个 `Store` contract：

- `observeState(): StateFlow<S>`；
- `observeSideEffect(): Flow<E>`；
- `dispatch(action: A)`。

**【源码事实】** [FeedStore.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/FeedStore.kt) 提供：

- `FeedState`：`progress`、`feeds`、`selectedFeed`；
- `FeedAction` sealed hierarchy：Refresh、Add、Delete、SelectFeed、Data、Error；
- `FeedSideEffect.Error`：设计为瞬时提示的错误事件；
- `MutableStateFlow`：持有并广播最新状态；
- `MutableSharedFlow`：广播不属于长期状态的一次性 side effect。

**【官方机制】** `StateFlow` 是始终持有最新值的 hot flow，适合 UI state；`SharedFlow` 是向活跃订阅者广播事件的 hot flow。hot flow 不会自行完成，collection 生命周期必须由调用方取消。参见 Kotlin 官方 [Flows](https://kotlinlang.org/docs/coroutines-flow.html) 与 [`StateFlow` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-state-flow/)。

### 6.2 Kotlin → Swift：手写 `CFlow`

**【源码事实】** `watchState()` / `watchSideEffect()` 把原始 Flow 包装成 `CFlow<T>`。`CFlow.watch`：

1. 创建一个 `Job`；
2. `onEach` 把每个 Kotlin value 交给 Swift closure；
3. 在 `Dispatchers.Main` 上 `launchIn`；
4. 返回 `Closeable`，其 `close()` 取消该 Job。

**【源码事实】** Swift `ObservableFeedStore` 保存两个 `Closeable`，分别监听 state 与 side effect；closure 使用 `[weak self]`，并在 `deinit` 中关闭 watcher。

**【推断 / 评估】** 这是一个小而清晰的生命周期桥：

- Swift 不需要理解 Kotlin `FlowCollector`；
- Kotlin 保证 callback 在 Main dispatcher 上发生，满足 SwiftUI 状态更新的线程要求；
- Swift watcher 的取消不会取消 `FeedStore` 已启动的网络工作，它只停止该订阅；
- `FeedStore` 自身创建 app-scope coroutine context，但没有显式的 `close()` / lifecycle owner。作为 Koin singleton 时等同于 app-lifetime；若未来把 store 改成页面级实例，需要补上 scope 取消策略。

Kotlin 官方强调 `Job` 与结构化并发用于绑定任务生命周期，参见 [Coroutines basics](https://kotlinlang.org/docs/coroutines-basics.html) 和 [Cancellation and timeouts](https://kotlinlang.org/docs/cancellation-and-timeouts.html)。

需要区分“store 的异步 scope”和“`dispatch` 调用线程”：`CoroutineScope(Dispatchers.Main)` 只约束 `launch` 出去的工作，`dispatch()` 开头的同步 `state.value` 读取、reducer 计算和最终写入都发生在调用者线程。当前 SwiftUI 与 Compose 入口在主线程调用，所以实际链路成立；但 API 本身没有 `@MainThread`、dispatcher 切换或原子 reducer 保护，若未来从多个后台线程并发 dispatch，可能发生 read-modify-write 竞争。

### 6.3 Swift 侧：Combine/SwiftUI 适配

**【源码事实】** `ObservableFeedStore` 遵循 `ObservableObject`，把 Kotlin state/effect 写入两个 `@Published` 属性；`RSSApp` 在祖先 view 注入 `.environmentObject(store)`，`StoreConnector` 与 `RootView` 用 `@EnvironmentObject` 读取。

**【官方机制】**

- Apple 将 `ObservableObject` 定义为“在对象改变前发出 publisher 的对象类型”；`@Published` 会创建属性 publisher：[Sosumi: ObservableObject](https://sosumi.ai/documentation/combine/observableobject)、[Sosumi: Published](https://sosumi.ai/documentation/combine/published)。
- `@EnvironmentObject` 由祖先 view 提供，并在 observable object 改变时使当前 view 失效：[Sosumi: EnvironmentObject](https://sosumi.ai/documentation/swiftui/environmentobject)。
- `RootView.onReceive(store.$sideEffect)` 对 publisher 的每次 emission 执行动作：[Sosumi: onReceive](https://sosumi.ai/documentation/swiftui/view/onreceive%28_%3Aperform%3A%29)。

### 6.4 `ConnectedView` 的作用

**【源码事实】** iOS 自己实现了一个极小的 Redux connector：

- `ConnectedView.map(state:dispatch:)` 把全局 Kotlin `FeedState` 映射为 view-specific `Props`；
- `StoreConnector` 从 environment 取 store；
- SwiftUI view 只拿渲染所需值与 closure。

这很像把 TCA 的 `ViewStore` / scoped state 思路手写成约 30 行代码，但项目并没有依赖或实现 TCA；TCA 只能作为 iOS 学习类比，不能当作当前架构事实。

### 6.5 跨边界与生命周期图

```plantuml
@startuml
title Kotlin Flow 到 SwiftUI 的边界与生命周期
left to right direction
skinparam componentStyle rectangle
skinparam shadowing false

component "FeedStore (Kotlin singleton)" as store {
  [MutableStateFlow<FeedState>] as state
  [MutableSharedFlow<FeedSideEffect>] as effect
  [CoroutineScope(Dispatchers.Main)] as storeScope
}

component "iosMain bridge" as bridge {
  [watchState / watchSideEffect] as wrappers
  [CFlow.watch] as watch
  [Job + Main dispatcher] as watcherJob
  [Closeable] as closeable
}

component "ObservableFeedStore (Swift)" as observable {
  [@Published state] as publishedState
  [@Published sideEffect] as publishedEffect
}

component "SwiftUI tree" as swiftui {
  [RSSApp.environmentObject] as env
  [StoreConnector / MainFeedView] as mainView
  [RootView.onReceive] as rootView
}

state --> wrappers
effect --> wrappers
wrappers --> watch
watch --> watcherJob
watcherJob --> publishedState : state callback
watcherJob --> publishedEffect : effect callback
watch --> closeable

publishedState --> env : ObservableObject change
publishedEffect --> env : ObservableObject change
env --> mainView : render latest state
env --> rootView : show transient error

observable --> closeable : retains 2 handles
observable ..> closeable : deinit → close() → cancel watcher Job
storeScope ..> state : reducer / async completion updates

note bottom of storeScope
  watcher 被取消不等于 store 工作被取消；
  当前 store 预期为 app-lifetime
end note
@enduml
```

### 6.6 ARC 与 Kotlin/Native GC

**【官方机制】** Swift/Objective-C 使用 ARC，Kotlin/Native 使用 tracing GC；跨边界对象一般能自动协作，但混合引用环需要格外谨慎，Swift/Objective-C 对象跨入 Kotlin 后的回收时间也可能晚于纯 Swift 对象。参见 Kotlin 官方 [Integration with Swift/Objective-C ARC](https://kotlinlang.org/docs/native-arc-integration.html)。

**【源码事实】** 当前 callback 使用 `[weak self]`，避免 `ObservableFeedStore → Closeable/Job → callback → ObservableFeedStore` 形成强引用环。这是正确且必要的边界处理。

## 7. `FeedStore`：同步 reducer + 异步副作用

### 7.1 `dispatch` 的两段式行为

**【源码事实】** `dispatch` 首先同步读取 `state.value`，通过 exhaustiveness-checked `when` 计算 `newState`，必要时用 `launch` 启动异步函数，最后仅在 `newState != oldState` 时写回 `StateFlow`。

以 Refresh 为例：

1. 如果 `progress == true`：保持旧状态，并发出 `FeedSideEffect.Error("In progress")`；
2. 否则：启动 `loadAllFeeds(forceLoad)`，并立即把 `progress` 设为 `true`；
3. 成功后内部 dispatch `FeedAction.Data`，把 feeds 替换、设 `progress = false`，并仅在旧选择仍存在于新列表时保留 `selectedFeed`；
4. 失败后内部 dispatch `FeedAction.Error`，保留旧 feeds、设 `progress = false`，但会把 `selectedFeed` 清成 `null`，再发错误 effect。

**【官方机制】** sealed class 的直接子类在编译期已知，因此 `when` 可以进行穷尽检查。参见 Kotlin 官方 [Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html)。

### 7.2 Action 语义

| Action | 同步状态变化 | 异步工作 | 完成动作 |
|---|---|---|---|
| `Refresh(forceLoad)` | `progress = true` | 读 cache，按条件请求全部 feed | `Data` / `Error` |
| `Add(url)` | `progress = true`，立即清空 `selectedFeed` | 下载并保存新 feed，再读取全部 cache | `Data` / `Error` |
| `Delete(url)` | `progress = true`，立即清空 `selectedFeed` | 从 cache 删除，再读取全部 cache | `Data` / `Error` |
| `SelectFeed(feed)` | 修改 `selectedFeed` | 无 | 无 |
| `Data(feeds)` | `progress = false`、替换列表；只保留仍存在的旧选择 | 无 | 无 |
| `Error(error)` | `progress = false`、保留列表、清空选择 | 发出 side effect | 无 |

**【推断 / 评估】**

- `progress` 同时充当 loading state 与互斥锁，简单但使 refresh/add/delete 无法并发。
- `Add` / `Delete` 开始时以及任何异步 `Error` 完成时都会丢失 `selectedFeed`。这不是网络层必然要求，而是调用 `FeedState(...)` 构造器时依赖默认 `selectedFeed = null` 的当前 reducer 行为；UI 会回到“All”。
- `Data` / `Error` 属于内部 action，却是 public sealed subclass，Swift 也能构造；当前 API 没有阻止外部绕过副作用直接 dispatch 它们。
- `MutableSharedFlow()` 使用默认的 `replay = 0`、无额外缓冲。官方 API 明确说明：没有订阅者时 `emit` 会立即返回，值会直接丢失；稍后加入的 Kotlin collector 收不到它。因此在 iOS watcher 尚未建立的窗口内可能丢错误，不适合必须可靠处理的业务事件。参见 [`SharedFlow` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-shared-flow/)；与之相对，`StateFlow` 始终保留并向新订阅者提供最新状态，参见 [`StateFlow` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-state-flow/)。
- Swift bridge 又引入了相反的边界语义：`ObservableFeedStore.sideEffect` 是不会自动重置的 nullable `@Published` 属性。Kotlin watcher 一旦收到错误，它就保留最后一个非空 effect；新的 `RootView.onReceive` 订阅可能再次收到这个旧值并重放 toast。也就是说，Kotlin collector 缺席时事件会丢，而 Swift view 订阅重建时旧事件反而可能重现。
- `FeedStore` 直接依赖 concrete `RssReader`，`RssReader` 又直接依赖 concrete loader/storage，导致 reducer 与 IO 难以在单元测试中分离。

## 8. 网络、XML、缓存与端到端数据链

### 8.1 `RssReader` 是数据 façade

**【源码事实】** [RssReader.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/core/RssReader.kt) 位于 store 与两个 adapter 之间：

- `FeedLoader`：远端 RSS；
- `FeedStorage`：内存 + key-value 持久化；
- `Settings`：默认 feed URL。

虽然类型名不是 `Repository`，它承担的正是 repository/service façade 职责：协调读取策略、网络并发和持久化。

### 8.2 读取策略

`getAllFeeds(forceUpdate)` 的真实算法是：

1. 总是先从 `FeedStorage` 取得当前 cache；
2. 若 `forceUpdate == false` 且 cache 非空，直接返回 cache；
3. 若强制刷新或 cache 为空：
   - cache 为空时使用内置默认 URL；
   - cache 非空时使用已缓存 feeds 的 `sourceUrl`；
   - 对所有 URL 用 `async + awaitAll` 并发加载；
   - 每个 feed 加载成功后立即保存；
4. 全部成功才把新列表返回给 store。

**【推断 / 评估】** 这是“cache-first，按条件 network refresh”，但不是 stale-while-revalidate：返回 cache 与请求网络是二选一，不会先把 cache 发给 UI、再更新网络结果。

### 8.3 Ktor 与 XML

**【源码事实】**

- `HttpClient()` 在 common code 配置 `ContentNegotiation`；
- 为 `ContentType.Application.Rss` 注册 kotlinx XML converter；
- 使用 xmlutil，并忽略未知 child；
- `FeedLoader.getFeed()` 执行 `httpClient.get(Url(url)).body<RssFeed>()`；
- `RssFeed` / `Channel` / `Item` 等 domain model 用 `@Serializable`、`@XmlSerialName`、`@XmlElement` 描述 RSS 和 media namespace。

**【官方机制】**

- Ktor client 根据平台依赖选择 engine；Apple source set 使用 Darwin artifact。参见 Ktor 官方 [Client engines](https://ktor.io/docs/http-client-engines.html)。
- `ContentNegotiation` 负责按 content type 序列化/反序列化，`body<T>()` 可把 response 转成声明类型；Ktor 官方当前也列出 XML converter。参见 [Content negotiation and serialization](https://ktor.io/docs/client-serialization.html)。
- Kotlin serialization plugin 为 `@Serializable` 类生成 serializer，且支持 Kotlin/Native。参见 Kotlin 官方 [Serialization](https://kotlinlang.org/docs/serialization.html)。

### 8.4 持久化

**【源码事实】** `FeedStorage`：

- 首次访问时把 disk JSON 解码为 `memCache`；
- 运行期读取来自 `memCache`；
- 每次 save/delete 都把**全部 feed 列表**重新编码为一个 JSON string；
- 使用固定 key `key_feed_cache`；
- iOS 注入 `NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults())`。

**【官方机制】** Multiplatform Settings 的 `NSUserDefaultsSettings` 以 `NSUserDefaults` 为 backing API，公共 `Settings` interface 使 common code 可使用相同 key-value API。参见维护者官方 [multiplatform-settings README](https://github.com/russhwolf/multiplatform-settings#readme)。

**【推断 / 评估】**

- 这不是数据库，而是“小数据量整包快照”缓存；写入复杂度和 JSON 成本随全部 feed 内容增长。
- `FeedStorage` 的 suspend 方法内部没有 suspension point，JSON 编解码与 `NSUserDefaults` 访问发生在调用 coroutine 的 context。当前 store 使用 Main dispatcher，大 feed 时可能产生主线程卡顿。
- 没有 schema version 或迁移层；domain model 改动必须依靠 serializer 的兼容策略。

### 8.5 刷新端到端时序

```plantuml
@startuml
title iOS 强制刷新：SwiftUI → Kotlin state → network/cache → SwiftUI
skinparam shadowing false

actor User
participant "MainFeedView" as View
participant "ObservableFeedStore" as SwiftStore
participant "FeedStore" as Store
participant "RssReader" as Reader
participant "FeedStorage" as Storage
database "NSUserDefaults\nkey_feed_cache" as Defaults
participant "FeedLoader" as Loader
participant "Ktor HttpClient\nDarwin engine + XML" as Ktor

User -> View : view appears / tap refresh
View -> SwiftStore : dispatch(Refresh(forceLoad = true))
SwiftStore -> Store : dispatch(action)
Store -> Store : state = old.copy(progress = true)
Store --> SwiftStore : StateFlow emits loading state
SwiftStore --> View : @Published → SwiftUI render spinner

Store -> Reader : getAllFeeds(forceUpdate = true)
Reader -> Storage : getAllFeeds()
Storage -> Defaults : lazy decode on first access
Defaults --> Storage : cached JSON
Storage --> Reader : cached feeds

group concurrent mapAsync for every feed URL
  Reader -> Loader : getFeed(url, isDefault)
  Loader -> Ktor : GET + body<RssFeed>()
  Ktor --> Loader : XML decoded domain model
  Loader --> Reader : RssFeed
  Reader -> Storage : saveFeed(feed)
  Storage -> Defaults : encode and rewrite full list
end

alt every request succeeds
  Reader --> Store : List<RssFeed>
  Store -> Store : dispatch(Data)\nprogress = false
  Store --> SwiftStore : StateFlow emits data state
  SwiftStore --> View : @Published → list update
else any request throws
  Reader --> Store : exception
  Store -> Store : dispatch(Error)\nprogress = false
  Store --> SwiftStore : feeds retained;\nselectedFeed cleared
  Store --> SwiftStore : SharedFlow emits Error
  SwiftStore --> View : RootView shows transient message
end
@enduml
```

### 8.6 两个重要的失败语义

#### iOS 首屏离线时未必显示已有 cache

**【源码事实】** `MainFeedView.onAppear` 发送 `Refresh(forceLoad: true)`，而共享 Compose `MainScreen` 首次进入发送 `Refresh(false)`。

**【推断 / 评估】** iOS 首屏强刷时，`RssReader` 虽然先读取 cache，却仍继续请求网络；如果网络失败，函数不会返回先前读到的 cache，`FeedStore` 初始 `oldState.feeds` 又为空。因此“磁盘有缓存 + 冷启动离线”的 iOS 路径可能仍显示空列表，只出现错误提示。README 声称的 offline 能力在 Android/Desktop 首次 `Refresh(false)` 上更符合实现，在 iOS 强刷入口上不完整。

#### 多 feed 刷新可能留下部分持久化结果

**【源码事实】** `mapAsync` 使用 `coroutineScope { map { async { ... saveFeed(new) } }.awaitAll() }`，每个 child 成功后立即保存。

**【推断 / 评估】** 任一 feed 失败会让 `awaitAll` 整体失败并进入 `FeedAction.Error`；但在失败发生前已完成的 child 可能已经写入 cache。结果是 UI 保留旧 state，而磁盘可能是“部分新、部分旧”，下一次非强制读取才看到该混合快照。若产品要求 refresh 原子性，需要先收集全部成功结果，再一次性提交 storage。

### 8.7 Android 后台刷新也复用同一共享 façade

**【源码事实】** Android 的 `RefreshWorker` 每小时以唯一 periodic work 调用 `RssReader.getAllFeeds(true)`，因此后台刷新与 UI 共用相同 Ktor/XML/cache 链路。

**【推断 / 评估】** 该 worker 显式切到 `Dispatchers.Main` 后执行网络与 JSON/Settings 工作，而且没有捕获异常并映射为 `Result.retry()` / `Result.failure()`；网络异常会直接让 worker 失败。它不影响 iOS 路径，但说明共享 façade 的调用线程和错误 contract 尚未由 API 统一表达。

## 9. iOS 原生 UI 如何使用共享状态

### 9.1 主列表

**【源码事实】** [MainFeedView.swift](../../iosApp/iosApp/View/MainFeedView.swift)：

- 把 `FeedState` 映射为 loading、posts、feed picker options；
- 把 Swift closure 映射为 `Refresh` 与 `SelectFeed` action；
- `state.mainFeedPosts()` 调用 Kotlin extension；
- view 出现时强制刷新；
- `Item` 在 Swift extension 中遵循 `Identifiable`。

**【推断 / 评估】** 空实现的 retroactive `Identifiable` 使用 imported reference object 的默认身份，而不是 RSS `guid` / `sourceUrl` 之类稳定业务 key；重新解码得到新对象后，SwiftUI diff 可能把同一文章视为新元素。编译器的 conformance warning 还提示：若上游 Kotlin 类型未来导入同名 conformance，会产生冲突。

### 9.2 Feed 管理

**【源码事实】** [FeedsList.swift](../../iosApp/iosApp/View/FeedsList.swift)：

- 根据 `isDefault` 把 shared feeds 分成默认和用户 feed；
- add/delete UI 只 dispatch action；
- 真正的网络与持久化仍留在 KMP。

### 9.3 设计为一次性的错误提示

**【源码事实】** [RootView.swift](../../iosApp/iosApp/View/RootView.swift) 监听 `$sideEffect`，把 `FeedSideEffect.Error` 的 message 显示 2 秒后清除。错误不是长期 `FeedState` 的一部分，因此列表不会因 toast 的显示/消失而重建业务状态。

**【推断 / 评估】** 2 秒后被清除的是 `RootView.errorMessage`，不是 `ObservableFeedStore.sideEffect`。后者仍保留最后一个 error；如果 `RootView` 的 Combine 订阅重建，旧提示存在被再次显示的可能。要严格表达一次性事件，可在消费后清空 Swift adapter 的 effect，或改用不保留 current value 的 Swift 事件通道。

### 9.4 SwiftUI 与 Compose 的边界

**【源码事实】**

- iOS：原生 SwiftUI。
- Android/Desktop：复用 `commonMain` 的 Compose UI。
- 当前 iOS 没有 `ComposeUIViewController`，也没有把 SwiftUI 嵌入 Compose。

**【官方机制】** Compose Multiplatform 可以在 common Kotlin 中共享 UI，也支持与 SwiftUI/UIKit 双向嵌入；当前项目只是选择“不在 iOS 共享 UI”。参见 Kotlin 官方 [Compose Multiplatform 与 Jetpack Compose](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-and-jetpack-compose.html) 和 [SwiftUI integration](https://kotlinlang.org/docs/multiplatform/compose-swiftui-integration.html)。

## 10. 测试、构建与可验证性

### 10.1 当前自动化做了什么

**【源码事实】** `.github/workflows/gradle.yml`：

1. Ubuntu 先运行 `./gradlew jvmTest`；
2. 通过后并行构建 Android APK、iOS simulator app、Desktop DMG/MSI/DEB；
3. iOS job 执行 `xcodebuild build`，不是 `xcodebuild test`。

### 10.2 当前测试实际覆盖

**【源码事实】**

- 仓库没有 `shared/src/commonTest`、`iosTest` 或 JVM test Kotlin 文件；
- `iosAppTests.swift` 是空模板，无有效 assertion；
- `iosAppUITests.swift` 只启动 app 与测量 launch performance；
- CI 的 `jvmTest` 当前主要验证“test task 可运行”，没有覆盖 reducer、cache、XML 或失败语义；
- CI 的 iOS job 验证可编译/链接，但不执行 XCTest。

**【推断 / 评估】** 当前最大架构风险不是“构建不出来”，而是状态转换与 cache/network 边界没有回归保护。优先补：

1. `FeedStore` action → state/effect 测试；
2. `RssReader` 的 cache hit、force refresh、部分失败语义；
3. `FeedStorage` JSON round trip 与未知字段兼容；
4. RSS / media namespace fixture 解码；
5. iOS `ObservableFeedStore` watcher 取消和首屏离线行为。

要低成本完成前两项，先把 concrete `RssReader`/loader/storage 抽成小 interface，或让 store 接收 suspend closure；否则测试必须带真实 concrete graph。

**【官方机制】** KMP 官方建议把跨平台测试放在 `commonTest` 并使用 `kotlin.test`，再由各 target 的 test runner 执行。参见 [Test your multiplatform app](https://kotlinlang.org/docs/multiplatform/multiplatform-run-tests.html)。

### 10.3 本次实机验证快照与既有警告

**【验证事实】** 在本次只增加说明性文件头注释与本文档后，以下命令均成功：

- `./gradlew jvmTest`；
- `./gradlew :androidApp:assembleDebug :desktopApp:compileKotlin`；
- `xcodebuild build -project iosApp/iosApp.xcodeproj -configuration Debug -scheme iosApp -sdk iphonesimulator -arch arm64 CODE_SIGNING_ALLOWED=NO`。

这证明当前 Kotlin、Android、Desktop 与 `RssReader.framework → iosApp` 链路仍可编译和链接，但不能替代前述行为测试。

**【验证事实】** 构建同时暴露了下列既有依赖/配置警告；它们不是本次注释变更引入：

1. **P1 / 运行兼容性**：Coil 3.4.0 请求的 Skiko 与当前 Compose 解析出的 Skiko 版本不兼容；构建成功不能证明 Android/Desktop 图片加载运行正常，应做 smoke test 并对齐版本；
2. **P2 / SwiftUI identity 与演进**：Swift 对 imported Kotlin `Item` / `RssFeed` 增加 retroactive `Identifiable` conformance；除了未来 conformance 冲突，默认 object identity 也不是稳定业务 ID；
3. **P1（若 iOS 14 是支持承诺）/ 最低系统兼容性**：framework 内一个 `libicu` object 以 iOS Simulator 18.5 构建，而 app deployment target 是 14.0；当前只能结论为“旧系统兼容性未验证”，不能断言真机产物已经损坏；
4. **P3 / 构建性能与噪声**：Kotlin Xcode Run Script 没有声明 outputs，因此 Xcode 提示它每次 build 都会执行。

**【推断 / 评估】** 第 3 项需要用 iosArm64 archive 和真实 iOS 14 runtime/device 验证，而不能只看最新 simulator 链接成功。Kotlin direct integration 文档建议让 framework 构建脚本每次运行；但当前 `project.pbxproj` 没有可证明已显式关闭 “Based on dependency analysis” 的 `alwaysOutOfDate` 配置，因此这里只能把第 4 项记录为当前 warning 与构建成本，不能把它当作已完成的官方推荐配置。

## 11. README 与当前实现的差异：不要据此误读

这是本次调研最需要单独记录的文档漂移。

| README 描述 | 当前源码 | 结论 |
|---|---|---|
| RSS XML 由 Android `XmlPullParser` 与 iOS `NSXMLParser` 分别解析 | XML converter、xmlutil annotations 和 domain model 全在 `commonMain` | 解析已共享化，不再是平台 parser |
| common `FeedParser` interface + 平台实现 | 当前没有 `FeedParser` 类型 | 历史设计已删除 |
| `RSSReader.create` factory 注入平台 parser | 当前由 Koin 创建 `HttpClient → FeedLoader → RssReader` | composition root 已改为 DI |
| Android、iOS、Desktop 分别实现 UI | Android/Desktop 都调用 `commonMain` 的 `RssReaderApp()`；只有 iOS 保留原生 SwiftUI | UI 共享边界已经改变 |
| data 层都位于 `core` | domain、network、storage 已分别放入 `domain`、`datasource.network`、`datasource.storage` | package 结构描述已过时 |
| UI 包含 React.js web | 无 web module / JS/Wasm target | 当前不支持 web |
| 离线 cache 可直接提供 feed | Android 首刷 `false` 且使用持久化 SharedPreferences；iOS 首刷 `true`；Desktop 虽首刷 `false`，但 `PropertiesSettings(Properties())` 只存活于进程内 | iOS 冷启动离线可能空列表；Desktop 重启后没有可复用的磁盘 cache |

**【源码事实】** 当前真实链路是：

```text
Ktor Darwin/OkHttp engine
  → common ContentNegotiation
  → common xmlutil/kotlinx.serialization
  → common RssFeed domain model
```

**【推断 / 评估】** 学习本仓库时应先读源码和 Gradle，再读 README；README 的“架构意图”仍有参考价值，但其 parser、factory、web 与离线表述不能当作现状。

## 12. 架构优点、风险与建议优先级

### 12.1 值得保留的设计

1. **共享边界清楚**：iOS UI 保持 SwiftUI，网络、缓存、domain 和状态机集中在 Kotlin。
2. **Action → State 数据流可追踪**：对 SwiftUI 工程师很容易类比单向数据流。
3. **平台 adapter 很薄**：iOS 只有 Koin/NSUserDefaults/Flow bridge，业务逻辑没有复制。
4. **watcher 有取消句柄且 Swift closure 弱引用 self**：跨 ARC/GC 边界的基本生命周期处理正确。
5. **sealed action + data state**：Kotlin 编译器帮助保证 reducer 分支完整，state copy 语义清楚。
6. **Xcode 直连 Gradle**：修改 Kotlin 后不需要手工发布 framework。

### 12.2 建议按风险排序处理

| 优先级 | 问题 | 证据类型 | 影响 |
|---|---|---|---|
| P0 | 没有有效共享逻辑测试，CI 只构建 iOS | 源码事实 | reducer、cache、XML 回归不可见 |
| P1 | iOS 首屏强刷破坏冷启动离线 cache 展示 | 源码事实 + 推断 | 离线体验与 README 承诺不一致 |
| P1 | 多 feed refresh 非原子，失败前可部分落盘 | 源码事实 + 推断 | UI 与 disk snapshot 短期不一致 |
| P1 | Add/Delete/Error 会清空当前 `selectedFeed` | 源码事实 | 用户操作或失败后筛选意外回到“All” |
| P1 | README 与 parser/web/DI 现状漂移 | 源码事实 | 学习和维护容易走错入口 |
| P2 | store scope 没有显式 owner/close | 源码事实 + 官方机制 | 若生命周期缩短，任务可能越界 |
| P2 | `dispatch` 同步 reducer 没有强制 Main 或串行化 | 源码事实 + 推断 | 后台并发调用时可能发生状态竞争 |
| P2 | 全量 JSON 写入 `NSUserDefaults` | 源码事实 + 推断 | feed 增长后主线程与存储成本上升 |
| P2 | Desktop cache 仅存于当前进程的 `Properties` | 源码事实 | 重启后丢失 feed，无法提供跨启动离线能力 |
| P2 | Android Worker 在 Main 上刷新且不映射 retry | 源码事实 + 推断 | 后台失败恢复和线程策略不清晰 |
| P2 | Koin `api` 与 public surface 较宽 | 源码事实 + 推断 | Swift header 噪声、SDK 演进成本 |
| P2 | Kotlin effect 可丢，Swift `@Published` 又可能重放旧 effect | 源码事实 + 官方机制 + 推断 | 一次性错误可能不可见或重复出现 |
| P2 | Coil/Skiko 与 libicu deployment target 存在构建警告 | 验证事实 | 依赖兼容性与旧系统运行风险待验证 |
| P3 | imported Kotlin model 的 retroactive `Identifiable` conformance | 验证事实 + 推断 | 上游将来添加同名 conformance 时可能冲突 |
| P3 | `RSSApp.rss` 与 SwiftUI-Introspect 依赖当前未使用 | 源码事实 | 扩大入口/依赖而没有当前收益 |
| P3 | `pubDate` 作为 nullable string 排序 | 源码事实 + 推断 | 不同日期格式下时序可能不准 |

## 13. 面向 iOS 工程师的循序渐进学习计划

建议严格遵守“先预测 → 查真实代码 → 解释 → 小练习 → 完成标准”。不要先通读全部 Kotlin 文档；每一阶段只解决一个真实链路问题。

### 阶段 1：能读懂 Kotlin 模型，而不是先学 KMP（半天）

- **先预测**：`RssFeed`、`Channel`、`Item` 哪些是 Swift `struct`，哪些属性为什么 nullable？
- **仓库入口**：[RssFeed.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/domain/RssFeed.kt)、[Settings.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/Settings.kt)。
- **Swift 类比**：Kotlin `data class` ≈ 自动合成 equality/copy/description 的 Swift value model，但 Kotlin class 仍是 reference type；`String?` 与 Swift Optional 类似，安全调用是 `?.`。
- **小练习**：逐个解释 `RssFeed` 的默认值、nullable、`var`/`val`，手写一份 Swift 对照模型。
- **完成标准**：不用查语法即可解释 constructor、named argument、safe call、Elvis operator。
- **推荐阅读**：[Basic syntax](https://kotlinlang.org/docs/basic-syntax.html)、[Null safety](https://kotlinlang.org/docs/null-safety.html)、[Data classes](https://kotlinlang.org/docs/data-classes.html)。

### 阶段 2：读懂 action/state 与 sealed hierarchy（半天）

- **先预测**：为什么 `FeedAction` 适合 sealed class？新增 action 后 reducer 会发生什么？
- **仓库入口**：[NanoRedux.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/NanoRedux.kt)、[FeedStore.kt](../../shared/src/commonMain/kotlin/com/github/jetbrains/rssreader/app/FeedStore.kt) 的 model 与 `when`。
- **Swift 类比**：`sealed class + data class subclass` 可类比带 associated value 的 Swift enum，但生成到 Swift 的形态是 class hierarchy，不是原生 enum。
- **小练习**：画出六个 action 的状态转换表；预测删掉一个 `when` branch 后编译器反馈。
- **完成标准**：能说明 `copy`、structural equality 与 exhaustive `when`。
- **推荐阅读**：[Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html)、[Classes](https://kotlinlang.org/docs/classes.html)、[Equality](https://kotlinlang.org/docs/equality.html)。

### 阶段 3：掌握集合变换与 extension function（半天）

- **先预测**：`mainFeedPosts()` 如何从多个 feed 生成一个 post list？
- **仓库入口**：`FeedState.mainFeedPosts()`、`RssReader.mapAsync()`、`FeedStorage.diskCache` 的 `associate/map/flatMap/sortedByDescending`。
- **Swift 类比**：与 Swift `map/flatMap/filter/sorted` 接近；注意 Kotlin extension 是静态解析。
- **小练习**：给定两个 `RssFeed`，手算 `selectedFeed == null` 与非空时的结果。
- **完成标准**：能从 collection pipeline 反推输入、输出与是否修改原集合。
- **推荐阅读**：[Collections overview](https://kotlinlang.org/docs/collections-overview.html)、[Collection operations](https://kotlinlang.org/docs/collection-operations.html)、[Extensions](https://kotlinlang.org/docs/extensions.html)。

### 阶段 4：理解 suspend、scope 与结构化并发（1 天）

- **先预测**：`dispatch` 为什么不是 suspend，却能启动网络？`mapAsync` 里任一请求失败会怎样？
- **仓库入口**：`FeedStore.dispatch/loadAllFeeds`、`RssReader.mapAsync`、`CFlow.watch`。
- **Swift 类比**：`suspend` 类似可被挂起的 `async` function；`CoroutineScope + Job` 类似一棵可取消的 Task tree，但调度与继承规则不等同于 Swift Task。
- **小练习**：为 refresh 写出 coroutine parent/child tree，并指出 watcher Job 与 store Job 不属于同一棵树。
- **完成标准**：能解释 `launch`、`async`、`awaitAll`、dispatcher、cancellation propagation。
- **推荐阅读**：[Coroutines basics](https://kotlinlang.org/docs/coroutines-basics.html)、[Coroutine context and dispatchers](https://kotlinlang.org/docs/coroutine-context-and-dispatchers.html)、[Cancellation and timeouts](https://kotlinlang.org/docs/cancellation-and-timeouts.html)。

### 阶段 5：区分 StateFlow、SharedFlow 与 Swift `@Published`（1 天）

- **先预测**：iOS watcher 尚未建立时发出的 error、以及 `RootView` 订阅重建前已经收到的 error，各自会丢失还是重放？
- **仓库入口**：`FeedStore.state`、`FeedStore.sideEffect`、`NanoRedux.Store`。
- **Swift 类比**：`StateFlow` 接近持有 current value 的 observable state；`SharedFlow(replay = 0)` 更像不保存历史的 event publisher；但桥接后的 `@Published sideEffect` 又保存 Swift 当前值。
- **小练习**：列出 Refresh 成功、失败、重复点击时各自的 state/effect emission，再分别模拟“没有 Kotlin watcher”和“重建 RootView 订阅”。
- **完成标准**：能说明 hot/cold、collector、replay、为什么 collection 必须取消。
- **推荐阅读**：[Flows](https://kotlinlang.org/docs/coroutines-flow.html)、[Coroutines overview](https://kotlinlang.org/docs/coroutines-overview.html)。

### 阶段 6：建立 KMP target/source set 心智模型（1 天）

- **先预测**：`KoinHelper.kt` 为什么能 import Foundation，而 `RssReader.kt` 不能？
- **仓库入口**：[shared/build.gradle.kts](../../shared/build.gradle.kts)、`shared/src/commonMain`、`shared/src/iosMain`。
- **Swift 类比**：Gradle module 类似 package/project product；source set 更像“按目标条件编译的一组源码 + 依赖”，但比 Xcode build configuration 更强调可用 API 的交集。
- **小练习**：把每个 source set 标到 `iosArm64`、`iosSimulatorArm64`、Android、JVM target 上。
- **完成标准**：能预测一段代码应放 commonMain、iosMain 还是 iosApp。
- **推荐阅读**：[KMP project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-discover-project.html)、[Hierarchical project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-hierarchy.html)、[Add dependencies](https://kotlinlang.org/docs/multiplatform/multiplatform-add-dependencies.html)。

### 阶段 7：理解平台能力与 DI，而不是急着写 expect/actual（半天）

- **先预测**：为什么同一个 `FeedStorage` 在 iOS 用 UserDefaults、Android 用 SharedPreferences、Desktop 用 `Properties`？其中哪一个当前不会跨进程重启保存？
- **仓库入口**：`KoinHelper.kt`、`androidApp/.../core/RssReader.kt`、`desktopApp/.../Main.kt`。
- **Swift 类比**：公共 interface + platform composition root 类似在 App target 组装 protocol implementation。
- **小练习**：画出三端 Koin binding 对照表，并找出重复配置。
- **完成标准**：能比较“不同入口注入”“expect/actual”“DI platform module”三种策略。
- **推荐阅读**：[Use platform-specific APIs](https://kotlinlang.org/docs/multiplatform/multiplatform-connect-to-apis.html)、[Expected and actual declarations](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html)。

### 阶段 8：跟完一次网络 → XML → cache（1 天）

- **先预测**：`body<RssFeed>()` 怎样知道 XML tag 对应哪个 Kotlin 属性？为何 cache 又使用 JSON？
- **仓库入口**：`HttpClient.kt` → `FeedLoader.kt` → `RssFeed.kt` → `FeedStorage.kt`。
- **Swift 类比**：`@Serializable` compiler plugin 类似 Codable synthesis；xmlutil annotations 类似自定义 CodingKeys/XML mapping；Ktor plugin 类似统一 URLSession client pipeline。
- **小练习**：取一段最小 RSS XML，逐字段标注反序列化目标；再写出 cache JSON 的结构。
- **完成标准**：能区分 transport format（XML）与 persistence format（JSON），并解释 unknown child 策略。
- **推荐阅读**：[Serialization](https://kotlinlang.org/docs/serialization.html)、[Get started with serialization](https://kotlinlang.org/docs/serialization-get-started.html)；补充一手资料：[Ktor content negotiation](https://ktor.io/docs/client-serialization.html)。

### 阶段 9：理解 Kotlin/Native framework 与 Swift API 映射（1 天）

- **先预测**：为什么当前生成 header 把 top-level `initKoin()` 暴露成 `KoinHelperKt.doInitKoin()`？sealed action 为什么不是 Swift enum？
- **仓库入口**：`shared/build.gradle.kts`、`KoinHelper.kt`、`FeedStore.kt`、生成的 `RssReader.framework/Headers/RssReader.h`（构建后查看）。
- **小练习**：构建 framework，找到 `FeedState`、`FeedAction.Refresh`、`watchState()`、`@HiddenFromObjC FeedLoader` 在 header 中的结果。
- **完成标准**：能解释 class/collection/nullability/top-level function/exception 的 ObjC-Swift 映射。
- **推荐阅读**：[Swift/Objective-C interop](https://kotlinlang.org/docs/native-objc-interop.html)、[Apple framework tutorial](https://kotlinlang.org/docs/apple-framework.html)、[ARC integration](https://kotlinlang.org/docs/native-arc-integration.html)。

### 阶段 10：拆解 `CFlow` 与 SwiftUI bridge（1 天）

- **先预测**：如果 Swift 不在 `deinit` 调 `close()`，哪一段工作会继续？`[weak self]` 防住了什么？
- **仓库入口**：`CFlow.kt` → `IosReduxUtils.kt` → `ObservableFeedStore` → `StoreConnector` → `RootView`。
- **Swift 类比**：`Closeable` 类似显式持有的 `AnyCancellable`，但其底层取消的是 Kotlin Job。
- **小练习**：为 state watcher 和 side-effect watcher 各画一条 retain/lifecycle chain。
- **完成标准**：能区分“取消订阅”“取消网络任务”“释放 Swift object”三件不同的事。
- **推荐阅读**：[Flows](https://kotlinlang.org/docs/coroutines-flow.html)、[Cancellation](https://kotlinlang.org/docs/cancellation-and-timeouts.html)、[Native ARC integration](https://kotlinlang.org/docs/native-arc-integration.html)。

### 阶段 11：理解为何 Android/Desktop 共享 Compose、iOS 不共享（半天）

- **先预测**：`commonMain/ui` 会不会自动出现在 iOS 屏幕上？
- **仓库入口**：`RssReaderApp.kt`、`ui/Screen.kt`、`androidApp/AppActivity.kt`、`desktopApp/Main.kt`、`iosApp/View`。
- **小练习**：对比 SwiftUI `MainFeedView` 与 Compose `MainScreen/MainFeed` 的状态订阅和 event dispatch。
- **完成标准**：能说明“代码被编进 iOS target”与“iOS 实际选择它作为 UI”不是同一件事。
- **推荐阅读**：[Compose Multiplatform](https://kotlinlang.org/docs/multiplatform/compose-multiplatform.html)、[Compose vs Jetpack Compose](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-and-jetpack-compose.html)、[SwiftUI integration](https://kotlinlang.org/docs/multiplatform/compose-swiftui-integration.html)。

### 阶段 12：用测试收束学习（1–2 天）

- **先预测**：什么最小 fake 能让 `FeedStore.Refresh` 测试完全不发真实网络？
- **仓库入口**：`.github/workflows/gradle.yml`、iOS test targets、未来的 `shared/src/commonTest`。
- **小练习**：
  1. 为 `SelectFeed` 写纯状态测试；
  2. 为 refresh success/error 写 Flow emission 测试；
  3. 用 `MapSettings` 写 cache round-trip；
  4. 用 RSS fixture 写 XML decode；
  5. 为 iOS 冷启动离线路径写回归测试。
- **完成标准**：`jvmTest` 真正执行共享逻辑 assertions，iOS scheme 至少有一个 bridge/lifecycle assertion。
- **推荐阅读**：[Test your multiplatform app](https://kotlinlang.org/docs/multiplatform/multiplatform-run-tests.html)、[Kotlin test API](https://kotlinlang.org/api/core/kotlin-test/)。

## 14. 推荐实际阅读顺序

如果只保留一条最短路径：

```text
RssFeed.kt
  → FeedStore.kt
  → RssReader.kt
  → FeedStorage.kt / FeedLoader.kt / HttpClient.kt
  → KoinHelper.kt
  → CFlow.kt / IosReduxUtils.kt
  → RSSApp.swift
  → MainFeedView.swift / RootView.swift
  → shared/build.gradle.kts
  → iosApp.xcodeproj/project.pbxproj
```

每读完一个文件，只回答三个问题：

1. 它拥有哪一类状态或资源？
2. 谁调用它，它又依赖谁？
3. 它的生命周期由 Kotlin、Koin、SwiftUI、ARC 还是 coroutine Job 中的哪一个管理？

能完整回答这三个问题，就已经从“会读 Kotlin 语法”进入了“能维护 iOS + KMP 边界”的阶段。

## 15. 一手资料索引

### Kotlin / JetBrains

- [KMP project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-discover-project.html)
- [Hierarchical project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-hierarchy.html)
- [Adding dependencies](https://kotlinlang.org/docs/multiplatform/multiplatform-add-dependencies.html)
- [Direct iOS integration](https://kotlinlang.org/docs/multiplatform/multiplatform-direct-integration.html)
- [Swift/Objective-C interoperability](https://kotlinlang.org/docs/native-objc-interop.html)
- [Swift/Objective-C ARC integration](https://kotlinlang.org/docs/native-arc-integration.html)
- [Coroutines basics](https://kotlinlang.org/docs/coroutines-basics.html)
- [Flows](https://kotlinlang.org/docs/coroutines-flow.html)
- [Serialization](https://kotlinlang.org/docs/serialization.html)
- [KMP testing](https://kotlinlang.org/docs/multiplatform/multiplatform-run-tests.html)

### Apple（经 Sosumi 转为 Markdown）

- [ObservableObject](https://sosumi.ai/documentation/combine/observableobject)
- [Published](https://sosumi.ai/documentation/combine/published)
- [EnvironmentObject](https://sosumi.ai/documentation/swiftui/environmentobject)
- [View.onReceive](https://sosumi.ai/documentation/swiftui/view/onreceive%28_%3Aperform%3A%29)

### 项目依赖维护者

- [Ktor client engines](https://ktor.io/docs/http-client-engines.html)
- [Ktor content negotiation](https://ktor.io/docs/client-serialization.html)
- [Koin KMP setup](https://insert-koin.io/docs/reference/koin-core/kmp-setup/)
- [Multiplatform Settings](https://github.com/russhwolf/multiplatform-settings#readme)
