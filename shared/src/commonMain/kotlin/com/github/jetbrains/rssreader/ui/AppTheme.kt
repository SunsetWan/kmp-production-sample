/*
 * Purpose: Applies the shared Material 3 color palette and surface to Compose content.
 * Architecture / dependencies: Detects each platform's system appearance and wraps RssReaderApp plus
 * previews so Android and desktop screens share the same light and dark visual foundation.
 *
 * 用途：为 Compose 内容应用统一的 Material 3 配色与 Surface。
 * 架构与依赖：它根据各平台的系统外观选择亮色或暗色方案，并包裹 RssReaderApp 与预览，让 Android
 * 和桌面界面建立在同一套视觉基础上。
 */
package com.github.jetbrains.rssreader.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Orange = Color(0xfff8873c)
private val Purple = Color(0xff6b70fc)
private val LightColors = lightColorScheme(
    primary = Orange,
    onPrimary = Color.White,
    secondary = Purple,
    onSecondary = Color.White
)
private val DarkColors = darkColorScheme(
    primary = Orange,
    onPrimary = Color.White,
    secondary = Purple,
    onSecondary = Color.White
)

@Composable
fun AppTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = {
            Surface(content = content)
        }
    )
}
