package org.sjhstudio.diary.core.migration

import okio.FileSystem
import okio.Path

/** 다시 읽기 전에 [LegacySnapshotter]가 뜬 사본이 온전한지 보고, 원본으로 되찾을 수 있으면 되찾음 */
internal class SnapshotRecovery(
    private val fileSystem: FileSystem,
    private val snapshotter: LegacySnapshotter,
    private val legacy: LegacyFiles,
    private val snapshotDir: Path
) {
    private val databases = listOf(legacy.noteDb, legacy.noteDbWal)

    /**
     * 일기 DB 사본이 처음 뜬 그대로인지. 달라졌으면 원본에서 다시 뜸
     * 사본을 읽으면 WAL이 합쳐져 달라지므로, 달라졌다고 깨진 것은 아님
     * 온전한지 확인할 근거가 없으면 사본을 덮지 않고 false. 빠진 일기가 있는지 알 수 없음
     * [copiedBefore]는 앞서 사본을 다 떴던 기기인지. 그런 기기에 목록이 없으면 잃은 것
     */
    fun restore(copiedBefore: Boolean): Boolean {
        val manifest = snapshotter.readManifest(snapshotDir / LegacySnapshotter.MANIFEST)?.takeIf {
            it.lists(legacy.noteDb) ||
                it.lists(legacy.prefXml)
        }
        val whole = when {
            manifest == null -> !copiedBefore && copyFirst()

            manifest.lists(legacy.noteDb) -> restoreListed(manifest)

            // 설정만 있던 기기. 목록에 없는 일기 DB가 나타났으면 목록을 믿을 수 없음
            else -> databases.none { exists(it) || exists(snapshotDir / it.name) }
        }
        if (!whole) copyUnproven()
        return whole
    }

    private fun exists(path: Path): Boolean = fileSystem.exists(path)

    private fun SnapshotManifest.lists(source: Path): Boolean = files.any { it.name == source.name }

    /** 파일마다 원본과 사본 가운데 목록과 같은 쪽을 모음. 하나라도 없으면 그대로 둠 */
    private fun restoreListed(manifest: SnapshotManifest): Boolean {
        val recorded = manifest.files.mapNotNull { file -> databases.find { it.name == file.name }?.let { file to it } }
        val sound = recorded.mapNotNull { (file, source) -> listOf(snapshotDir / source.name, source).find { file.matches(it) } }
        val whole = sound.size == recorded.size
        if (whole && sound.any { it.parent != snapshotDir }) replaceDatabase(sound)
        return whole
    }

    /** 처음 뜨다 끊긴 사본을 이어 뜸. 이미 있는 사본이 원본과 다르면 어느 쪽이 온전한지 몰라 뜨지 않음 */
    private fun copyFirst(): Boolean {
        val sameSoFar = databases.all { source ->
            val copy = snapshotDir / source.name
            !exists(copy) || (exists(source) && snapshotter.sha256(source) == snapshotter.sha256(copy))
        }
        if (!sameSoFar || !legacy.exist(fileSystem)) return false
        snapshotter.snapshot(legacy, snapshotDir)
        // DB 파일 없이 WAL만 남았으면 그 안의 일기를 읽지 못함
        return exists(legacy.noteDb) || !exists(legacy.noteDbWal)
    }

    /** 사본이 아예 없을 때만 남은 원본을 떠 읽을 수 있게 함. 온전한지는 모르므로 목록은 적지 않음. WAL만 남은 사본에도 일기가 있을 수 있어 덮지 않음 */
    private fun copyUnproven() {
        if (databases.any { exists(snapshotDir / it.name) } || !exists(legacy.noteDb)) return
        fileSystem.createDirectories(snapshotDir)
        replaceDatabase(databases.filter(::exists))
    }

    /**
     * 모두 복사한 뒤에 바꿈. 도중에 공간이 차도 앞선 사본이 남음. 이미 온전한 사본은 건드리지 않음
     * 쓰지 않는 저널은 지움. 앞선 사본의 WAL이 새 사본에 적용되지 않음
     */
    private fun replaceDatabase(sources: List<Path>) {
        val ready = sources.filter { it.parent != snapshotDir }.map { it to snapshotDir / "${it.name}.ready" }
        try {
            ready.forEach { (source, copy) -> snapshotter.copyAndHash(source, copy) }
            val sidecars = listOf("-wal", "-shm", "-journal").map { "${legacy.noteDb.name}$it" }
            for (name in sidecars - sources.map { it.name }.toSet()) fileSystem.delete(snapshotDir / name, mustExist = false)
            ready.forEach { (source, copy) -> fileSystem.atomicMove(copy, snapshotDir / source.name) }
        } finally {
            ready.forEach { (_, copy) -> fileSystem.delete(copy, mustExist = false) }
        }
    }

    private fun SnapshotFile.matches(path: Path): Boolean = exists(path) && snapshotter.sha256(path) == sha256
}
