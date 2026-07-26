/*
 * Purpose: Creates the shared Ktor client configuration used to download and decode RSS XML.
 * Architecture / dependencies: Installs XML content negotiation and optional Napier-backed logging;
 * each target supplies its engine dependency, and platform composition roots inject the client into FeedLoader.
 *
 * 用途：创建跨平台 Ktor Client 配置，用于下载并解析 RSS XML。
 * 架构与依赖：这里安装 XML 内容协商和可选的 Napier 日志；具体网络引擎由各 target 提供，平台组装
 * 入口再把客户端注入 FeedLoader。
 */
package com.github.jetbrains.rssreader.core

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.ContentType
import io.ktor.serialization.kotlinx.xml.DefaultXml
import io.ktor.serialization.kotlinx.xml.xml
import nl.adaptivity.xmlutil.ExperimentalXmlUtilApi
import nl.adaptivity.xmlutil.serialization.XML
import nl.adaptivity.xmlutil.serialization.XmlConfig

@OptIn(ExperimentalXmlUtilApi::class)
fun HttpClient(withLog: Boolean) = HttpClient() {
    if (withLog) install(Logging) {
        level = LogLevel.HEADERS
        logger = object : Logger {
            override fun log(message: String) {
                Napier.v(tag = "HttpClient", message = message)
            }
        }
    }
    install(ContentNegotiation) {
        xml(contentType = ContentType.Application.Rss, format = XML {
            defaultPolicy {
                unknownChildHandler = XmlConfig.IGNORING_UNKNOWN_CHILD_HANDLER
            }
        })
    }
}
