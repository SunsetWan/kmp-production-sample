/*
 * Purpose: Exposes FeedStore state and side effects through Swift-friendly observable wrappers.
 * Architecture / dependencies: Adapts the common Flow APIs to CFlow so the native iOS observable model
 * can subscribe with callbacks and retain an explicit cancellation handle.
 *
 * 用途：把 FeedStore 的状态与副作用转换为 Swift 易于订阅的观察接口。
 * 架构与依赖：它将 commonMain 的 Flow 适配成 CFlow，让 iOS 原生可观察模型通过回调接收值，并持有
 * 明确的取消句柄来管理生命周期。
 */
package com.github.jetbrains.rssreader.app

import com.github.jetbrains.rssreader.core.wrap

fun FeedStore.watchState() = observeState().wrap()
fun FeedStore.watchSideEffect() = observeSideEffect().wrap()
