import SwiftUI
import WidgetKit

@main
struct DiaryWidgetBundle: WidgetBundle {
    var body: some Widget {
        TodayWidget()
        StreakWidget()
        MonthWidget()
        MemoryWidget()
    }
}

/// `kind`를 바꾸면 사용자가 놓은 위젯이 사라짐. 공유 코드의 `WidgetKind.id`와 같은 값
enum DiaryWidgetKind: String {
    case today, streak, month, memory
}

extension View {
    /// 위젯 하나의 바탕과 누르기. 화면 읽기는 `speech` 하나로 읽음
    func diaryCard(_ background: some View, speech: String?, opens url: URL) -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity)
            .containerBackground(for: .widget) { background }
            .modifier(CardSpeech(speech: speech))
            .widgetURL(url)
    }

    /// 잠긴 기기에서는 보이지 않음
    func removedWhenLocked() -> some View { modifier(RemovedWhenLocked()) }
}

/// `privacySensitive`는 기분 자리에 회색 네모를 남겨, 없어도 되는 것은 아예 뺌
private struct RemovedWhenLocked: ViewModifier {
    @Environment(\.redactionReasons) private var hidden

    func body(content: Content) -> some View {
        if !hidden.contains(.privacy) { content.privacySensitive() }
    }
}

private struct CardSpeech: ViewModifier {
    @Environment(\.redactionReasons) private var hidden
    let speech: String?

    /// 잠긴 기기에서는 가린 화면을 그대로 읽음. `speech`에는 기분과 일기가 있음
    private var read: String? { hidden.contains(.privacy) ? nil : speech }

    func body(content: Content) -> some View {
        content
            .accessibilityElement(children: read == nil ? .contain : .ignore)
            .accessibilityLabel(read ?? "")
    }
}

extension WidgetConfiguration {
    /// 스탠바이처럼 여백을 시스템이 정하는 자리까지 우리 여백으로 맞춤
    /// 홈 화면 전용이라 다른 자리에는 권하지 않음. 소 크기는 iPad 잠금 화면에도 나옴
    func diaryPlaces() -> some WidgetConfiguration {
        var elsewhere: [WidgetLocation] = [.standBy, .lockScreen, .iPhoneWidgetsOnMac]
        if #available(iOS 26, *) { elsewhere.append(.carPlay) }
        return contentMarginsDisabled().disfavoredLocations(elsewhere, for: [.systemSmall, .systemMedium, .systemLarge])
    }
}
