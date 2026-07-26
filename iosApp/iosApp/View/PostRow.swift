//
//  RssRow.swift
//  iosApp
//
//  Created by Ekaterina.Petrova on 25.10.2020.
//  Copyright © 2020 orgName. All rights reserved.
//

/*
 Purpose:
 Renders one RSS article with an external link, title, image, description, and publication date.

 Architecture / Dependencies:
 Consumes the KMP-exported Item model from MainFeedView, uses URLImage for remote artwork, and
 decodes shared-model HTML text through StringExtensions. The Item extension keeps URL and date
 formatting helpers near the row that presents article metadata.

 用途：
 展示一篇 RSS 文章的链接、标题、配图、摘要与发布时间。

 架构与依赖：
 MainFeedView 将 RssReader framework 导出的 Item 传入本组件；远程图片由 URLImage
 处理，标题和摘要通过 StringExtensions 清理 HTML。文件末尾同时集中放置与文章展示
 相关的 URL 和日期辅助能力。
 */

import SwiftUI
import RssReader
import URLImage
import Foundation

struct PostRow: View {
    let post: Item

    var body: some View {
        if let postURL = post.link, let url = URL(string: postURL) {
            Link(destination: url) {
                content
            }
            .foregroundColor(.black)
        } else {
            content
        }
    }

    var content: some View {
        VStack(alignment: .leading, spacing: 10.0) {
            if let title = post.title {
                Text(title.decodeHtmlEntities()).bold().font(.title3)
            }
            if let imageUrl = post.getImageUrl(), let url = URL(string: imageUrl) {
                URLImage(url: url) { image in
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                }
                .frame(minWidth: 0, maxWidth: .infinity)
                .clipped()
            }
            if let descr = post.description_ {
                Text(descr.decodeHtmlEntities()).font(.body).lineLimit(15)
            }
            HStack{
                Spacer()
                if let dateString = post.pubDate {
                    Text(dateString).font(.footnote).foregroundColor(.gray)
                }
            }
        }
    }
}

extension Item {
    static let dateFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.dateFormat = "E, MMM d HH:mm"
        return formatter
    }()

    var linkURL: URL? {
        if let link = link {
            return URL(string: link)
        } else {
            return nil
        }
    }
}
