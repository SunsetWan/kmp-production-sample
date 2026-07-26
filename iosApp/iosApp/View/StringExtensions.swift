/*
 Purpose:
 Converts HTML-encoded RSS text into plain strings suitable for native iOS presentation.

 Architecture / Dependencies:
 Uses Foundation's NSAttributedString HTML importer and falls back to the original value when
 decoding fails. FeedRow and PostRow consume this helper for titles and descriptions received
 from KMP models.

 用途：
 将 RSS 数据中的 HTML 编码文本还原成适合原生界面展示的普通字符串。

 架构与依赖：
 实现依赖 Foundation 的 NSAttributedString HTML 解析能力，失败时保留原始文本；
 FeedRow 与 PostRow 使用它处理从 KMP 模型取得的标题和摘要。
 */

import Foundation

extension String {
    func decodeHtmlEntities() -> String {
        guard let data = self.data(using: .utf8) else {
            return self
        }

        let options: [NSAttributedString.DocumentReadingOptionKey: Any] = [
            .documentType: NSAttributedString.DocumentType.html,
            .characterEncoding: String.Encoding.utf8.rawValue
        ]

        do {
            let attributedString = try NSAttributedString(data: data, options: options, documentAttributes: nil)
            return attributedString.string
        } catch {
            print("Error decoding HTML entities: \(error)")
            return self
        }
    }
}
