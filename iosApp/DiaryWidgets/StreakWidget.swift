import SwiftUI
import WidgetKit

/// 며칠째 썼는지와 최근 기분
struct StreakWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: DiaryWidgetKind.streak.rawValue, provider: DiaryProvider()) { entry in
            DiaryCard(kind: .streak, entry: entry) { day, look, family in
                StreakView(streak: day.streak, look: look, small: family == .systemSmall)
                    .cardColumn()
                    .diaryCard(look.background, speech: day.streak.speech, opens: WidgetLink.url(.streak, family, "?open=today"))
            }
        }
        .configurationDisplayName("widget_streak_name")
        .description("widget_streak_about")
        .supportedFamilies([.systemSmall, .systemMedium])
        .diaryPlaces()
    }
}

private struct StreakView: View {
    let streak: Snapshot.Streak
    let look: Look
    let small: Bool

    var body: some View {
        Spaced {
            if streak.headline == nil {
                Text(streak.caption).font(.body15).lineSpacing(small ? 1 : 3).lineLimit(small ? 4 : 2).minimumScaleFactor(0.8).foregroundStyle(look.text)
            } else if small {
                VStack(alignment: .leading, spacing: 2) {
                    ViewThatFits(in: .horizontal) { headlines { $0 } }
                    caption.lineLimit(2)
                }
            } else {
                ViewThatFits(in: .horizontal) {
                    headlines { headline in
                        HStack(spacing: 12) {
                            headline
                            Spacer(minLength: 0)
                            caption.lineLimit(1)
                        }
                    }
                }
            }
        } below: {
            if small {
                // 작은 아이폰에서도 얼굴끼리 붙지 않게
                ViewThatFits(in: .horizontal) {
                    ForEach([22, 20, 18], id: \.self) { RecentDays(cells: streak.days.suffix(5), side: $0, look: look, labels: false) }
                }
            } else {
                RecentDays(cells: streak.days, side: 34, look: look)
            }
        }
    }

    /// 큰 것부터. 네 자리 수가 좁은 자리에 안 들어가면 글자를 줄이고, 그래도 모자라면 불꽃을 뺌. 안드로이드와 같음
    private func headlines(@ViewBuilder _ row: @escaping (Headline) -> some View) -> some View {
        // 이모지는 색조·투명 모드에서 한 덩어리로 칠해짐
        let flames = streak.lit == nil || look.tinted ? [nil] : [streak.lit, nil]
        let choices = flames.flatMap { lit in
            [Font.display, .title1, .headline17].map { Headline(text: streak.headline ?? "", lit: lit, font: $0, look: look) }
        }
        return ForEach(choices.indices, id: \.self) { row(choices[$0]) }
    }

    private var caption: some View {
        Text(streak.caption).font(.caption13).minimumScaleFactor(0.8).foregroundStyle(look.secondary)
    }
}

private struct Headline: View {
    let text: String
    /// 불꽃이 없으면 nil
    let lit: Bool?
    let font: Font
    let look: Look

    var body: some View {
        HStack(spacing: 6) {
            if let lit {
                Text(verbatim: "🔥").font(.system(size: 22)).fixedSize().frame(width: 24).opacity(lit ? 1 : 0.4)
            }
            Text(text).font(font).foregroundStyle(look.text).lineLimit(1).minimumScaleFactor(0.8)
        }
    }
}
