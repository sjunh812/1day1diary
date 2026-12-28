import SwiftUI
import WidgetKit

/// 오늘. 쓰기 전에는 기분을 고르고, 쓴 뒤에는 오늘 일기를 보임
struct TodayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: DiaryWidgetKind.today.rawValue, provider: DiaryProvider()) { entry in
            DiaryCard(kind: .today, entry: entry) { day, look, family in
                TodayView(today: day.today, look: look, page: entry.page, small: family == .systemSmall)
            }
        }
        .configurationDisplayName("widget_today_name")
        .description("widget_today_about")
        .supportedFamilies([.systemSmall, .systemMedium])
        .diaryPlaces()
    }
}

private struct TodayView: View {
    @Environment(\.redactionReasons) private var hidden
    let today: Today
    let look: Look
    let page: Int
    let small: Bool

    private var link: URL { WidgetLink.url(.today, small ? .systemSmall : .systemMedium, "?open=today") }

    /// 잠긴 기기에서는 기분 대신 쓴 사실만
    private func shown(_ title: String) -> String {
        hidden.contains(.privacy) ? look.snapshot.written : title
    }

    var body: some View {
        switch today {
        case let .before(before):
            if small {
                MarkColumn(icon: .pen, look: look) {
                    Text(before.title).font(.headline17).lineSpacing(3).lineLimit(3).foregroundStyle(look.text)
                }
                .diaryCard(look.background, speech: before.speech, opens: link)
            } else {
                Spaced {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(before.date).font(.caption13).foregroundStyle(look.secondary)
                        Text(before.question).font(.headline17).foregroundStyle(look.text)
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    .accessibilityElement(children: .combine)
                } below: {
                    MoodPager(snapshot: look.snapshot, page: page, look: look)
                }
                .cardColumn()
                // 얼굴과 [더보기]를 따로 눌러야 해 카드 전체를 한 번에 읽지 않음
                .diaryCard(look.background, speech: nil, opens: link)
            }
        case let .written(written):
            if small {
                let card = MoodCard(mood: written.mood, title: shown(written.title), date: written.date, shortDate: written.shortDate, icon: .check, look: look)
                card.diaryCard(card.background(), speech: written.speech, opens: link)
            } else {
                Spaced {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(written.date).font(.caption13).foregroundStyle(look.secondary)
                        Text(shown(written.sentence)).font(.headline17).minimumScaleFactor(0.8).foregroundStyle(look.text)
                    }
                    .lineLimit(1)
                } below: {
                    RecentDays(cells: written.days, side: 34, look: look)
                }
                .cardColumn()
                .diaryCard(look.background, speech: written.speech, opens: link)
            }
        }
    }
}
