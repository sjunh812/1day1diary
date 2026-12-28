package org.sjhstudio.diary.core.model

/** 홈 화면 위젯. [id]는 요청 주소와 통계에 씀 */
enum class WidgetKind(val id: String) {
    TODAY("today"),
    STREAK("streak"),
    MONTH("month"),
    MEMORY("memory")
}

enum class WidgetSize(val id: String) {
    SMALL("small"),

    /** 안드로이드의 한 줄짜리(4×1) */
    ROW("row"),
    MEDIUM("medium"),
    LARGE("large")
}

/** 위젯을 눌렀을 때 앱이 열 곳 */
sealed interface WidgetTarget {
    /** 오늘 일기가 있으면 상세, 없으면 쓰기 */
    data class Today(val mood: Mood? = null) : WidgetTarget

    data class Entry(val id: String) : WidgetTarget {
        override fun toString(): String = "Entry"
    }

    /** 앱 잠금이라 위젯이 일기를 모름. 잠금을 푼 뒤 앱이 찾음 */
    data object Memory : WidgetTarget

    data object ThisMonth : WidgetTarget

    /** 앱 첫 화면 */
    data object App : WidgetTarget
}

/**
 * 위젯이 앱을 여는 주소. 두 운영체제가 같은 꼴을 씀
 * `diary-widget://today/medium?open=today&mood=good`
 * 아이폰 위젯 확장(`iosApp/DiaryWidgets`)은 Swift로 같은 주소를 만듦
 */
data class WidgetLink(val kind: WidgetKind, val size: WidgetSize, val target: WidgetTarget) {
    override fun toString(): String = "WidgetLink($kind, $size)"

    fun toUri(): String {
        val query =
            when (target) {
                is WidgetTarget.Today -> "?open=today" + target.mood?.let { "&mood=${it.id}" }.orEmpty()
                is WidgetTarget.Entry -> "?open=entry&id=${target.id}"
                WidgetTarget.Memory -> "?open=memory"
                WidgetTarget.ThisMonth -> "?open=month"
                WidgetTarget.App -> ""
            }
        return "$SCHEME${kind.id}/${size.id}$query"
    }

    companion object {
        private const val SCHEME = "diary-widget://"

        /** 위젯 주소가 아니면 null. 모르는 요청이면 앱만 엶 */
        fun parse(uri: String): WidgetLink? {
            if (!uri.startsWith(SCHEME)) return null
            val (path, query) = uri.removePrefix(SCHEME).let { it.substringBefore('?') to it.substringAfter('?', "") }
            val kind = WidgetKind.entries.firstOrNull { it.id == path.substringBefore('/') }
            val size = WidgetSize.entries.firstOrNull { it.id == path.substringAfter('/', "") }
            val values = query.split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
            return if (kind == null || size == null) null else WidgetLink(kind, size, target(values))
        }

        private fun target(values: Map<String, String>): WidgetTarget = when (values["open"]) {
            "today" -> WidgetTarget.Today(Mood.fromId(values["mood"]))
            "entry" -> values["id"]?.ifEmpty { null }?.let(WidgetTarget::Entry) ?: WidgetTarget.App
            "memory" -> WidgetTarget.Memory
            "month" -> WidgetTarget.ThisMonth
            else -> WidgetTarget.App
        }
    }
}
