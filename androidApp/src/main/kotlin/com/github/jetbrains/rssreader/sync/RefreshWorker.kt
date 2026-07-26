/*
 * Purpose: Performs system-scheduled periodic refreshes for all feeds on Android.
 * Architecture / dependencies: WorkManager creates this coroutine worker, Koin injects the shared
 * RssReader service, and App enqueues unique work with KEEP semantics and a one-hour repeat interval;
 * WorkManager and the system control the actual execution time.
 *
 * 用途：通过 Android 系统调度的周期后台任务刷新全部订阅源。
 * 架构与依赖：Worker 由 WorkManager 创建，通过 Koin 取得共享 RssReader 服务；App 会以唯一任务名
 * 和 KEEP 策略安排任务，配置的重复间隔为一小时，实际执行时间由 WorkManager 与系统决定。
 */
package com.github.jetbrains.rssreader.sync

import android.content.Context
import androidx.work.*
import com.github.jetbrains.rssreader.core.RssReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

class RefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams), KoinComponent {
    private val rssReader: RssReader by inject()

    override suspend fun doWork(): Result = withContext(Dispatchers.Main) {
        rssReader.getAllFeeds(true)
        Result.success()
    }

    companion object {
        private const val WORK_NAME = "refresh_work_name"
        fun enqueue(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.HOURS).build()
            )
        }
    }
}
