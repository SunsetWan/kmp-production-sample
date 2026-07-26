/*
 * Purpose: Serves as the Android process-level application and dependency-composition root.
 * Architecture / dependencies: Starts Koin with the platform RssReader and shared FeedStore, then
 * schedules WorkManager refreshes; AppActivity and RefreshWorker consume this initialized graph.
 *
 * 用途：作为 Android 进程级 Application，同时承担依赖组装入口的职责。
 * 架构与依赖：这里用平台版 RssReader 和共享 FeedStore 启动 Koin，再安排 WorkManager 定时刷新；
 * AppActivity 与 RefreshWorker 都依赖这套已经初始化的对象图。
 */
package com.github.jetbrains.rssreader

import android.app.Application
import android.content.Context
import com.github.jetbrains.rssreader.app.FeedStore
import com.github.jetbrains.rssreader.core.buildRssReader
import com.github.jetbrains.rssreader.sync.RefreshWorker
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import org.koin.dsl.module

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        initKoin()
        launchBackgroundSync()
    }

    private val appModule = module {
        single { buildRssReader(get<Context>(), BuildConfig.DEBUG) }
        single { FeedStore(get()) }
    }

    private fun initKoin() {
        startKoin {
            if (BuildConfig.DEBUG) androidLogger(Level.ERROR)

            androidContext(this@App)
            modules(appModule)
        }
    }

    private fun launchBackgroundSync() {
        RefreshWorker.enqueue(this)
    }
}
