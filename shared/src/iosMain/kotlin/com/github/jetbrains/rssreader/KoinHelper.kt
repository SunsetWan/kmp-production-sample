/*
 * Purpose: Builds the iOS dependency graph and exposes shared services to Swift.
 * Architecture / dependencies: Uses NSURLSession-backed Ktor, NSUserDefaults storage, serialization,
 * RssReader, and FeedStore in Koin; the Swift app initializes Koin and resolves services via KoinHelper.
 *
 * 用途：组装 iOS 端依赖图，并向 Swift 暴露共享业务服务。
 * 架构与依赖：这里把 NSURLSession 驱动的 Ktor、NSUserDefaults 存储、序列化、RssReader 与
 * FeedStore 注册进 Koin；Swift 应用先初始化容器，再通过 KoinHelper 取得服务。
 */
package com.github.jetbrains.rssreader

import com.github.jetbrains.rssreader.app.FeedStore
import com.github.jetbrains.rssreader.core.HttpClient
import com.github.jetbrains.rssreader.core.RssReader
import com.github.jetbrains.rssreader.datasource.network.FeedLoader
import com.github.jetbrains.rssreader.datasource.storage.FeedStorage
import com.russhwolf.settings.NSUserDefaultsSettings
import kotlinx.serialization.json.Json
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.context.startKoin
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

private val appModule = module {
    single { RssReader(get(), get(), Settings(setOf("https://blog.jetbrains.com/kotlin/feed/"))) }
    single<FeedStorage> {
        FeedStorage(
            NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults()),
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

class KoinHelper : KoinComponent {
    val rssReader by inject<RssReader>()
    val feedStore by inject<FeedStore>()
}

fun initKoin() {
    startKoin { modules(appModule) }
}
