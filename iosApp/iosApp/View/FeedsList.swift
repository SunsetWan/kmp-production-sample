//
//  FeedsList.swift
//  iosApp
//
//  Created by Ekaterina.Petrova on 11.11.2020.
//  Copyright © 2020 orgName. All rights reserved.
//

/*
 Purpose:
 Presents the default and user-added feeds and lets the user add or remove subscriptions.

 Architecture / Dependencies:
 As a ConnectedView, maps shared FeedState into display props and dispatches FeedAction.Add/Delete
 back to FeedStore. It is reached from MainFeedView and composes FeedRow plus the TextAlert UIKit
 bridge for URL entry.

 用途：
 展示内置与用户添加的订阅源，并提供新增、删除订阅的交互。

 架构与依赖：
 页面遵循 ConnectedView，把 shared 的 FeedState 整理成视图数据，再将新增或删除操作
 转成 FeedAction 交回 FeedStore。它由 MainFeedView 导航进入，并组合 FeedRow 与
 TextAlert 输入弹窗完成订阅源管理。
 */

import SwiftUI
import RssReader

struct FeedsList: ConnectedView {
    
    struct Props {
        let defaultFeeds: [RssFeed]
        let userFeeds: [RssFeed]
        let onAdd: (String) -> ()
        let onRemove: (String) -> ()
    }
    
    func map(state: FeedState, dispatch: @escaping DispatchFunction) -> Props {
        return Props(defaultFeeds: state.feeds.filter { $0.isDefault },
                     userFeeds: state.feeds.filter { !$0.isDefault },
                     onAdd: { url in
                        dispatch(FeedAction.Add(url: url))
                     }, onRemove: { url in
                        dispatch(FeedAction.Delete(url: url))
                     })
    }
    
    @SwiftUI.State var showsAlert: Bool = false
    
    func body(props: Props) -> some View {
        List {
            ForEach(props.defaultFeeds) { FeedRow(feed: $0) }
            ForEach(props.userFeeds) { FeedRow(feed: $0) }
                .onDelete( perform: { set in
                    set.map { props.userFeeds[$0] }.forEach { props.onRemove($0.sourceUrl) }
                })
        }
        .alert(isPresented: $showsAlert, TextAlert(title: "Title") {
            if let url = $0 {
                props.onAdd(url)
            }
        })
        .navigationTitle("Feeds list")
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarItems(trailing: Button(action: {
            showsAlert = true
        }) {
            Image(systemName: "plus.circle").imageScale(.large)
        })
    }
}

extension RssFeed: Identifiable { }

