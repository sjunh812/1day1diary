import Shared
import WidgetKit

/// 홈 화면 위젯을 다시 그리게 하고, 놓인 위젯의 종류와 크기를 알려 줌
final class WidgetCenterBridge: IosWidgetBridge {
    func reload() {
        WidgetCenter.shared.reloadAllTimelines()
    }

    func placed(done: @escaping ([String]) -> Void) {
        WidgetCenter.shared.getCurrentConfigurations { result in
            let widgets = (try? result.get()) ?? []
            done(widgets.map { "\($0.kind)/\(Self.size($0.family))" })
        }
    }

    /// 공유 코드의 `WidgetSize.id`
    private static func size(_ family: WidgetFamily) -> String {
        switch family {
        case .systemLarge: "large"
        case .systemMedium: "medium"
        default: "small"
        }
    }
}
