/*
 Purpose:
 Composes the root iOS navigation hierarchy and presents transient errors from the shared store.

 Architecture / Dependencies:
 RSSApp creates this view and injects ObservableFeedStore through the environment. The view hosts
 MainFeedView inside NavigationView and observes published FeedSideEffect values, turning KMP
 errors into a short-lived SwiftUI overlay.

 用途：
 组织 iOS 根导航结构，并把 shared 状态层产生的错误以临时提示呈现出来。

 架构与依赖：
 RSSApp 创建本视图并通过环境注入 ObservableFeedStore；这里用 NavigationView 承载
 MainFeedView，同时监听 KMP FeedSideEffect，将错误消息转换成短暂显示的 SwiftUI 浮层。
 */

import SwiftUI
import RssReader

struct RootView: View {
    @EnvironmentObject var store: ObservableFeedStore
    @SwiftUI.State var errorMessage: String?
    
    var body: some View {
        ZStack {
            NavigationView {
                MainFeedView()
            }.zIndex(0)
            if let errorMessage = self.errorMessage {
                VStack {
                    Spacer()
                    Text(errorMessage)
                        .foregroundColor(.white)
                        .padding(10.0)
                        .background(Color.black)
                        .cornerRadius(3.0)
                }
                .padding(.bottom, 10)
                .zIndex(1)
                .transition(.asymmetric(insertion: .move(edge: .bottom), removal: .opacity) )
            }
        }
        .navigationViewStyle(StackNavigationViewStyle())
        .onReceive(store.$sideEffect) { value in
            if let errorMessage = (value as? FeedSideEffect.Error)?.error.message {
                withAnimation { self.errorMessage = errorMessage }
                DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                    withAnimation { self.errorMessage = nil }
                }
            }
        }
    }
}
