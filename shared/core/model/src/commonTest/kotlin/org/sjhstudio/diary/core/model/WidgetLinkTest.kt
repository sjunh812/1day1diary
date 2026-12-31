package org.sjhstudio.diary.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WidgetLinkTest {
    @Test
    fun every_target_comes_back_as_it_was_sent() {
        val targets =
            listOf(
                WidgetTarget.Today(),
                WidgetTarget.Today(Mood.ANXIOUS),
                WidgetTarget.Entry("0b1c-22"),
                WidgetTarget.Memory,
                WidgetTarget.ThisMonth,
                WidgetTarget.App
            )
        for (kind in WidgetKind.entries) {
            for (size in WidgetSize.entries) {
                for (target in targets) {
                    val link = WidgetLink(kind, size, target)
                    assertEquals(link, WidgetLink.parse(link.toUri()))
                }
            }
        }
    }

    // iosApp/DiaryWidgets가 만드는 주소와 같은 꼴
    @Test
    fun address_keeps_its_shape() {
        assertEquals(
            "diary-widget://today/medium?open=today&mood=good",
            WidgetLink(WidgetKind.TODAY, WidgetSize.MEDIUM, WidgetTarget.Today(Mood.GOOD)).toUri()
        )
        assertEquals(
            "diary-widget://month/large?open=month",
            WidgetLink(WidgetKind.MONTH, WidgetSize.LARGE, WidgetTarget.ThisMonth).toUri()
        )
        assertEquals("diary-widget://memory/small", WidgetLink(WidgetKind.MEMORY, WidgetSize.SMALL, WidgetTarget.App).toUri())
    }

    @Test
    fun unknown_requests_only_open_the_app() {
        assertEquals(WidgetTarget.App, WidgetLink.parse("diary-widget://today/small?open=trash")?.target)
        assertEquals(WidgetTarget.App, WidgetLink.parse("diary-widget://memory/small?open=entry&id=")?.target)
        assertEquals(WidgetTarget.Today(null), WidgetLink.parse("diary-widget://today/small?open=today&mood=hungry")?.target)
        assertNull(WidgetLink.parse("com.googleusercontent.apps.1://oauth"))
        assertNull(WidgetLink.parse("diary-widget://clock/small?open=today"))
        assertNull(WidgetLink.parse(""))
    }
}
