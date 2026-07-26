//
//  FeedRow.swift
//  iosApp
//
//  Created by Ekaterina.Petrova on 11.11.2020.
//  Copyright © 2020 orgName. All rights reserved.
//

/*
 Purpose:
 Renders one RSS feed summary with its channel image, title, and description.

 Architecture / Dependencies:
 Receives the KMP-exported RssFeed model from FeedsList, loads channel artwork through URLImage,
 and uses String.decodeHtmlEntities() before presenting shared-model text in SwiftUI.

 用途：
 展示一条 RSS 订阅源摘要，包括频道图标、标题和说明。

 架构与依赖：
 数据来自 RssReader framework 导出的 RssFeed，由 FeedsList 创建本行视图；图片交给
 URLImage 加载，shared 模型中的 HTML 文本则先经 String 扩展解码后再交给 SwiftUI。
 */

import SwiftUI
import RssReader
import URLImage
import Foundation

struct FeedRow: View {
    let feed: RssFeed

    private enum Constants {
        static let imageWidth: CGFloat = 20.0
    }

    var body: some View {
        HStack {
            if let channel = feed.channel {
                if let imageUrl = channel.image?.url, let url = URL(string: imageUrl) {
                    URLImage(url: url) { image in
                        image
                            .resizable()
                            .aspectRatio(contentMode: .fill)

                    }
                    .frame(width: Constants.imageWidth, height: Constants.imageWidth)
                    .clipped()
                    .cornerRadius(Constants.imageWidth / 2.0)
                }
                VStack(alignment: .leading, spacing: 5.0) {
                    if let title = channel.title {
                        Text(title.decodeHtmlEntities()).bold().font(.title3).lineLimit(1)
                    }
                    if let descr = channel.description_ {
                        Text(descr.decodeHtmlEntities()).font(.body)
                    }
                }
            }

        }
    }
}
