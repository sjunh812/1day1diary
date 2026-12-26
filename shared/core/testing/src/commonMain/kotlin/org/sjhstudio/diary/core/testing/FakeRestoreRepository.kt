package org.sjhstudio.diary.core.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okio.Buffer
import okio.Source
import org.sjhstudio.diary.core.data.BackupList
import org.sjhstudio.diary.core.data.BundleFiles
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.model.PhotoProgress
import org.sjhstudio.diary.core.model.PhotoRun
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.core.model.RollbackRun
import org.sjhstudio.diary.core.model.WaitingPhotos
import org.sjhstudio.diary.core.platform.SaveTarget

class FakeBundleFiles : BundleFiles {
    override suspend fun bundleEstimate() = BundleEstimate(0, 0, 0)

    /** 값을 넣으면 고른 자리를 열기 전에 실패함 */
    var prepareFailure: Exception? = null

    /** 값을 넣으면 파일을 쓰다 실패함 */
    var writeFailure: Exception? = null

    /** 참이면 [finishWrite]나 멈춤까지 파일을 쓰는 중에 멈춰 있음 */
    var holdWrite = false

    /** 참이면 다 쓴 뒤 남은 일을 하는 중에 멈춰 있음 */
    var holdAfterSaved = false
    var writing = false
        private set

    /** 파일에 쓸 바이트 수 */
    var bundleBytes = 0

    /** 앱 안에 만들던 파일을 지움 */
    var stagedRemoved = false
        private set

    /** 앱 안에 만든 파일을 사용자가 고른 곳에 둠 */
    var stagedPlaced = false
        private set

    /** 앱 안에 만들 파일이 쓸 수 있는 크기 */
    var stagedRoom: Long? = null

    override fun stagedTarget(name: String) = SaveTarget({ Buffer() }, { true }, { stagedRemoved = true }, { stagedRoom }, name)

    override suspend fun placeStaged(pick: suspend () -> String?) = pick()

    override suspend fun stagedPlaced() {
        stagedPlaced = true
    }

    override suspend fun dropStaged() {
        stagedRemoved = true
    }

    override suspend fun writeBundle(target: SaveTarget, onProgress: (done: Int, total: Int) -> Unit) {
        prepareFailure?.let { throw it }
        target.requireEmpty()
        target.requireRoom(bundleBytes.toLong())
        target.write { sink ->
            sink.write(ByteArray(bundleBytes))
            writeFailure?.let { throw it }
            if (holdWrite) hold()
        }
        if (holdAfterSaved) hold()
    }

    private suspend fun hold() {
        writing = true
        released.await()
    }

    private val released = CompletableDeferred<Unit>()

    /** 멈춰 둔 쓰기를 끝냄 */
    fun finishWrite() {
        released.complete(Unit)
    }

    var stoppedBundle: BundleStep? = null

    override suspend fun takeStoppedBundle(): BundleStep? = stoppedBundle.also { stoppedBundle = null }
}

@Suppress("TooManyFunctions") // 저장소 약속을 그대로 흉내 내는 시험 대역
class FakeRestoreRepository(var entries: List<BackupEntry>? = emptyList(), val bundle: FakeBundleFiles = FakeBundleFiles()) :
    RestoreRepository,
    BundleFiles by bundle {
    override val state = MutableStateFlow<RestoreState>(RestoreState.Idle)
    var preparation: RestorePreparation = RestorePreparation.Failed(RestoreFailure.OTHER)
    var prepares = 0
        private set
    var merges = 0
        private set

    override val rollback = MutableStateFlow<RollbackInfo?>(null)
    var replaces = 0
        private set

    override fun replace(shown: RestorePreparation.Ready) {
        replaces++
    }

    var retries = 0
        private set

    override fun retry() {
        retries++
    }

    override suspend fun rollBack(): Boolean {
        rollback.value = null
        return true
    }

    override val rollbackRun = MutableStateFlow(RollbackRun.IDLE)

    override val folderRecreated = MutableStateFlow(false)

    override fun dismissFolderRecreated() {
        folderRecreated.value = false
    }

    var preparedFileSize: Long? = null
        private set

    override suspend fun prepareFile(source: Source, byteSize: Long?): RestorePreparation {
        preparedFileSize = byteSize
        return preparation
    }

    /** [entries]가 null일 때 목록 읽기의 실패 종류 */
    var failure: BackupFailure = BackupFailure.OFFLINE

    /** 지난번에 읽어 둔 목록 */
    var saved: List<BackupEntry> = emptyList()

    /** 있으면 드라이브 목록 답을 이것이 끝날 때까지 미룸 */
    var backupsGate: CompletableDeferred<Unit>? = null

    override suspend fun savedBackups(): List<BackupEntry> = saved

    override suspend fun backups(): BackupList {
        backupsGate?.await()
        return entries?.let { BackupList.Loaded(it) } ?: BackupList.Failed(failure)
    }

    override suspend fun prepare(snapshotName: String): RestorePreparation = preparation.also {
        prepares++
        prepared = it as? RestorePreparation.Ready
    }

    override suspend fun look(snapshotName: String): RestorePreparation = preparation

    /** 다른 화면이 백업을 준비하면 바뀜 */
    override var prepared: RestorePreparation.Ready? = null

    val discarded = mutableListOf<RestorePreparation.Ready>()

    override fun discard(shown: RestorePreparation.Ready) {
        discarded += shown
    }

    override fun merge(shown: RestorePreparation.Ready) {
        merges++
    }

    var dismisses = 0
        private set

    override fun dismiss() {
        dismisses++
        state.value = RestoreState.Idle
    }

    override suspend fun resumePhotos() = false

    var fetchesNow = 0
        private set

    override fun fetchPhotosNow() {
        fetchesNow++
    }

    override val waitingPhotos = MutableStateFlow<WaitingPhotos?>(null)

    override val photoProgress: StateFlow<PhotoProgress?> = MutableStateFlow(null)
    override val lastPhotoRun: PhotoRun? = null
}
