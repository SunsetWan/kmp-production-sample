/*
 * Purpose: Caches RSS feeds in memory and persists the complete collection as JSON.
 * Architecture / dependencies: Multiplatform Settings supplies platform storage while kotlinx.serialization
 * encodes domain models; RssReader is the sole use-case layer that reads and mutates this cache.
 *
 * 用途：在内存中缓存 RSS 订阅，并把完整集合以 JSON 形式持久化。
 * 架构与依赖：Multiplatform Settings 在不同平台提供底层存储，kotlinx.serialization 负责编解码
 * 领域模型；上层统一由 RssReader 读取和修改缓存。
 */
package com.github.jetbrains.rssreader.datasource.storage

import com.github.jetbrains.rssreader.domain.RssFeed
import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class FeedStorage(
    private val settings: Settings,
    private val json: Json
) {
    private companion object {
        private const val KEY_FEED_CACHE = "key_feed_cache"
    }

    private var diskCache: Map<String, RssFeed>
        get() {
            return settings.getStringOrNull(KEY_FEED_CACHE)?.let { str ->
                json.decodeFromString(ListSerializer(RssFeed.serializer()), str)
                    .associate { it.sourceUrl to it }
            } ?: mutableMapOf()
        }
        set(value) {
            val list = value.map { it.value }
            settings[KEY_FEED_CACHE] =
                json.encodeToString(ListSerializer(RssFeed.serializer()), list)
        }

    private val memCache: MutableMap<String, RssFeed> by lazy { diskCache.toMutableMap() }

    suspend fun getFeed(url: String): RssFeed? = memCache[url]

    suspend fun saveFeed(feed: RssFeed) {
        memCache[feed.sourceUrl] = feed
        diskCache = memCache
    }

    suspend fun deleteFeed(url: String) {
        memCache.remove(url)
        diskCache = memCache
    }

    suspend fun getAllFeeds(): List<RssFeed> = memCache.values.toList()
}
