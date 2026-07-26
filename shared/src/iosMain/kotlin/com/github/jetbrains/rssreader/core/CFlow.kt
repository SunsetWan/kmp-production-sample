/*
 * Purpose: Bridges Kotlin Flow collection into a callback-and-close lifecycle usable from Swift.
 * Architecture / dependencies: iosMain adapters wrap shared flows in CFlow, collect them on the main
 * dispatcher, and return Closeable cancellation tokens consumed by the native observable model.
 *
 * 用途：把 Kotlin Flow 的收集过程桥接为 Swift 能直接使用的“回调 + 主动关闭”生命周期。
 * 架构与依赖：iosMain 适配器把共享 Flow 包装成 CFlow，在主调度器上转发数据，并返回由原生可观察
 * 模型持有的 Closeable 取消令牌。
 */
package com.github.jetbrains.rssreader.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

fun interface Closeable {
    fun close()
}

class CFlow<T: Any> internal constructor(private val origin: Flow<T>) : Flow<T> by origin {
    fun watch(block: (T) -> Unit): Closeable {
        val job = Job()

        onEach {
            block(it)
        }.launchIn(CoroutineScope(Dispatchers.Main + job))

        return Closeable { job.cancel() }
    }
}

internal fun <T: Any> Flow<T>.wrap(): CFlow<T> = CFlow(this)
