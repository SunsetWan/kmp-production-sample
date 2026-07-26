/*
 * Purpose: Provides the shared use-case service for listing, refreshing, adding, and deleting feeds.
 * Architecture / dependencies: Orchestrates FeedLoader, FeedStorage, and default-feed Settings; FeedStore
 * and Android background work consume this API while concurrent refreshes run in structured coroutines.
 *
 * 用途：提供读取、刷新、新增与删除订阅源的跨平台用例服务。
 * 架构与依赖：它协调 FeedLoader、FeedStorage 和默认订阅策略；FeedStore 与 Android 后台任务复用
 * 这套 API，批量刷新则通过结构化协程并发执行。
 */
package com.github.jetbrains.rssreader.core

import com.github.jetbrains.rssreader.Settings
import com.github.jetbrains.rssreader.datasource.network.FeedLoader
import com.github.jetbrains.rssreader.datasource.storage.FeedStorage
import com.github.jetbrains.rssreader.domain.RssFeed
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class RssReader(
    private val feedLoader: FeedLoader,
    private val feedStorage: FeedStorage,
    private val settings: Settings = Settings(setOf("https://blog.jetbrains.com/kotlin/feed/"))
) {

    @Throws(Exception::class)
    suspend fun getAllFeeds(
        forceUpdate: Boolean = false
    ): List<RssFeed> {
        var feeds = feedStorage.getAllFeeds()

        if (forceUpdate || feeds.isEmpty()) {
            val feedsUrls =
                if (feeds.isEmpty()) settings.defaultFeedUrls else feeds.map { it.sourceUrl }.filterNotNull()
            feeds = feedsUrls.mapAsync { url ->
                val new = feedLoader.getFeed(url, settings.isDefault(url))
                feedStorage.saveFeed(new)
                new
            }
        }

        return feeds
    }

    @Throws(Exception::class)
    suspend fun addFeed(url: String) {
        val feed = feedLoader.getFeed(url, settings.isDefault(url))
        feedStorage.saveFeed(feed)
    }

    @Throws(Exception::class)
    suspend fun deleteFeed(url: String) {
        feedStorage.deleteFeed(url)
    }

    private suspend fun <A, B> Iterable<A>.mapAsync(f: suspend (A) -> B): List<B> =
        coroutineScope { map { async { f(it) } }.awaitAll() }
}
