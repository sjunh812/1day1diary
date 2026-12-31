package org.sjhstudio.diary.core.backup

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly

/**
 * 사진을 다 꺼낼 때까지 두는 백업 파일들
 * 일기 사본이라 [KEEP]만 둠. 지난 뒤에는 그 파일을 다시 고르면 남은 사진이 돌아옴
 * 기한은 파일 이름에 적음. 옮기는 도중 앱이 꺼져도 파일과 기한이 어긋나지 않음
 */
internal class HeldBundles(private val store: BackupStore, private val fileSystem: FileSystem, private val clock: Clock, workDir: Path) {
    private val dir = workDir / "unpacking"

    /** 2.8.1까지 하나만 두던 자리. 기한은 설정에 있음 */
    private val single = dir / "bundle.zip"

    /** [merged]는 이 파일의 일기를 들였는지. 미리보기만 하고 앱이 꺼진 파일일 수도 있음 */
    class Bundle(val path: Path, val until: Instant, val merged: Boolean)

    val isEmpty: Boolean
        get() = fileSystem.listOrNull(dir).orEmpty().isEmpty()

    /** 기한이 이른 것부터. 기한을 읽지 못하면 던짐. 지난 것으로 보고 지우지 않게 함 */
    suspend fun all(): List<Bundle> {
        if (fileSystem.exists(single)) {
            fileSystem.atomicMove(single, dir / nameOf(store.readOrThrow().unpackUntil ?: receivedUntil(single), merged = true))
        }
        return fileSystem.listOrNull(dir).orEmpty().mapNotNull(::bundleAt).sortedBy { it.until }
    }

    fun expired(bundle: Bundle): Boolean = clock.now() >= bundle.until

    /**
     * 일기를 들인 파일을 옮김
     * 새로 고른 파일과 자리를 나누고, 앱이 꺼져도 남은 사진을 이어서 꺼낼 수 있게 함
     * 돌려주는 것은 옮긴 자리
     */
    suspend fun hold(zip: Path): Path {
        val earlier = all().filter { sameFile(it.path, zip) }
        val held = move(zip, clock.now() + KEEP, merged = true)
        // 같은 파일을 다시 고를 때마다 사본이 쌓이지 않게 함
        earlier.filter { it.path != held }.forEach { drop(it.path) }
        return held
    }

    /** 앞서 고른 파일이 남음. 일기를 들인 직후 앱이 꺼졌거나 옮기지 못한 파일일 수 있어 받은 때부터 [KEEP] 동안 둠 */
    fun keepLeftover(picked: Path) {
        move(picked, receivedUntil(picked), merged = false)
    }

    /** 곁일. 지우지 못한 파일은 기한이 지나면 다시 지움 */
    fun drop(zip: Path) = quietly { fileSystem.delete(zip, mustExist = false) }

    private fun move(zip: Path, until: Instant, merged: Boolean): Path {
        fileSystem.createDirectories(dir)
        return (dir / nameOf(until, merged)).also { fileSystem.atomicMove(zip, it) }
    }

    private fun receivedUntil(zip: Path): Instant = Instant.fromEpochMilliseconds(fileSystem.metadata(zip).lastModifiedAtMillis ?: 0) + KEEP

    /** 목록까지 같아도 사진 하나가 깨진 사본일 수 있어, 앞선 파일을 지우려면 내용이 모두 같아야 함 */
    private fun sameFile(one: Path, other: Path): Boolean = orElseOnFailure(false) {
        fileSystem.metadata(one).size == fileSystem.metadata(other).size && fileSystem.hashes(one) == fileSystem.hashes(other)
    }

    private fun nameOf(until: Instant, merged: Boolean) = "${until.toEpochMilliseconds()}${if (merged) MERGED else LEFTOVER}"

    private fun bundleAt(path: Path): Bundle? {
        val until = path.name.substringBefore('.').toLongOrNull() ?: return null
        return Bundle(path, Instant.fromEpochMilliseconds(until), merged = path.name.endsWith(MERGED))
    }

    private companion object {
        val KEEP = 7.days
        const val MERGED = ".merged.zip"
        const val LEFTOVER = ".leftover.zip"
    }
}
