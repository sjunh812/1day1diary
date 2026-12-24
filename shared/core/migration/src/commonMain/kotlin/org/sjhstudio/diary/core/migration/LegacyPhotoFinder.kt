package org.sjhstudio.diary.core.migration

import okio.FileSystem
import org.sjhstudio.diary.core.model.Media

/**
 * 예전 앱 백업에 적힌 경로로 사진을 찾음. 이전 때 옮긴 사본이 있으면 그 사본을 씀
 * 줄이는 방법이 바뀐 뒤 원본을 다시 줄이면 같은 사진도 내용이 달라져 두 장이 됨
 */
class LegacyPhotoFinder(fileSystem: FileSystem, paths: MigrationPaths, private val importer: MediaImporter) {
    // 사진마다 목록을 다시 읽지 않음
    private val moved by lazy {
        runCatching { PhotoRecordFile(fileSystem, paths).read() }.getOrDefault(emptyList()).associateBy { it.path }
    }

    /** 찾지 못하면 null */
    fun find(entryId: String, sortOrder: Int, path: String): Media? =
        importer.importOne(entryId, sortOrder, path, moved[path]?.copySha256).takeIf { it.found }?.media
}
