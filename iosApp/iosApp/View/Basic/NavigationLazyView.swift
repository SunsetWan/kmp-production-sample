//
//  NavigationLazyView.swift
//  iosApp
//
//  Created by Ekaterina.Petrova on 15.02.2021.
//  Copyright © 2021 orgName. All rights reserved.
//

/*
 Purpose:
 Defers construction of a SwiftUI navigation destination until the destination view is rendered.

 Architecture / Dependencies:
 Wraps a SwiftUI View factory captured with @autoclosure. MainFeedView uses it around FeedsList so
 the feed-management screen is created as part of navigation rather than at link declaration time.

 用途：
 延后导航目标页面的创建时机，直到 SwiftUI 真正需要渲染该目标。

 架构与依赖：
 该轻量包装器只依赖 SwiftUI，并通过 @autoclosure 保存页面构造闭包；MainFeedView
 用它包裹 FeedsList，使订阅源管理页随导航流程再实例化。
 */

import SwiftUI

struct NavigationLazyView<Content: View>: View {
    let build: () -> Content
    init(_ build: @autoclosure @escaping () -> Content) {
        self.build = build
    }
    var body: Content {
        build()
    }
}
