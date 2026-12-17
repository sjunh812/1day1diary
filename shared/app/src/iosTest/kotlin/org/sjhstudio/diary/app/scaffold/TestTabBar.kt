package org.sjhstudio.diary.app.scaffold

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** 창이 없는 시험에서 iOS 시스템 탭 바 자리를 대신함 */
internal val TestTabBar: TabBar = { items, selected, onSelect, _ ->
    Row(Modifier.fillMaxWidth().height(56.dp)) {
        items.forEachIndexed { index, item ->
            Text(
                item.label,
                Modifier.weight(1f).fillMaxHeight().selectable(index == selected, role = Role.Tab) { onSelect(index) },
                maxLines = 1
            )
        }
    }
}
