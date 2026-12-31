import SwiftUI
import WidgetKit

/// 지난 오늘 쓴 일기
struct MemoryWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: DiaryWidgetKind.memory.rawValue, provider: DiaryProvider()) { entry in
            DiaryCard(kind: .memory, entry: entry) { day, look, family in
                MemoryView(memory: day.memory, look: look, small: family == .systemSmall)
            }
        }
        .configurationDisplayName("widget_memory_name")
        .description("widget_memory_about")
        .supportedFamilies([.systemSmall, .systemMedium])
        .diaryPlaces()
    }
}

private struct MemoryView: View {
    let memory: Memory
    let look: Look
    let small: Bool

    private func link(_ query: String) -> URL { WidgetLink.url(.memory, small ? .systemSmall : .systemMedium, query) }

    var body: some View {
        switch memory {
        case let .nothing(nothing):
            // 좁은 자리에서는 줄 높이를 줄이고, 그래도 모자라면 날짜를 뺌
            ViewThatFits(in: .vertical) {
                guide(nothing).fixedSize(horizontal: false, vertical: true)
                guide(nothing).fixedSize(horizontal: false, vertical: true).environment(\.tightLines, true)
                guide(nothing, dated: false).environment(\.tightLines, true)
            }
            .cardColumn()
            .diaryCard(look.background, speech: nothing.speech, opens: link("?open=today"))
        case let .hidden(hidden):
            MoodCard(mood: nil, title: hidden.title, date: hidden.note, shortDate: hidden.note, icon: .lock, look: look)
                .diaryCard(look.background, speech: hidden.speech, opens: link("?open=memory"))
        case let .entry(entry):
            let photo = entry.photo.flatMap { SnapshotStore.photo($0, side: small ? 200 : 180) }
            let url = link("?open=entry&id=\(entry.entry)")
            if let photo {
                if small {
                    photoCard(entry, photo).diaryCard(look.background, speech: entry.speech, opens: url)
                } else {
                    photoWide(entry, photo).diaryCard(look.background, speech: entry.speech, opens: url)
                }
            } else if let text = entry.text {
                story(text, lines: small ? 3 : 2) {
                    HStack(alignment: .top) {
                        head(entry.title, entry.date, entry.shortDate)
                        Spacer(minLength: 0)
                        if !small, let mood = entry.mood {
                            FaceImage(mood: mood, side: 36, look: look, line: true).frame(width: 36, height: 36).removedWhenLocked()
                        }
                    }
                }
                .cardColumn()
                .diaryCard(look.background, speech: entry.speech, opens: url)
            } else {
                let card = MoodCard(mood: entry.mood, title: entry.title, date: entry.date, shortDate: entry.shortDate, icon: .check, look: look, wide: !small)
                card.diaryCard(card.background(), speech: entry.speech, opens: url)
            }
        }
    }

    private func guide(_ nothing: Memory.Nothing, dated: Bool = true) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(nothing.title).type(.headline).foregroundStyle(look.text)
                if dated { Text(nothing.date).type(.caption).foregroundStyle(look.secondary) }
            }
            .lineLimit(1)
            Text(nothing.note).type(.body).foregroundStyle(look.text)
        }
        .minimumScaleFactor(0.75)
    }

    private func photoCard(_ entry: Memory.Entry, _ photo: UIImage) -> some View {
        PhotoView(photo: photo)
            .shaded(look.tinted)
            .overlay(alignment: .bottomLeading) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(entry.title).type(.headline).lineLimit(2)
                    DateLine(date: entry.date, short: entry.shortDate)
                }
                .foregroundStyle(look.tinted ? look.text : .white)
                .padding(WidgetSpace.padding)
            }
    }

    private func photoWide(_ entry: Memory.Entry, _ photo: UIImage) -> some View {
        GeometryReader { space in
            HStack(spacing: 0) {
                PhotoView(photo: photo).frame(width: space.size.width * 0.44)
                story(entry.text, lines: 3) { head(entry.title, entry.date, entry.shortDate) }.cardColumn()
            }
        }
    }

    private func head(_ title: String, _ date: String, _ short: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).type(.headline).lineLimit(2).foregroundStyle(look.text)
            DateLine(date: date, short: short).foregroundStyle(look.secondary)
        }
    }

    /// 글이 두 줄도 안 들어가면 줄 높이를 줄임
    private func story(_ text: String?, lines: Int, @ViewBuilder head: () -> some View) -> some View {
        let head = head()
        func column(lines: Int) -> some View {
            VStack(alignment: .leading, spacing: 10) {
                head.layoutPriority(1)
                if let text { Text(text).type(.body).lineLimit(lines).foregroundStyle(look.text).privacySensitive() }
            }
        }
        return ViewThatFits(in: .vertical) {
            column(lines: lines).fixedSize(horizontal: false, vertical: true)
            column(lines: 2).fixedSize(horizontal: false, vertical: true)
            column(lines: 2).environment(\.tightLines, true)
        }
    }
}

private extension View {
    /// 흰 사진 위에서도 글자가 읽히게 아래쪽 75%를 어둡게
    /// 색조·투명 모드는 덮은 색을 희게 칠하므로, 덮는 대신 같은 만큼 사진을 옅게 해 바탕을 드러냄
    @ViewBuilder
    func shaded(_ tinted: Bool) -> some View {
        if tinted {
            mask { PhotoShade { Color.black.opacity(1 - $0) } }
        } else {
            overlay { PhotoShade { Color(.sRGB, red: 0.06, green: 0.05, blue: 0.1).opacity($0) } }
        }
    }
}

private struct PhotoShade: View {
    /// 그늘의 짙기(0~1)를 색으로
    let color: (Double) -> Color

    var body: some View {
        LinearGradient(
            stops: [(0, 0), (0.25, 0), (0.355, 0.07), (0.475, 0.32), (0.595, 0.58), (1, 0.68)].map { .init(color: color($0.1), location: $0.0) },
            startPoint: .top,
            endPoint: .bottom
        )
    }
}

/// 자리를 채우게 가운데를 잘라 보임
private struct PhotoView: View {
    let photo: UIImage

    var body: some View {
        Color.clear.overlay { picture.scaledToFill() }.clipped().privacySensitive()
    }

    /// 색조·투명 모드에서는 시스템이 밝기만 남기고 색을 뺌
    @ViewBuilder
    private var picture: some View {
        if #available(iOS 18, *) {
            Image(uiImage: photo).resizable().widgetAccentedRenderingMode(.desaturated)
        } else {
            Image(uiImage: photo).resizable()
        }
    }
}
