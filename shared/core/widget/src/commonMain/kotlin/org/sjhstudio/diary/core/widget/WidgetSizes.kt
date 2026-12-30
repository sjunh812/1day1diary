package org.sjhstudio.diary.core.widget

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.widget.resources.Res
import org.sjhstudio.diary.core.widget.resources.widget_cells
import org.sjhstudio.diary.core.widget.resources.widget_cells_speech

/** 안드로이드에서 추가할 수 있는 크기. 작은 것부터 */
val WidgetKind.sizes: List<WidgetSize>
    get() = when (this) {
        WidgetKind.TODAY -> listOf(WidgetSize.SMALL, WidgetSize.ROW, WidgetSize.MEDIUM)
        WidgetKind.MONTH -> listOf(WidgetSize.SMALL, WidgetSize.MEDIUM, WidgetSize.LARGE)
        WidgetKind.STREAK, WidgetKind.MEMORY -> listOf(WidgetSize.SMALL, WidgetSize.MEDIUM)
    }

internal val WidgetSize.columns: Int get() = if (this == WidgetSize.SMALL) 2 else HOME_COLUMNS

internal val WidgetSize.rows: Int
    get() = when (this) {
        WidgetSize.ROW -> 1
        WidgetSize.SMALL, WidgetSize.MEDIUM -> 2
        WidgetSize.LARGE -> 4
    }

/** 화면에 보이는 칸수(4×2) */
@Composable
fun WidgetSize.cells(): String = stringResource(Res.string.widget_cells, columns, rows)

/** 화면 읽기 프로그램이 읽는 칸수 */
@Composable
fun WidgetSize.cellsSpeech(): String = pluralStringResource(Res.plurals.widget_cells_speech, rows, columns, rows)

internal const val HOME_COLUMNS = 4
