/*
 * Purpose: Assembles the Android implementation of the shared RSS reader service.
 * Architecture / dependencies: Connects Ktor networking to SharedPreferences-backed storage and JSON
 * serialization, optionally installs Napier logging, and is provided to FeedStore by Android Koin setup.
 *
 * 用途：组装 Android 平台实际使用的共享 RSS 阅读服务。
 * 架构与依赖：这里把 Ktor 网络层、基于 SharedPreferences 的缓存与 JSON 序列化连接起来，并可按
 * 构建类型启用 Napier 日志；组装结果由 Android 的 Koin 配置注入 FeedStore。
 */
package com.github.jetbrains.rssreader.core

import android.content.Context
import com.github.jetbrains.rssreader.datasource.network.FeedLoader
import com.github.jetbrains.rssreader.datasource.storage.FeedStorage
import com.russhwolf.settings.SharedPreferencesSettings
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import kotlinx.serialization.json.Json

fun buildRssReader(ctx: Context, withLog: Boolean) = RssReader(
    FeedLoader(
        HttpClient(withLog)
    ),
    FeedStorage(
        SharedPreferencesSettings(
            ctx.getSharedPreferences(
                "rss_reader_pref",
                Context.MODE_PRIVATE
            )
        ),
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = false
        }
    )
).also {
    if (withLog) Napier.base(DebugAntilog())
}
