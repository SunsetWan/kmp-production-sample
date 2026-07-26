/*
 * Purpose: Boots the desktop RSS reader and opens its Compose application window.
 * Architecture / dependencies: Acts as the JVM composition root by wiring Ktor, process-local
 * PropertiesSettings storage, RssReader, and FeedStore in Koin before delegating UI rendering to
 * shared RssReaderApp.
 *
 * 用途：启动桌面版 RSS 阅读器并创建 Compose 应用窗口。
 * 架构与依赖：这里是 JVM 端的依赖组装入口，把 Ktor、仅在进程内保存的 PropertiesSettings、
 * RssReader 与 FeedStore 注册进 Koin，之后把界面渲染交给 shared 模块的 RssReaderApp。
 */
package com.github.jetbrains.rssreader

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.github.jetbrains.rssreader.app.FeedStore
import com.github.jetbrains.rssreader.core.HttpClient
import com.github.jetbrains.rssreader.core.RssReader
import com.github.jetbrains.rssreader.datasource.network.FeedLoader
import com.github.jetbrains.rssreader.datasource.storage.FeedStorage
import com.russhwolf.settings.PropertiesSettings
import kotlinx.serialization.json.Json
import org.koin.core.context.startKoin
import org.koin.dsl.module
import java.util.*

private val appModule = module {
    single { RssReader(get(), get(), Settings(setOf("https://blog.jetbrains.com/kotlin/feed/"))) }
    single<FeedStorage> {
        FeedStorage(
            PropertiesSettings(Properties()),
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = false
            }
        )
    }
    single { FeedStore(get()) }
    single { FeedLoader(get()) }
    single { HttpClient(false) }
}

private fun initKoin() {
    startKoin {
        modules(appModule)
    }
}

fun main() = application {
    initKoin()

    Window(
        onCloseRequest = ::exitApplication,
        title = "RSS reader",
    ) {
        RssReaderApp()
    }
}
