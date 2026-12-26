package org.sjhstudio.diary.core.model.richtext

import kotlin.test.Test
import kotlin.test.assertEquals

/** 다른 앱은 붙여넣을 때 문단·목록 사이를 빈 줄로 바꿔, 복사용 HTML에는 문단·목록 태그를 남기지 않음 */
class ClipboardHtmlTest {
    @Test
    fun styles_stay() {
        assertEquals("<b>굵게</b> 글", lineToClipboard("<p><b>굵게</b> 글</p>"))
        val red = "<span style=\"color: rgba(185, 28, 28, 1.0);\">빨강</span>"
        assertEquals(red, lineToClipboard("<p style=\"text-align: left;\">$red</p>"))
    }

    @Test
    fun a_list_item_has_no_mark() = assertEquals("가<b>나</b>", lineToClipboard("<ul><li>가<b>나</b></li></ul>"))

    @Test
    fun a_nested_list_item_leaves_no_list_tags() = assertEquals("가", lineToClipboard("<ul><li><ul><li>가</li></ul></li></ul>"))

    @Test
    fun edge_spaces_stay() = assertEquals("&#32;가 ", lineToClipboard("<p>&#32;가 </p>"))
}
