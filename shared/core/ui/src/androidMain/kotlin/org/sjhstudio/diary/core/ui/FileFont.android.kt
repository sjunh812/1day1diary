package org.sjhstudio.diary.core.ui

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import org.sjhstudio.diary.core.platform.boldFontPath

internal actual fun fontFamilyFromFile(path: String): FontFamily = FontFamily(
    listOfNotNull(Font(File(path)), boldFontPath(path)?.let { Font(File(it), FontWeight.Bold) })
)
