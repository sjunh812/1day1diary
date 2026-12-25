package org.sjhstudio.diary.core.backup

import okio.FileSystem
import okio.Path
import okio.blackholeSink
import org.sjhstudio.diary.core.platform.SaveTarget

internal fun FileSystem.target(path: Path) = SaveTarget({ sink(path) }, { (metadataOrNull(path)?.size ?: 0L) == 0L }, { delete(path) })

/** 쓴 것을 버리는 자리 */
internal fun nowhere() = SaveTarget({ blackholeSink() }, { true }, {})
