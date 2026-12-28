import SwiftUI
import UIKit

/// 앱이 App Group에 적어 둔 요약. 꼴의 원본은 `shared/core/widget`의 `WidgetSnapshot`
struct Snapshot: Decodable {
    struct Mood: Decodable, Identifiable { let id: String; let label: String }
    struct OnMood: Decodable { let background: String; let content: String }

    struct Palette: Decodable {
        let background, text, secondary, accent, accentSoft, empty, ring: String
        let moods: [String: OnMood]
    }

    struct Cell: Decodable {
        enum State: String, Decodable { case empty, today, mood, written }
        let label: String
        let state: State
        let mood: String?
    }

    struct Streak: Decodable {
        let headline: String?
        let lit: Bool?
        let caption: String
        let days: [Cell]
        let speech: String
    }

    struct Month: Decodable {
        struct Top: Decodable { let mood, name, count: String }
        let title, shortTitle: String
        let count: String?
        let top: Top?
        let note: String?
        let weekdays: [String]
        let leading: Int
        let days: [Cell]
        let speech: String
        var weeks: Int { (leading + days.count + 6) / 7 }
    }

    struct Day: Decodable {
        let date: String
        let today: Today
        let streak: Streak
        let month: Month
        let memory: Memory
    }

    static let version = 1

    let version: Int
    let locked: Bool
    let faces: String
    let faceSizes: [Int]
    let moods: [Mood]
    let more: String
    /// 기기가 잠겨 오늘 기분을 가릴 때의 제목
    let written: String
    let light, dark: Palette
    let days: [Day]
    /// 위젯을 고르는 화면에 보일 견본
    let sample: Day
}

enum Today: Decodable {
    struct Before: Decodable { let title, date, question, speech: String }

    struct Written: Decodable {
        let title, date, shortDate, sentence, speech: String
        let mood: String?
        let days: [Snapshot.Cell]
    }

    case before(Before)
    case written(Written)

    private enum Key: CodingKey { case kind }

    init(from decoder: Decoder) throws {
        let kind = try decoder.container(keyedBy: Key.self).decode(String.self, forKey: .kind)
        self = kind == "before" ? .before(try Before(from: decoder)) : .written(try Written(from: decoder))
    }
}

enum Memory: Decodable {
    struct Entry: Decodable {
        let title, date, shortDate, entry, speech: String
        let mood, text, photo: String?
    }

    struct Hidden: Decodable { let title, note, speech: String }
    struct Nothing: Decodable { let title, date, note, speech: String }

    case entry(Entry)
    case hidden(Hidden)
    case nothing(Nothing)

    private enum Key: CodingKey { case kind }

    init(from decoder: Decoder) throws {
        switch try decoder.container(keyedBy: Key.self).decode(String.self, forKey: .kind) {
        case "entry": self = .entry(try Entry(from: decoder))
        case "hidden": self = .hidden(try Hidden(from: decoder))
        default: self = .nothing(try Nothing(from: decoder))
        }
    }
}

/// 요약과 그림이 있는 폴더. `IosWidgetHost.kt`와 같은 자리
enum SnapshotStore {
    static let group = "group.org.sjhstudio.diary"

    private static var folder: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?.appending(path: "nobackup/widget")
    }

    /// 없거나, 읽지 못하거나, 앱과 확장의 버전이 어긋나면 nil
    static func read() -> Snapshot? {
        guard let folder, let data = try? Data(contentsOf: folder.appending(path: "snapshot.json")) else { return nil }
        guard let snapshot = try? JSONDecoder().decode(Snapshot.self, from: data), snapshot.version == Snapshot.version else { return nil }
        return snapshot
    }

    /// 달력 한 장에 같은 얼굴이 여러 번 나와 읽은 그림을 나눠 씀. 테마가 바뀌면 경로도 바뀜
    private static let images = NSCache<NSString, UIImage>()

    static func image(_ path: String, side: CGFloat) -> UIImage? {
        let key = "\(path) \(side)" as NSString
        if let image = images.object(forKey: key) { return image }
        guard let image = source(path).flatMap({ read($0, side: side) }) else { return nil }
        images.setObject(image, forKey: key)
        return image
    }

    /// 한 변이 `side`인 칸을 채우게 가운데를 잘라 읽음
    /// 이레 치를 한 번에 그려, 나눠 쓰지 않는 사진은 들고 있지 않음
    static func photo(_ path: String, side: CGFloat) -> UIImage? {
        guard let source = source(path),
              let info = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
              let width = info[kCGImagePropertyPixelWidth] as? CGFloat, let height = info[kCGImagePropertyPixelHeight] as? CGFloat,
              min(width, height) > 0
        else { return nil }
        guard let filling = read(source, side: side * max(width, height) / min(width, height)) else { return nil }
        let square = min(filling.size.width, filling.size.height)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        format.preferredRange = .standard
        return UIGraphicsImageRenderer(size: CGSize(width: square, height: square), format: format).image { _ in
            filling.draw(at: CGPoint(x: (square - filling.size.width) / 2, y: (square - filling.size.height) / 2))
        }
    }

    private static func source(_ path: String) -> CGImageSource? {
        folder.flatMap { CGImageSourceCreateWithURL($0.appending(path: path) as CFURL, nil) }
    }

    /// 확장이 쓸 수 있는 메모리가 30MB라 보일 크기로 줄여 읽음. `side`는 긴 변
    private static func read(_ source: CGImageSource, side: CGFloat) -> UIImage? {
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceThumbnailMaxPixelSize: side * 3,
        ]
        return CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary).map { UIImage(cgImage: $0) }
    }
}
