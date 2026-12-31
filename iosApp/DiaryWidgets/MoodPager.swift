import AppIntents
import SwiftUI
import WidgetKit

/// [더보기]로 넘긴 자리. 날이 바뀌면 처음부터
enum MoodPage {
    static let size = 5
    private static let defaults = UserDefaults(suiteName: SnapshotStore.group)

    static func shown(on day: String) -> Int {
        defaults?.string(forKey: "moodPageDay") == day ? defaults?.integer(forKey: "moodPage") ?? 0 : 0
    }

    /// 오늘 일기를 쓰면 처음부터
    static func reset() {
        defaults?.removeObject(forKey: "moodPageDay")
    }

    static func next() {
        let day = DayKey.string(.now)
        let page = shown(on: day) + 1
        defaults?.set(day, forKey: "moodPageDay")
        defaults?.set(page, forKey: "moodPage")
    }
}

struct MoreMoodsIntent: AppIntent {
    static let title: LocalizedStringResource = "More moods"
    /// 단축어 앱에는 보이지 않음
    static let isDiscoverable = false

    func perform() async throws -> some IntentResult {
        MoodPage.next()
        return .result()
    }
}

/// 기분 다섯 개씩 옆으로 넘기는 줄
struct MoodPager: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// `TypeStep.micro`와 같은 크기
    @ScaledMetric(relativeTo: .caption) private var nameSize: CGFloat = 12
    let snapshot: Snapshot
    let page: Int
    let look: Look

    private static let gap: CGFloat = 8

    var body: some View {
        GeometryReader { space in
            let count = CGFloat(MoodPage.size)
            let widest = (space.size.width - Self.gap * count) / (count + 1)
            let names = fits(in: (space.size.width - min(36, widest)) / count)
            let face = min(names ? 36 : 40, widest)
            // 첫 얼굴과 [더보기]가 여백 선에 붙음
            let slot = (space.size.width - face) / count
            HStack(alignment: .top, spacing: 0) {
                faces(slot: slot, face: face, names: names)
                    .frame(width: slot * count, alignment: .leading)
                    .padding(.leading, Self.gap)
                    .clipped()
                    .mask { edges }
                    .padding(.leading, -Self.gap)
                more(face: face, names: names)
            }
            // 이름이 없으면 줄 높이가 낮아져 가운데로
            .frame(maxHeight: .infinity, alignment: names ? .top : .center)
        }
        // 얼굴 36, 사이 6, 이름 한 줄
        .frame(height: max(58, 36 + 6 + nameSize * 4 / 3))
    }

    private var nameFont: UIFont { .systemFont(ofSize: nameSize) }

    private func faces(slot: CGFloat, face: CGFloat, names: Bool) -> some View {
        let start = page * MoodPage.size % max(snapshot.moods.count, 1)
        return HStack(alignment: .top, spacing: 0) {
            ForEach(snapshot.moods.dropFirst(start).prefix(MoodPage.size)) { mood in
                Link(destination: WidgetLink.url(.today, .systemMedium, "?open=today&mood=\(mood.id)")) {
                    cell(name: mood.label, names: names, face: face) { FaceImage(mood: mood.id, side: face, look: look, line: true) }
                }
                .accessibilityLabel(mood.label)
                .frame(width: slot, alignment: .leading)
            }
        }
        .id(start)
        .transition(reduceMotion ? .identity : .push(from: .trailing))
        .animation(reduceMotion ? nil : .timingCurve(0.2, 0, 0, 1, duration: 0.3), value: start)
    }

    private func more(face: CGFloat, names: Bool) -> some View {
        Button(intent: MoreMoodsIntent()) {
            cell(name: snapshot.more, names: names, face: face) {
                ZStack {
                    Circle().fill(look.empty)
                    Chevron().stroke(look.secondary, style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round)).frame(width: 5, height: 10)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(snapshot.more)
    }

    private func cell(name: String, names: Bool, face: CGFloat, @ViewBuilder picture: () -> some View) -> some View {
        VStack(spacing: 6) {
            picture().frame(width: face, height: face)
            if names {
                Text(name).type(.micro).foregroundStyle(look.secondary).lineLimit(1).fixedSize()
            }
        }
        .frame(width: face)
        .contentShape(Rectangle())
    }

    /// 넘어가는 얼굴이 뚝 잘려 보이지 않게 양옆을 풀어 줌
    private var edges: some View {
        HStack(spacing: 0) {
            LinearGradient(colors: [.clear, .black], startPoint: .leading, endPoint: .trailing).frame(width: Self.gap)
            Rectangle()
            LinearGradient(colors: [.black, .clear], startPoint: .leading, endPoint: .trailing).frame(width: Self.gap)
        }
    }

    /// 하나라도 넘치면 이름을 모두 숨김
    private func fits(in slot: CGFloat) -> Bool {
        (snapshot.moods.map(\.label) + [snapshot.more]).allSatisfy {
            ($0 as NSString).size(withAttributes: [.font: nameFont]).width <= slot - 2
        }
    }
}

private struct Chevron: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
        }
    }
}
