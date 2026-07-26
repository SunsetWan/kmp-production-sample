/*
 * Purpose: Hosts the Android UI and installs the splash screen before rendering the app.
 * Architecture / dependencies: This thin platform entry point delegates all screen composition and
 * navigation to the shared Compose RssReaderApp after enabling edge-to-edge layout.
 *
 * 用途：承载 Android 界面，并在应用内容出现前安装启动画面。
 * 架构与依赖：这个平台入口只负责启用 edge-to-edge 布局，实际页面组合与导航全部交给 shared
 * 模块中的 Compose RssReaderApp。
 */
package com.github.jetbrains.rssreader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class AppActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        installSplashScreen()

        setContent {
            RssReaderApp()
        }
    }
}
