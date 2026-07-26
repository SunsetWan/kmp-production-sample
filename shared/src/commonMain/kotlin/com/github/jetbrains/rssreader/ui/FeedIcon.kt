/*
 * Purpose: Displays feed avatars, the aggregate "all feeds" choice, and the edit affordance.
 * Architecture / dependencies: Reusable Compose components consume RssFeed metadata and Coil images;
 * MainFeed supplies selection and click behavior for filter icons, while FeedList embeds a
 * non-interactive feed avatar inside the clickable row that opens delete confirmation.
 *
 * 用途：展示订阅头像、“全部订阅”入口以及编辑按钮。
 * 架构与依赖：这些可复用 Compose 组件读取 RssFeed 元数据并借助 Coil 加载图片；MainFeed 为筛选
 * 图标提供选中状态与点击行为，FeedList 则把不可交互的头像放进负责触发删除确认的可点击列表行。
 */
package com.github.jetbrains.rssreader.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.github.jetbrains.rssreader.Res
import com.github.jetbrains.rssreader.all
import com.github.jetbrains.rssreader.domain.RssFeed
import org.jetbrains.compose.resources.stringResource

@Composable
fun FeedIcon(
    feed: RssFeed?,
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val txtAll = stringResource(Res.string.all)
    val shortName = remember(feed) { feed?.shortName() ?: txtAll }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(
                color = if (isSelected) MaterialTheme.colorScheme.secondary else Color.Transparent
            )
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .align(Alignment.Center)
                .background(color = MaterialTheme.colorScheme.primary)
                .clickable(enabled = onClick != null, onClick = onClick ?: {})
        ) {

            feed?.channel?.image?.url?.let { url ->
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.onPrimary,
                text = shortName
            )
        }
    }
}

private fun RssFeed.shortName(): String =
    channel?.title?.replace(" ", "")?.take(2)?.uppercase() ?: ""

@Composable
fun EditIcon(
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(color = MaterialTheme.colorScheme.secondary)
            .clickable(onClick = onClick)
    ) {
        Image(
            imageVector = Icons.Default.Edit,
            modifier = Modifier.align(Alignment.Center),
            contentDescription = null
        )
    }
}
