/*
 * Purpose: Defines the minimal state-management contracts implemented by feature stores.
 * Architecture / dependencies: FeedStore supplies concrete State, Action, and Effect types, exposing
 * hot state, transient effects, and dispatch without coupling UI consumers to an implementation.
 *
 * 用途：定义功能 Store 所遵循的最小状态管理协议。
 * 架构与依赖：FeedStore 为 State、Action 与 Effect 提供具体类型，并以状态流、临时事件流和 dispatch
 * 入口服务 UI，从而让调用方不必依赖内部实现。
 */
package com.github.jetbrains.rssreader.app

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface State
interface Action
interface Effect

interface Store<S : State, A : Action, E : Effect> {
    fun observeState(): StateFlow<S>
    fun observeSideEffect(): Flow<E>
    fun dispatch(action: A)
}
