/*
 * Purpose: Fetches one RSS URL and converts the XML response into a populated RssFeed model.
 * Architecture / dependencies: Uses the configured Ktor client, annotates source metadata for storage,
 * and stays hidden from Objective-C because iOS reaches it through the higher-level RssReader service.
 *
 * 用途：请求单个 RSS 地址，并把 XML 响应转换为补齐来源信息的 RssFeed 模型。
 * 架构与依赖：它依赖预先配置的 Ktor Client，并为持久化补充 URL 与默认订阅标记；iOS 只通过更高层
 * 的 RssReader 使用它，因此该实现不会直接暴露到 Objective-C/Swift 接口。
 */
package com.github.jetbrains.rssreader.datasource.network

import com.github.jetbrains.rssreader.domain.RssFeed
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
class FeedLoader(
    private val httpClient: HttpClient
) {
    suspend fun getFeed(url: String, isDefault: Boolean): RssFeed {
        val feed = httpClient.get(url = Url(url)).body<RssFeed>()
        feed.isDefault = isDefault
        feed.sourceUrl = url
        return feed
    }
}
