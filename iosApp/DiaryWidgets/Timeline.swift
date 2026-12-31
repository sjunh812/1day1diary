import WidgetKit

struct DiaryEntry: TimelineEntry {
    let date: Date
    let snapshot: Snapshot?
    /// 요약에 그날이 없으면 nil. 한 달 넘게 앱을 열지 않음
    let day: Snapshot.Day?
    /// 위젯 높이
    let height: CGFloat
    var page = 0
}

/// 자정마다 다음 날 내용으로 바뀜. 새 일기는 앱이 바로 다시 그리게 함
struct DiaryProvider: TimelineProvider {
    private static let days = 7

    func placeholder(in context: Context) -> DiaryEntry {
        DiaryEntry(date: .now, snapshot: nil, day: nil, height: context.displaySize.height)
    }

    /// 위젯을 고르는 화면에는 내 일기 대신 견본
    func getSnapshot(in context: Context, completion: @escaping (DiaryEntry) -> Void) {
        completion(context.isPreview ? sample(in: context) : entries(count: 1, in: context)[0])
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<DiaryEntry>) -> Void) {
        let entries = entries(count: Self.days, in: context)
        if case .written = entries.first?.day?.today { MoodPage.reset() }
        // 앱이 꺼진 동안 시간대가 바뀌어도 하루 안에 새 날짜로 다시 만듦
        completion(Timeline(entries: entries, policy: .after(entries[1].date)))
    }

    private func sample(in context: Context) -> DiaryEntry {
        let snapshot = SnapshotStore.read()
        return DiaryEntry(date: .now, snapshot: snapshot, day: snapshot?.sample, height: context.displaySize.height)
    }

    private func entries(count: Int, in context: Context) -> [DiaryEntry] {
        let snapshot = SnapshotStore.read()
        let calendar = Calendar(identifier: .gregorian)
        let start = calendar.startOfDay(for: .now)
        return (0..<count).compactMap { offset in
            guard let day = calendar.date(byAdding: .day, value: offset, to: start) else { return nil }
            // 서머타임이 자정에 시작하는 곳에서는 날을 더해도 시작 시각이 1시로 남음
            let midnight = calendar.startOfDay(for: day)
            let key = DayKey.string(midnight)
            return DiaryEntry(
                date: offset == 0 ? .now : midnight,
                snapshot: snapshot,
                day: snapshot?.days.first { $0.date == key },
                height: context.displaySize.height,
                page: MoodPage.shown(on: key)
            )
        }
    }
}

/// 요약의 날짜와 같은 꼴(2026-12-28)
enum DayKey {
    static func string(_ date: Date) -> String {
        let parts = Calendar(identifier: .gregorian).dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }
}
