//
//  App.swift
//  iosApp
//
//  Created by Ekaterina.Petrova on 13.11.2020.
//  Copyright © 2020 orgName. All rights reserved.
//

/*
 Purpose:
 Defines the iOS application entry point and the SwiftUI-facing adapter for the shared feed store.

 Architecture / Dependencies:
 Starts the KMP Koin graph through RssReader, resolves FeedStore, and converts its state and
 side-effect flows into ObservableObject publications. ConnectedView and StoreConnector are
 consumed by the feature screens to map shared FeedState into view props and dispatch FeedAction.

 用途：
 这里既是 iOS 应用的启动入口，也是 shared 状态管理接入 SwiftUI 的适配层。

 架构与依赖：
 文件通过 RssReader framework 初始化 Koin、取得 FeedStore，并把 Kotlin Flow 暴露成
 ObservableObject 的可观察状态。各功能页面再借助 ConnectedView 和 StoreConnector
 将 FeedState 转成页面所需数据，并把用户操作送回 shared 层。
 */

import Foundation
import SwiftUI
import RssReader

@main
struct RSSApp: App {
    let rss: RssReader
    let store: ObservableFeedStore
    
    init() {
        KoinHelperKt.doInitKoin()
        let helper = KoinHelper()
        rss = helper.rssReader
        store = ObservableFeedStore(store: helper.feedStore)
    }
  
    var body: some Scene {
        WindowGroup {
            RootView().environmentObject(store)
        }
    }
}

class ObservableFeedStore: ObservableObject {
    @Published public var state: FeedState =  FeedState(progress: false, feeds: [], selectedFeed: nil)
    @Published public var sideEffect: FeedSideEffect?
    
    let store: FeedStore
    
    var stateWatcher : Closeable?
    var sideEffectWatcher : Closeable?

    init(store: FeedStore) {
        self.store = store
        stateWatcher = self.store.watchState().watch { [weak self] state in
            self?.state = state
        }
        sideEffectWatcher = self.store.watchSideEffect().watch { [weak self] state in
            self?.sideEffect = state
        }
    }
    
    public func dispatch(_ action: FeedAction) {
        store.dispatch(action: action)
    }
    
    deinit {
        stateWatcher?.close()
        sideEffectWatcher?.close()
    }
}

public typealias DispatchFunction = (FeedAction) -> ()

public protocol ConnectedView: View {
    associatedtype Props
    associatedtype V: View
    
    func map(state: FeedState, dispatch: @escaping DispatchFunction) -> Props
    func body(props: Props) -> V
}

public extension ConnectedView {
    func render(state: FeedState, dispatch: @escaping DispatchFunction) -> V {
        let props = map(state: state, dispatch: dispatch)
        return body(props: props)
    }
    
    var body: StoreConnector<V> {
        return StoreConnector(content: render)
    }
}

public struct StoreConnector<V: View>: View {
    @EnvironmentObject var store: ObservableFeedStore
    let content: (FeedState, @escaping DispatchFunction) -> V
    
    public var body: V {
        return content(store.state, store.dispatch)
    }
}

