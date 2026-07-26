/*
 * Purpose: Holds the built-in feed URLs and identifies feeds owned by the application defaults.
 * Architecture / dependencies: Platform composition roots pass this policy into RssReader, which uses
 * it when bootstrapping storage and when marking newly loaded domain models.
 *
 * 用途：保存应用内置的订阅地址，并判断某个订阅是否属于不可删除的默认集合。
 * 架构与依赖：各平台组装 RssReader 时注入这项策略；RssReader 会在首次填充缓存和加载订阅模型时
 * 使用它。
 */
package com.github.jetbrains.rssreader

class Settings(val defaultFeedUrls: Set<String>) {
    fun isDefault(feedUrl: String) = defaultFeedUrls.contains(feedUrl)
}
