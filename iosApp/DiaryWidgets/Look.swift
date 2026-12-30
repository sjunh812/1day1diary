import SwiftUI
import WidgetKit

/// 디자인 시스템 글자 단계(`docs/design.md`). 위젯은 기기 기본 글꼴
/// 기본 크기에서는 28·22·17·15·13·12이고 기기의 글자 크기를 따라 커짐([DiaryCard]가 상한)
enum TypeStep {
    case display, title1, headline, body, caption, micro

    /// 홈 화면에 놓인 위젯에서는 `Font.system(_:weight:)`의 굵기가 빠져 `weight`를 따로 붙임
    var font: Font {
        switch self {
        case .display: .title.weight(.bold)
        case .title1: .title2.weight(.bold)
        case .headline: .headline
        case .body: .subheadline
        case .caption: .footnote
        case .micro: .caption
        }
    }

    private var style: UIFont.TextStyle {
        switch self {
        case .display: .title1
        case .title1: .title2
        case .headline: .headline
        case .body: .subheadline
        case .caption: .footnote
        case .micro: .caption1
        }
    }

    /// 글자 크기에 견준 줄 높이
    private var ratio: CGFloat {
        switch self {
        case .display: 38 / 28
        case .title1: 30 / 22
        case .headline: 24 / 17
        case .body: 22 / 15
        case .caption: 18 / 13
        case .micro: 16 / 12
        }
    }

    /// 글꼴의 줄 높이가 디자인보다 낮은 만큼
    func leading(at size: DynamicTypeSize) -> CGFloat {
        let font = UIFont.preferredFont(forTextStyle: style, compatibleWith: UITraitCollection(preferredContentSizeCategory: .init(size)))
        return max(0, font.pointSize * ratio - font.lineHeight)
    }
}

private struct Typed: ViewModifier {
    @Environment(\.dynamicTypeSize) private var size
    @Environment(\.tightLines) private var tight
    let step: TypeStep

    func body(content: Content) -> some View {
        let leading = tight ? 0 : step.leading(at: size)
        content.font(step.font).lineSpacing(leading).padding(.vertical, leading / 2)
    }
}

private struct TightLines: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    /// 낮은 위젯에서 줄 높이를 글꼴 그대로 좁힘
    var tightLines: Bool {
        get { self[TightLines.self] }
        set { self[TightLines.self] = newValue }
    }
}

extension View {
    /// 글자 단계의 크기, 굵기, 줄 높이
    func type(_ step: TypeStep) -> some View { modifier(Typed(step: step)) }
}

/// 화면 모드와 색조·투명 모드에 맞춘 색
/// 색조·투명 모드는 시스템이 투명도만 남기고 한 색으로 칠함
struct Look {
    let snapshot: Snapshot
    let dark: Bool
    let tinted: Bool
    /// 카드 바탕이 그려지는가. 색조·투명 모드와 스탠바이, 카플레이는 시스템이 바탕을 뺌
    let filled: Bool

    private var palette: Snapshot.Palette { dark ? snapshot.dark : snapshot.light }

    var background: Color { Color(hex: palette.background) }
    var text: Color { tinted ? .primary : Color(hex: palette.text) }
    var secondary: Color { tinted ? .primary.opacity(0.7) : Color(hex: palette.secondary) }
    var accent: Color { tinted ? .primary : Color(hex: palette.accent) }
    var accentSoft: Color { tinted ? .primary.opacity(0.2) : Color(hex: palette.accentSoft) }
    var empty: Color { tinted ? .primary.opacity(0.15) : Color(hex: palette.empty) }
    var ring: Color { tinted ? .primary.opacity(0.5) : Color(hex: palette.ring) }

    func mood(_ id: String) -> Color { palette.moods[id].map { Color(hex: $0.background) } ?? background }
    func onMood(_ id: String) -> Color { filled ? palette.moods[id].map { Color(hex: $0.content) } ?? text : text }

    /// 큰 표정이나 테마 그림. 둘레의 빈 곳이 없는 그림이라 그대로 가운데와 끝에 맞춤
    func portrait(_ mood: String, wide: Bool) -> UIImage? {
        let path = "\(snapshot.faces)/\(filled ? "card-" + folder : "card-line")/\(mood)-\(wide ? "medium" : "small").png"
        return SnapshotStore.image(path, side: wide ? 156 : 120)
    }

    /// 선 굵기가 맞게 [side]에 가장 가까운 크기로 그린 얼굴
    func face(_ mood: String, side: CGFloat) -> UIImage? {
        guard let size = snapshot.faceSizes.min(by: { abs(CGFloat($0) - side) < abs(CGFloat($1) - side) }) else { return nil }
        return SnapshotStore.image("\(snapshot.faces)/\(tinted ? "line" : folder)/\(mood)-\(size).png", side: side)
    }

    private var folder: String { dark ? "dark" : "light" }
}

extension Color {
    /// `#RRGGBB`
    init(hex: String) {
        let value = UInt32(hex.dropFirst(), radix: 16) ?? 0
        self.init(.sRGB, red: Double(value >> 16 & 0xFF) / 255, green: Double(value >> 8 & 0xFF) / 255, blue: Double(value & 0xFF) / 255)
    }
}

/// 기분 얼굴. [line]이면 색조·투명 모드에서 선 그림, 아니면 점
struct FaceImage: View {
    let mood: String
    let side: CGFloat
    let look: Look
    var line = false

    var body: some View {
        if look.tinted, !line {
            Circle().fill(look.text)
        } else if look.tinted {
            picture.background(look.empty, in: Circle())
        } else {
            picture
        }
    }

    @ViewBuilder
    private var picture: some View {
        if let image = look.face(mood, side: side) {
            Image(uiImage: image).renderingMode(look.tinted ? .template : .original).resizable().scaledToFit().foregroundStyle(look.text)
        } else {
            Circle().fill(look.mood(mood))
        }
    }
}

/// 날 하나
struct DayFace: View {
    @Environment(\.redactionReasons) private var hidden
    let cell: Snapshot.Cell
    let side: CGFloat
    let look: Look
    /// 최근 7일처럼 얼굴이 커서 선 그림이 보이는 자리
    var line = false

    /// 잠긴 기기에서는 앱 잠금 때처럼 쓴 날만
    private var state: Snapshot.Cell.State {
        cell.state == .mood && hidden.contains(.privacy) ? .written : cell.state
    }

    var body: some View {
        Group {
            switch state {
            case .empty: Circle().fill(look.empty)
            case .today: Circle().strokeBorder(look.ring, lineWidth: 1.5)
            case .written: Mark(icon: .check, side: side, look: look)
            case .mood: FaceImage(mood: cell.mood ?? "", side: side, look: look, line: line).privacySensitive()
            }
        }
        .frame(width: side, height: side)
    }
}

/// 옅은 강조 동그라미 위의 그림. 작아져도 선이 묻히지 않게 굵기는 동그라미보다 천천히 줄임
struct Mark: View {
    let icon: MarkIcon
    let side: CGFloat
    let look: Look

    var body: some View {
        icon.stroke(look.accent, style: StrokeStyle(lineWidth: icon.line(in: side), lineCap: .round, lineJoin: .round))
            .frame(width: side / 2, height: side / 2)
            .frame(width: side, height: side)
            .background(look.accentSoft, in: Circle())
    }
}

/// 그림 아래 글. 긴 언어에서 글이 잘리면 그림을, 그다음 줄 높이를 줄이고, 그래도 모자라면 글만
struct MarkColumn<Words: View>: View {
    let icon: MarkIcon
    let look: Look
    @ViewBuilder let words: Words

    var body: some View {
        ViewThatFits(in: .vertical) {
            column(side: 48, gap: 16)
            column(side: 40, gap: 10)
            column(side: 40, gap: 10).environment(\.tightLines, true)
            words.minimumScaleFactor(0.8)
        }
        .cardColumn()
    }

    private func column(side: CGFloat, gap: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: gap) {
            Mark(icon: icon, side: side, look: look)
            words.fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// 덜 중요한 날짜 한 줄. 안 들어가면 요일이나 연도를 뺀 날짜
struct DateLine: View {
    let date: String
    let short: String

    var body: some View {
        ViewThatFits(in: .horizontal) {
            Text(date)
            Text(short)
        }
        .type(.caption).lineLimit(1).minimumScaleFactor(0.8)
    }
}

/// 앱 아이콘과 같은 선 그림. 24칸 기준
enum MarkIcon: Shape {
    case pen, lock, check

    /// 연필과 자물쇠는 선이 촘촘해 체크보다 조금 얇게
    func line(in side: CGFloat) -> CGFloat {
        self == .check ? 0.8 + side * 0.03 : 2
    }

    func path(in rect: CGRect) -> Path {
        var path = Path()
        switch self {
        case .pen:
            path.addLines([CGPoint(x: 14.5, y: 5.5), CGPoint(x: 18.5, y: 9.5), CGPoint(x: 9, y: 19), CGPoint(x: 5, y: 19), CGPoint(x: 5, y: 15)])
            path.closeSubpath()
            path.addLines([CGPoint(x: 13, y: 7), CGPoint(x: 17, y: 11)])
        case .lock:
            path.addRoundedRect(in: CGRect(x: 5, y: 10.5, width: 14, height: 10), cornerSize: CGSize(width: 2, height: 2), style: .circular)
            path.move(to: CGPoint(x: 8, y: 10.5))
            path.addLine(to: CGPoint(x: 8, y: 8))
            path.addArc(center: CGPoint(x: 12, y: 8), radius: 4, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
            path.addLine(to: CGPoint(x: 16, y: 10.5))
        case .check:
            path.addLines([CGPoint(x: 20, y: 6), CGPoint(x: 9, y: 17), CGPoint(x: 4, y: 12)])
        }
        return path.applying(CGAffineTransform(translationX: rect.minX, y: rect.minY).scaledBy(x: rect.width / 24, y: rect.height / 24))
    }
}

/// 최근 며칠. 첫 얼굴과 끝 얼굴이 여백 선에 붙음
struct RecentDays: View {
    let cells: [Snapshot.Cell]
    let side: CGFloat
    let look: Look
    var labels = true

    var body: some View {
        HStack(spacing: 0) {
            ForEach(cells.indices, id: \.self) { index in
                if index > 0 { Spacer(minLength: 3) }
                VStack(spacing: 8) {
                    if labels {
                        Text(cells[index].label).type(.micro).lineLimit(1).fixedSize()
                            .foregroundStyle(index == cells.count - 1 ? look.text : look.secondary)
                    }
                    DayFace(cell: cells[index], side: side, look: look, line: labels)
                }
                .frame(width: side)
            }
        }
    }
}

/// 기분 색을 채운 소. 큰 표정 아래 글 두 줄. 기분이 없으면 아이콘
struct MoodCard: View {
    @Environment(\.redactionReasons) private var hidden
    let mood: String?
    let title: String
    let date: String
    let shortDate: String
    let icon: MarkIcon
    let look: Look
    /// 중은 글 옆에 표정
    var wide = false

    var body: some View {
        if let mood, !hidden.contains(.privacy) {
            if wide {
                // 표정과 테마 그림의 가운데를 같은 선에. 글 자리가 모자라면 끝에 붙임
                ViewThatFits(in: .horizontal) {
                    beside(mood).padding(.trailing, inset(mood))
                    beside(mood)
                }
                .padding(WidgetSpace.padding)
                .frame(maxHeight: .infinity)
            } else {
                VStack(alignment: .leading, spacing: 0) {
                    portrait(mood).padding(.bottom, 12).frame(maxWidth: .infinity, maxHeight: .infinity)
                    words(mood).layoutPriority(1)
                }
                .padding(WidgetSpace.padding)
            }
        } else {
            MarkColumn(icon: icon, look: look) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).type(.headline).foregroundStyle(look.text)
                    DateLine(date: date, short: shortDate).foregroundStyle(look.secondary)
                }
            }
        }
    }

    /// 그림의 가운데가 안쪽 여백에서 58 떨어지게
    private func inset(_ mood: String) -> CGFloat {
        max(0, 58 - (look.portrait(mood, wide: wide)?.size.width ?? 0) / 3 / 2)
    }

    private func beside(_ mood: String) -> some View {
        HStack(spacing: 12) {
            words(mood).frame(maxWidth: .infinity, alignment: .leading)
            portrait(mood)
        }
    }

    private func words(_ mood: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).type(.headline).lineLimit(2)
            DateLine(date: date, short: shortDate)
        }
        .foregroundStyle(look.onMood(mood))
    }

    /// 자리가 모자라면 줄이고, 원래 크기보다 키우지는 않음
    @ViewBuilder
    private func portrait(_ mood: String) -> some View {
        if let face = look.portrait(mood, wide: wide) {
            Image(uiImage: face)
                .renderingMode(look.filled ? .original : .template)
                .resizable()
                .scaledToFit()
                .foregroundStyle(look.text)
                .frame(maxWidth: face.size.width / 3, maxHeight: face.size.height / 3)
                .privacySensitive()
        }
    }

    func background() -> MoodBackground { MoodBackground(mood: mood, look: look) }
}

/// 기분 색 바탕. 잠긴 기기에서는 보통 카드색
struct MoodBackground: View {
    @Environment(\.redactionReasons) private var hidden
    let mood: String?
    let look: Look

    var body: some View {
        if let mood, !hidden.contains(.privacy) { look.mood(mood) } else { look.background }
    }
}

enum WidgetSpace {
    static let padding: CGFloat = 18
    /// 위젯은 글자를 따라 커지지 않아 1.3배쯤에서 멈추고, 낮은 위젯에서는 덜 키움. 안드로이드와 같음
    static func largestType(height: CGFloat) -> DynamicTypeSize {
        switch height {
        case ..<150: .large
        case ..<165: .xLarge
        default: .xxLarge
        }
    }
}

/// 제목과 내용 사이는 20, 낮은 위젯에서는 6까지 좁히고 그래도 모자라면 줄 높이를 줄임
struct Spaced<Head: View, Content: View>: View {
    @ViewBuilder let head: Head
    @ViewBuilder let below: Content

    var body: some View {
        ViewThatFits(in: .vertical) {
            column
            column.environment(\.tightLines, true)
        }
    }

    private var column: some View {
        VStack(alignment: .leading, spacing: 0) {
            head.layoutPriority(1)
            Spacer(minLength: 6).frame(maxHeight: 20)
            below
        }
    }
}

extension View {
    /// 남는 높이는 위아래로 똑같이
    func cardColumn() -> some View {
        padding(WidgetSpace.padding).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    }
}

/// 앱을 여는 주소. 원본은 공유 코드의 `WidgetLink`
enum WidgetLink {
    static func url(_ kind: DiaryWidgetKind, _ family: WidgetFamily, _ query: String = "") -> URL {
        URL(string: "diary-widget://\(kind.rawValue)/\(size(family))\(query)")!
    }

    static func size(_ family: WidgetFamily) -> String {
        switch family {
        case .systemLarge: "large"
        case .systemMedium: "medium"
        default: "small"
        }
    }
}

/// 요약을 읽었으면 [content], 아니면 앱을 열라는 안내
struct DiaryCard<Content: View>: View {
    @Environment(\.colorScheme) private var scheme
    @Environment(\.widgetRenderingMode) private var mode
    @Environment(\.widgetFamily) private var family
    @Environment(\.showsWidgetContainerBackground) private var showsBackground
    let kind: DiaryWidgetKind
    let entry: DiaryEntry
    @ViewBuilder let content: (Snapshot.Day, Look, WidgetFamily) -> Content

    var body: some View {
        if let snapshot = entry.snapshot, let day = entry.day {
            let tinted = mode != .fullColor
            let look = Look(snapshot: snapshot, dark: scheme == .dark, tinted: tinted, filled: showsBackground && !tinted)
            content(day, look, family).dynamicTypeSize(...WidgetSpace.largestType(height: entry.height))
        } else {
            VStack(alignment: .leading, spacing: 14) {
                Text(LocalizedStringKey("widget_" + kind.rawValue + "_name")).type(.headline)
                Text("widget_open_app").type(.body)
            }
            .cardColumn()
            .diaryCard(Color(uiColor: .systemBackground), speech: String(localized: "widget_open_app"), opens: WidgetLink.url(kind, family))
            .dynamicTypeSize(...WidgetSpace.largestType(height: entry.height))
        }
    }
}
