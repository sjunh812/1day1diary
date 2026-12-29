import SwiftUI
import WidgetKit

/// 이번 달 기분 달력
struct MonthWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: DiaryWidgetKind.month.rawValue, provider: DiaryProvider()) { entry in
            DiaryCard(kind: .month, entry: entry) { day, look, family in
                MonthView(month: day.month, look: look, family: family)
                    .cardColumn()
                    .diaryCard(look.background, speech: day.month.speech, opens: WidgetLink.url(.month, family, "?open=month"))
            }
        }
        .configurationDisplayName("widget_month_name")
        .description("widget_month_about")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
        .diaryPlaces()
    }
}

private struct MonthView: View {
    // 글자 단계마다 한 줄 높이. 달력은 남은 높이를 씀
    @ScaledMetric(relativeTo: .title) private var displayLine: CGFloat = 34
    @ScaledMetric(relativeTo: .headline) private var headLine: CGFloat = 24
    @ScaledMetric(relativeTo: .caption) private var weekdayLine: CGFloat = 15
    let month: Snapshot.Month
    let look: Look
    let family: WidgetFamily

    var body: some View {
        // 기기마다 위젯 크기가 달라 달력은 남은 자리에서 잼
        GeometryReader { space in
            Group {
                switch family {
                case .systemLarge: large(space.size)
                case .systemMedium: medium(height: space.size.height)
                default: small(space.size)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        }
    }

    private func small(_ space: CGSize) -> some View {
        let gap: CGFloat = 2.8
        let widest = (space.width - gap * 6) / 7
        return VStack(alignment: .leading, spacing: 10) {
            smallHead
            MonthGrid(month: month, look: look, side: min(widest, fit(space.height - headLine - 10, gap: gap)), gap: gap, spread: true)
        }
    }

    private func medium(height: CGFloat) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: month.note == nil ? 4 : 6) {
                title(.title1)
                Text(month.note ?? month.count ?? "").font(month.note == nil ? .caption13 : .body15).lineSpacing(2).foregroundStyle(look.secondary)
                    .lineLimit(4).minimumScaleFactor(0.8)
                Spacer(minLength: 0)
                if let top = month.top {
                    HStack(spacing: 6) {
                        FaceImage(mood: top.mood, side: 24, look: look, line: true).frame(width: 24, height: 24)
                        // 기분 이름이 길면 얼굴과 편수만
                        ViewThatFits(in: .horizontal) {
                            Text("\(top.name) \(top.count)")
                            Text(top.count)
                        }
                        .font(.body15).foregroundStyle(look.text).lineLimit(1)
                    }
                    .removedWhenLocked()
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            MonthGrid(month: month, look: look, side: min(fit(height, gap: 4), 25), gap: 4, line: true)
        }
    }

    /// 줄 수에 맞춰 높이를 채우는 얼굴 크기
    private func fit(_ height: CGFloat, gap: CGFloat) -> CGFloat {
        (height - gap * CGFloat(month.weeks - 1)) / CGFloat(month.weeks)
    }

    /// 요일은 첫 주에 붙이고, 남는 높이는 주 사이와 제목 아래에 나눔
    private func large(_ space: CGSize) -> some View {
        let weeks = CGFloat(month.weeks)
        let free = space.height - displayLine - weekdayLine - 8
        // 작은 위젯이나 여섯 주인 달에도 얼굴이 붙지 않게
        let side = min(34, (space.width - 8 * 6) / 7, (free - 16 - 8 * (weeks - 1)) / weeks)
        let gap = min(15, (free - 16 - side * weeks) / (weeks - 1))
        return VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 0) {
                title(.display).layoutPriority(1)
                Spacer(minLength: 16)
                // 첫 일기 안내도 편수 자리에
                Text(month.count ?? month.note ?? "").font(month.note == nil ? .body15 : .caption13).foregroundStyle(look.secondary)
                    .lineLimit(2).multilineTextAlignment(.trailing).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 8).frame(maxHeight: 24)
            HStack(spacing: 0) {
                ForEach(month.weekdays.indices, id: \.self) { index in
                    if index > 0 { Spacer(minLength: 0) }
                    Text(month.weekdays[index]).font(.micro).foregroundStyle(look.secondary).lineLimit(1).fixedSize().frame(width: side)
                }
            }
            MonthGrid(month: month, look: look, side: side, gap: gap, spread: true, numbers: true, line: true).padding(.top, 8)
        }
    }

    /// 줄인 이름과도 나란히 안 들어가면 편수를 뺌
    private var smallHead: some View {
        ViewThatFits(in: .horizontal) {
            smallHead(month.title, month.count)
            smallHead(month.shortTitle, month.count)
            smallHead(month.title, nil)
            smallHead(month.shortTitle, nil)
        }
    }

    private func smallHead(_ name: String, _ count: String?) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 0) {
            Text(name).font(.headline17).foregroundStyle(look.text)
            Spacer(minLength: 8)
            Text(count ?? "").font(.caption13).foregroundStyle(look.secondary)
        }
        .lineLimit(1)
    }

    /// 긴 달 이름은 줄인 이름으로(September → Sep)
    private func title(_ font: Font) -> some View {
        ViewThatFits(in: .horizontal) {
            Text(month.title)
            Text(month.shortTitle)
        }
        .font(font).foregroundStyle(look.text).lineLimit(1)
    }
}

/// 한 달 치 얼굴
private struct MonthGrid: View {
    let month: Snapshot.Month
    let look: Look
    let side: CGFloat
    let gap: CGFloat
    /// 양 끝이 여백 선에 붙게 가로로 벌림
    var spread = false
    /// 안 쓴 날은 날짜
    var numbers = false
    /// 색조·투명 모드에서도 표정을 알아볼 크기
    var line = false

    var body: some View {
        VStack(spacing: gap) {
            ForEach(0..<month.weeks, id: \.self) { week in
                HStack(spacing: spread ? 0 : gap) {
                    ForEach(0..<7, id: \.self) { weekday in
                        if spread, weekday > 0 { Spacer(minLength: 0) }
                        day(week * 7 + weekday - month.leading).frame(width: side, height: side)
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func day(_ index: Int) -> some View {
        if month.days.indices.contains(index) {
            let shown = month.days[index]
            ZStack {
                if !(numbers && shown.state == .empty) {
                    DayFace(cell: shown, side: side, look: look, line: line)
                }
                if numbers, shown.state == .empty || shown.state == .today {
                    Text(shown.label).font(.caption13).foregroundStyle(look.secondary)
                }
            }
        } else {
            Color.clear
        }
    }
}
