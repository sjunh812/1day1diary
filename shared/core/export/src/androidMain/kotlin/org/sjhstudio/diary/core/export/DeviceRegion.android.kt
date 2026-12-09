package org.sjhstudio.diary.core.export

import java.util.Locale

internal actual fun deviceRegion(): String? = Locale.getDefault().country.ifEmpty { null }
